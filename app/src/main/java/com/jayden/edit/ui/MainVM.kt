package com.jayden.edit.ui

import android.app.Application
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

class MainVM(app: Application) : AndroidViewModel(app) {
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

    private val undo = ArrayDeque<Project>()
    private val redo = ArrayDeque<Project>()
    private var dirty = false
    private var lastKey: String? = null
    private var lastTime = 0L

    init {
        viewModelScope.launch {
            while (true) { delay(Prefs.autosaveSec * 1000L); if (dirty) save() }
        }
    }

    fun say(s: String) { toast.tryEmit(s) }
    val selected: Clip? get() = project?.let { TimelineOps.find(it, selectedId) }

    // ---------- project lifecycle ----------
    fun open(id: String, onReady: () -> Unit = {}) = viewModelScope.launch {
        project = repo.load(id); undo.clear(); redo.clear(); updUndo(); selectedId = null; playheadMs = 0; dirty = false
        project?.let { p -> TimelineOps.clips(p, TrackType.AUDIO).forEach { analyze(it) } }
        onReady()
    }

    fun create(uris: List<Uri>, template: Template? = null, onReady: (String) -> Unit) = viewModelScope.launch {
        val clips = withContext(Dispatchers.IO) { uris.map { MediaUtil.toClip(getApplication(), it) } }
        val n = projects.value.size + 1
        val name = template?.let { tr(it.id, it.en) + " $n" } ?: "Project %03d".format(n)
        var p = if (template != null) Templates.build(template, clips, name) else {
            var q = Project(name = name)
            clips.forEach { q = TimelineOps.add(q, it) }; q
        }
        val firstVideo = withContext(Dispatchers.IO) {
            clips.firstOrNull { it.track == TrackType.VIDEO }?.let { MediaUtil.probe(getApplication(), Uri.parse(it.uri)) }
        }
        if (template == null && firstVideo != null && firstVideo.w > 0)
            p = if (firstVideo.h > firstVideo.w) p.copy(aspectW = 9, aspectH = 16) else p.copy(aspectW = 16, aspectH = 9)
        repo.save(p); onReady(p.id)
    }

    suspend fun save() {
        project?.let { repo.save(it); dirty = false }
    }
    fun saveNow() = viewModelScope.launch { save(); say(tr("Project disimpan", "Project saved")) }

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

    fun addMedia(uris: List<Uri>) = viewModelScope.launch {
        val clips = withContext(Dispatchers.IO) { uris.map { MediaUtil.toClip(getApplication(), it) } }
        clips.forEach { c0 ->
            val c = if (c0.track == TrackType.AUDIO) c0.copy(startMs = playheadMs) else c0
            commit { TimelineOps.add(it, c) }
            if (c.track == TrackType.AUDIO) analyze(c)
        }
    }

    fun analyze(c: Clip) = viewModelScope.launch {
        if (waves.containsKey(c.uri)) return@launch
        val r = AudioAnalyzer.analyze(getApplication(), Uri.parse(c.uri))
        waves[c.uri] = r.waveform
        if (c.beats.isEmpty()) project?.let { p -> if (TimelineOps.find(p, c.id) != null) update(c.id) { it.copy(beats = r.beatsMs) } }
    }

    fun addText(text: String) {
        val c = Clip(track = TrackType.TEXT, text = text, name = text, startMs = playheadMs, srcOutMs = 3000)
        commit { TimelineOps.add(it, c) }; selectedId = c.id
    }
    fun addSticker(emoji: String) {
        val c = Clip(track = TrackType.STICKER, text = emoji, name = emoji, startMs = playheadMs, srcOutMs = 3000, textSize = 200f)
        commit { TimelineOps.add(it, c) }; selectedId = c.id
    }

    fun split() { val id = selectedId ?: return; commit { TimelineOps.split(it, id, playheadMs) } }
    fun delete() { val id = selectedId ?: return; commit { TimelineOps.remove(it, id) }; selectedId = null }
    fun duplicate() { val id = selectedId ?: return; commit { TimelineOps.duplicate(it, id) } }
    fun moveClip(id: String, ms: Long) = commit { p -> TimelineOps.move(p, id, TimelineOps.snap(p, ms, playheadMs, ignoreId = id)) }
    fun trimStart(id: String, d: Long) = commit("trimS") { TimelineOps.trimStart(it, id, d) }
    fun trimEnd(id: String, d: Long) = commit("trimE") { TimelineOps.trimEnd(it, id, d) }

    fun freezeFrame() {
        val c = selected ?: return
        if (c.track != TrackType.VIDEO || c.isImage) { say(tr("Pilih klip video", "Select a video clip")); return }
        viewModelScope.launch {
            val srcMs = c.srcInMs + ((playheadMs - c.startMs) * c.speed).toLong()
            val uri = withContext(Dispatchers.IO) { MediaUtil.extractFrame(getApplication(), c.uri, srcMs) }
            if (uri == null) { say("Gagal / Failed"); return@launch }
            commit { p ->
                val s = TimelineOps.split(p, c.id, playheadMs)
                val right = TimelineOps.main(s).firstOrNull { it.startMs >= playheadMs && it.id != c.id } ?: return@commit s
                val frozen = Clip(track = TrackType.VIDEO, uri = uri, name = "Freeze", isImage = true, srcOutMs = 2000)
                val list = TimelineOps.main(s).toMutableList()
                list.add(list.indexOfFirst { it.id == right.id }, frozen)
                s.copy(tracks = s.tracks.map { if (it.type == TrackType.VIDEO) it.copy(clips = list) else it }).let { TimelineOps.update(it, frozen.id) { f -> f } }
            }
        }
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
        if (kfClipboard.isEmpty()) return
        val off = (playheadMs - c.startMs) - kfClipboard.first().t
        update(c.id) { cl -> cl.copy(keyframes = cl.keyframes + (key to kfClipboard.map { it.copy(t = (it.t + off).coerceAtLeast(0)) })) }
    }

    // ---------- effects / transitions ----------
    fun addFx(type: String) { val c = selected ?: return; if (c.track == TrackType.VIDEO) update(c.id) { it.copy(effects = it.effects + Fx(type = type)) } }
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
