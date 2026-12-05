package com.jayden.edit.ui

import android.app.Activity
import android.app.Application
import android.content.Context
import android.net.Uri
import androidx.compose.runtime.*
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.jayden.edit.data.*
import com.jayden.edit.engine.AudioAnalyzer
import com.jayden.edit.engine.KeyframeEngine
import com.jayden.edit.engine.TimelineOps
import com.jayden.edit.media.MediaUtil
import com.jayden.edit.model.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainVM(private val app: Application) : AndroidViewModel(app) {
    val repo = ProjectRepository(app)
    val projects = repo.all().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    var project by mutableStateOf<Project?>(null); private set
    var selectedId by mutableStateOf<String?>(null)
    var playheadMs by mutableLongStateOf(0L)
    var canUndo by mutableStateOf(false); private set
    var canRedo by mutableStateOf(false); private set
    val waves = mutableStateMapOf<String, List<Float>>()
    val toast = MutableSharedFlow<String>(extraBufferCapacity = 8)
    var kfClipboard: List<Keyframe> = emptyList()

    private val beatCache = HashMap<String, List<Long>>()
    private val undo = ArrayDeque<Project>()
    private val redo = ArrayDeque<Project>()
    private var dirty = false
    private var lastKey: String? = null
    private var lastTime = 0L

    init {
        viewModelScope.launch(SafeHandler) {
            while (true) { delay(Prefs.autosaveSec * 1000L); if (dirty) save() }
        }
    }

    fun say(s: String) { toast.tryEmit(s) }
    val selected: Clip? get() = project?.let { TimelineOps.find(it, selectedId) }

    // ---------- akun ----------
    fun loginGoogle(activity: Activity) = viewModelScope.launch(SafeHandler) {
        Auth.google(activity)?.let { say(it) } ?: say(tr("Login Google berhasil", "Google sign-in successful"))
    }
    fun loginTikTok(ctx: Context) { Auth.startTikTok(ctx)?.let { say(it) } }
    fun onTikTokCallback(u: Uri) = viewModelScope.launch(SafeHandler) {
        Auth.finishTikTok(u)?.let { say(it) } ?: say(tr("Login TikTok berhasil", "TikTok sign-in successful"))
    }
    fun logout(ctx: Context) = viewModelScope.launch(SafeHandler) { Auth.signOut(ctx); say(tr("Anda telah keluar", "Signed out")) }

    // ---------- project lifecycle ----------
    fun open(id: String, onReady: () -> Unit = {}) = viewModelScope.launch(SafeHandler) {
        val loaded = repo.load(id)
        if (loaded == null) { say(tr("Project rusak / tidak ditemukan", "Project is corrupt or missing")); return@launch }
        project = loaded; undo.clear(); redo.clear(); updUndo(); selectedId = null; playheadMs = 0; dirty = false
        project?.let { p -> TimelineOps.clips(p, TrackType.AUDIO).forEach { analyze(it) } }
        onReady()
    }

    fun create(uris: List<Uri>, template: Template? = null, onReady: (String) -> Unit) = viewModelScope.launch(SafeHandler) {
        val clips = withContext(Dispatchers.IO) { uris.map { MediaUtil.toClip(app, it) } }
        val n = projects.value.size + 1
        val name = template?.let { tr(it.id, it.en) + " $n" } ?: "Project %03d".format(n)
        var p = if (template != null) Templates.build(template, clips, name) else {
            var q = Project(name = name)
            clips.forEach { q = TimelineOps.add(q, it) }; q
        }
        val firstVideo = withContext(Dispatchers.IO) {
            clips.firstOrNull { it.track == TrackType.VIDEO }?.let { MediaUtil.probe(app, Uri.parse(it.uri)) }
        }
        if (template == null && firstVideo != null && firstVideo.w > 0)
            p = if (firstVideo.h > firstVideo.w) p.copy(aspectW = 9, aspectH = 16) else p.copy(aspectW = 16, aspectH = 9)
        repo.save(p); onReady(p.id)
    }

    suspend fun save() {
        project?.let { repo.save(it); dirty = false }
    }
    fun saveQuiet() { if (project != null) viewModelScope.launch(SafeHandler) { save() } }
    fun saveNow() = viewModelScope.launch(SafeHandler) { save(); say(tr("Project disimpan", "Project saved")) }

    // ---------- edit core ----------
    fun commit(key: String? = null, f: (Project) -> Project) {
        val cur = project ?: return
        val now = System.currentTimeMillis()
        if (key == null || key != lastKey || now - lastTime > 700) { undo.addLast(cur); if (undo.size > 60) undo.removeFirst(); redo.clear() }
        lastKey = key; lastTime = now
        project = f(cur); dirty = true; updUndo()
    }
    private fun updUndo() { canUndo = undo.isNotEmpty(); canRedo = redo.isNotEmpty() }
    fun undo() { val c = project ?: return; undo.removeLastOrNull()?.let { redo.addLast(c); project = it; dirty = true; lastKey = null }; updUndo() }
    fun redo() { val c = project ?: return; redo.removeLastOrNull()?.let { undo.addLast(c); project = it; dirty = true; lastKey = null }; updUndo() }

    fun rename(n: String) = commit { it.copy(name = n) }
    fun setAspect(w: Int, h: Int) = commit { it.copy(aspectW = w, aspectH = h) }
    fun update(id: String, key: String? = null, f: (Clip) -> Clip) = commit(key) { TimelineOps.update(it, id, f) }
    fun updateSel(key: String? = null, f: (Clip) -> Clip) { selectedId?.let { update(it, key, f) } }

    fun addMedia(uris: List<Uri>) = viewModelScope.launch(SafeHandler) {
        val clips = withContext(Dispatchers.IO) { uris.map { MediaUtil.toClip(app, it) } }
        clips.forEach { c0 ->
            val c = if (c0.track == TrackType.AUDIO) c0.copy(startMs = playheadMs) else c0
            commit { TimelineOps.add(it, c) }
            if (c.track == TrackType.AUDIO) analyze(c)
        }
    }

    /** Hitung waveform + beat; hasil beat disimpan ke klip tanpa masuk riwayat undo. */
    fun analyze(c: Clip) = viewModelScope.launch(SafeHandler) {
        val cached = beatCache[c.uri]
        val beats: List<Long> = if (cached != null && waves.containsKey(c.uri)) cached else {
            val r = AudioAnalyzer.analyze(app, Uri.parse(c.uri))
            waves[c.uri] = r.waveform; beatCache[c.uri] = r.beatsMs; r.beatsMs
        }
        val p = project ?: return@launch
        val cur = TimelineOps.find(p, c.id) ?: return@launch
        if (cur.beats.isEmpty() && beats.isNotEmpty()) {
            project = TimelineOps.update(p, c.id) { it.copy(beats = beats) }; dirty = true
        }
    }

    fun addText(text: String) {
        val c = Clip(track = TrackType.TEXT, text = text, name = text, startMs = playheadMs, srcOutMs = 3000)
        commit { TimelineOps.add(it, c) }; selectedId = c.id
    }
    fun addSticker(emoji: String) {
        val c = Clip(track = TrackType.STICKER, text = emoji, name = emoji, startMs = playheadMs, srcOutMs = 3000, textSize = 200f)
        commit { TimelineOps.add(it, c) }; selectedId = c.id
    }

    private fun insideSelected(): Clip? {
        val c = selected ?: return null
        if (playheadMs <= c.startMs + 50 || playheadMs >= c.endMs - 50) {
            say(tr("Letakkan playhead di dalam klip terpilih", "Place the playhead inside the selected clip")); return null
        }
        return c
    }

    fun split() { val c = insideSelected() ?: return; commit { TimelineOps.split(it, c.id, playheadMs) } }

    /** Potong bagian kiri (keepRight=true) atau kanan (keepRight=false) dari playhead. */
    fun trimToPlayhead(keepRight: Boolean) {
        val c = insideSelected() ?: return
        val cur = project ?: return
        val s = TimelineOps.split(cur, c.id, playheadMs)
        val list = TimelineOps.clips(s, c.track)
        val i = list.indexOfFirst { it.id == c.id }
        val right = list.getOrNull(i + 1) ?: return
        commit { TimelineOps.remove(s, if (keepRight) c.id else right.id) }
        selectedId = if (keepRight) right.id else c.id
    }

    fun delete() { val id = selectedId ?: return; commit { TimelineOps.remove(it, id) }; selectedId = null }
    fun duplicate() { val id = selectedId ?: return; commit { TimelineOps.duplicate(it, id) } }
    fun moveClip(id: String, ms: Long) = commit { p -> TimelineOps.move(p, id, TimelineOps.snap(p, ms, playheadMs, ignoreId = id)) }
    fun trimStart(id: String, d: Long) = commit("trimS") { TimelineOps.trimStart(it, id, d) }
    fun trimEnd(id: String, d: Long) = commit("trimE") { TimelineOps.trimEnd(it, id, d) }

    // ---------- layer ----------
    fun addShape(shape: String) {
        val c = Clip(track = TrackType.SHAPE, shape = shape, name = shape, startMs = playheadMs, srcOutMs = 3000, textColor = 0xFF3B82F6.toInt())
        commit { TimelineOps.add(it, c) }; selectedId = c.id
    }

    /** Gambar sebagai layer overlay (PiP gambar) di atas video. */
    fun addOverlayImages(uris: List<Uri>) = viewModelScope.launch(SafeHandler) {
        val clips = withContext(Dispatchers.IO) { uris.map { MediaUtil.toClip(app, it) } }
        var skipped = false
        clips.forEach { c0 ->
            if (!c0.isImage) { skipped = true; return@forEach }
            val c = c0.copy(track = TrackType.OVERLAY, startMs = playheadMs, srcInMs = 0, srcOutMs = 3000, srcLenMs = 0, shapeW = 0.4f, shapeH = 0.4f)
            commit { TimelineOps.add(it, c) }; selectedId = c.id
        }
        if (skipped) say(tr("Overlay hanya mendukung gambar", "Overlay supports images only"))
    }

    /** Gizmo preview: ubah beberapa properti sekaligus (auto-keyframe bila properti sudah di-keyframe). */
    fun setProps(id: String, vals: Map<String, Float>) = update(id, "gizmo") { cl ->
        var c2 = cl
        vals.forEach { (key, v) ->
            if (c2.keyframes[key].isNullOrEmpty()) c2 = setBase(c2, key, v)
            else {
                val t = (playheadMs - cl.startMs).coerceIn(0, cl.durMs)
                val old = KeyframeEngine.nearest(c2.keyframes[key], t, 40)
                val kf = (old ?: Keyframe(t, v)).copy(v = v, t = old?.t ?: t)
                c2 = c2.copy(keyframes = c2.keyframes + (key to KeyframeEngine.upsert(c2.keyframes[key], kf)))
            }
        }
        c2
    }

    /** Graph editor: pindahkan keyframe (waktu & nilai). */
    fun moveKeyframe(id: String, key: String, oldT: Long, newT: Long, newV: Float) = update(id, "kfdrag") { cl ->
        val list = cl.keyframes[key]
        val k = list?.firstOrNull { it.t == oldT }
        if (list == null || k == null) cl
        else {
            val rest = list.filter { it.t != oldT && it.t != newT }
            cl.copy(keyframes = cl.keyframes + (key to (rest + k.copy(t = newT, v = newV)).sortedBy { it.t }))
        }
    }

    /** Geser teks/stiker langsung di preview (dx, dy dalam satuan -1..1). */
    fun nudge(id: String, dx: Float, dy: Float) {
        val p = project ?: return
        val c = TimelineOps.find(p, id) ?: return
        if (!c.keyframes["posX"].isNullOrEmpty() || !c.keyframes["posY"].isNullOrEmpty()) return
        update(id, "drag") { it.copy(posX = (it.posX + dx).coerceIn(-1.5f, 1.5f), posY = (it.posY + dy).coerceIn(-1.5f, 1.5f)) }
    }

    fun freezeFrame() {
        val c = selected ?: return
        if (c.track != TrackType.VIDEO || c.isImage) { say(tr("Pilih klip video", "Select a video clip")); return }
        if (insideSelected() == null) return
        val at = playheadMs
        viewModelScope.launch(SafeHandler) {
            val srcMs = c.srcInMs + ((at - c.startMs) * c.speed).toLong()
            val uri = withContext(Dispatchers.IO) { MediaUtil.extractFrame(app, c.uri, srcMs) }
            if (uri == null) { say("Gagal / Failed"); return@launch }
            val frozen = Clip(track = TrackType.VIDEO, uri = uri, name = "Freeze", isImage = true, srcOutMs = 2000)
            commit { p -> TimelineOps.insertAfter(TimelineOps.split(p, c.id, at), c.id, frozen) }
        }
    }

    /** Pisahkan suara klip video ke track audio (klip video di-mute). */
    fun detachAudio() {
        val c = selected ?: return
        if (c.track != TrackType.VIDEO || c.isImage) { say(tr("Pilih klip video", "Select a video clip")); return }
        val a = Clip(
            track = TrackType.AUDIO, uri = c.uri, name = "♪ " + c.name, srcLenMs = c.srcLenMs, startMs = c.startMs,
            srcInMs = c.srcInMs, srcOutMs = c.srcOutMs, speed = c.speed, pitch = c.pitch, volume = c.volume
        )
        commit { p -> TimelineOps.add(TimelineOps.update(p, c.id) { it.copy(muted = true) }, a) }
        analyze(a)
        say(tr("Audio dipisahkan ke track Audio", "Audio detached to the Audio track"))
    }

    /** Potong track video pada setiap beat dari klip audio terpilih. */
    fun cutOnBeats() {
        val a = selected?.takeIf { it.track == TrackType.AUDIO } ?: run { say(tr("Pilih klip audio", "Select an audio clip")); return }
        if (a.beats.isEmpty()) { say(tr("Beat belum terdeteksi", "No beats detected")); return }
        commit {
            var p = it
            a.beats.map { b -> a.startMs + ((b - a.srcInMs) / a.speed).toLong() }.filter { t -> t > a.startMs }.forEach { t ->
                TimelineOps.main(p).firstOrNull { c -> t > c.startMs + 200 && t < c.endMs - 200 }?.let { c -> p = TimelineOps.split(p, c.id, t) }
            }
            p
        }
    }

    // ---------- keyframes ----------
    fun baseValue(c: Clip, key: String): Float = when {
        key == "posX" -> c.posX; key == "posY" -> c.posY; key == "scale" -> c.scale
        key == "rotation" -> c.rotation; key == "opacity" -> c.opacity
        key.startsWith("fx:") -> c.effects.firstOrNull { "fx:" + it.id == key }?.intensity ?: 0f
        else -> 0f
    }
    fun current(c: Clip, key: String): Float = KeyframeEngine.value(c.keyframes[key], playheadMs - c.startMs, baseValue(c, key))

    /** Set nilai properti: jika sudah di-keyframe -> sisipkan/ubah keyframe di playhead, kalau tidak -> nilai dasar. */
    fun setProp(c: Clip, key: String, v: Float) {
        if (c.keyframes[key].isNullOrEmpty()) update(c.id, key) { setBase(it, key, v) }
        else {
            val t = (playheadMs - c.startMs).coerceIn(0, c.durMs)
            update(c.id, key) { cl ->
                val old = KeyframeEngine.nearest(cl.keyframes[key], t, 40)
                val kf = (old ?: Keyframe(t, v)).copy(v = v, t = old?.t ?: t)
                cl.copy(keyframes = cl.keyframes + (key to KeyframeEngine.upsert(cl.keyframes[key], kf)))
            }
        }
    }
    private fun setBase(c: Clip, key: String, v: Float) = when {
        key == "posX" -> c.copy(posX = v); key == "posY" -> c.copy(posY = v); key == "scale" -> c.copy(scale = v)
        key == "rotation" -> c.copy(rotation = v); key == "opacity" -> c.copy(opacity = v)
        key.startsWith("fx:") -> c.copy(effects = c.effects.map { if ("fx:" + it.id == key) it.copy(intensity = v) else it })
        else -> c
    }
    fun addKeyframe(c: Clip, key: String, easing: Easing, bz: List<Float>) {
        val t = (playheadMs - c.startMs).coerceIn(0, c.durMs)
        update(c.id) { cl -> cl.copy(keyframes = cl.keyframes + (key to KeyframeEngine.upsert(cl.keyframes[key],
            Keyframe(t, KeyframeEngine.value(cl.keyframes[key], t, baseValue(cl, key)), easing, bz)))) }
    }
    fun deleteKeyframe(c: Clip, key: String) {
        val t = playheadMs - c.startMs
        update(c.id) { cl -> val l = KeyframeEngine.remove(cl.keyframes[key], t)
            cl.copy(keyframes = if (l.isEmpty()) cl.keyframes - key else cl.keyframes + (key to l)) }
    }
    fun setEasing(c: Clip, key: String, easing: Easing, bz: List<Float>) {
        val t = playheadMs - c.startMs
        val k = c.keyframes[key]?.filter { it.t <= t + 40 }?.maxByOrNull { it.t } ?: return
        update(c.id) { cl -> cl.copy(keyframes = cl.keyframes + (key to KeyframeEngine.upsert(cl.keyframes[key], k.copy(easing = easing, bz = bz)))) }
    }
    fun copyKeyframes(c: Clip, key: String) { kfClipboard = c.keyframes[key] ?: emptyList(); say(tr("Keyframe disalin", "Keyframes copied")) }
    fun pasteKeyframes(c: Clip, key: String) {
        if (kfClipboard.isEmpty()) { say(tr("Clipboard keyframe kosong", "Keyframe clipboard is empty")); return }
        val off = (playheadMs - c.startMs) - kfClipboard.first().t
        update(c.id) { cl -> cl.copy(keyframes = cl.keyframes + (key to kfClipboard.map { it.copy(t = (it.t + off).coerceAtLeast(0)) })) }
    }

    // ---------- effects / transitions ----------
    fun addFx(type: String) {
        val c = selected
        if (c == null || c.track != TrackType.VIDEO) { say(tr("Pilih klip video untuk menerapkan efek", "Select a video clip to apply effects")); return }
        update(c.id) { it.copy(effects = it.effects + Fx(type = type)) }
    }
    fun removeFx(fxId: String) = updateSel { c -> c.copy(effects = c.effects.filter { it.id != fxId }, keyframes = c.keyframes - ("fx:$fxId")) }

    /** Transition di sambungan klip terpilih -> klip berikutnya. */
    fun setTransition(type: String?, durMs: Long, intensity: Float) {
        val p = project ?: return; val c = selected ?: return
        val main = TimelineOps.main(p); val i = main.indexOfFirst { it.id == c.id }
        if (i < 0 || i >= main.lastIndex) { say(tr("Pilih klip video (bukan yang terakhir)", "Select a video clip (not the last one)")); return }
        val next = main[i + 1]
        val t = type?.let { Transition(it, durMs, intensity) }
        commit("tr") { q -> TimelineOps.update(TimelineOps.update(q, c.id) { it.copy(trOut = t) }, next.id) { it.copy(trIn = t) } }
    }
}
