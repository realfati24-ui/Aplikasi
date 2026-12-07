package com.jayden.motionstudio.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.jayden.motionstudio.engine.StackItem
import com.jayden.motionstudio.scene.AnimatedFloat
import com.jayden.motionstudio.scene.Layer
import com.jayden.motionstudio.scene.LayerContent
import com.jayden.motionstudio.scene.LayerEffect
import com.jayden.motionstudio.scene.LayerType
import com.jayden.motionstudio.scene.Project
import com.jayden.motionstudio.scene.ProjectJson
import java.util.concurrent.atomic.AtomicLong

/**
 * Pemegang state editor. Project berisi objek mutable biasa, jadi setiap perubahan memanggil [touch]
 * (menaikkan [version]) agar Compose menggambar ulang. Undo/redo memakai snapshot JSON proyek.
 */
class StudioState(initial: Project = Project()) {
    var project by mutableStateOf(initial); private set
    var version by mutableIntStateOf(0); private set
    var selectedId by mutableLongStateOf(-1L)
    var timeMs by mutableLongStateOf(0L)
    var playing by mutableStateOf(false)
    var autoKey by mutableStateOf(true)
    var loop by mutableStateOf(false)

    private val undoStack = ArrayDeque<String>()
    private val redoStack = ArrayDeque<String>()
    private val uid = AtomicLong(1)
    fun nextUid() = uid.getAndIncrement()

    val selected: Layer? get() { version; return project.find(selectedId) }

    fun touch() { version++ }

    /** Panggil SEBELUM mengubah sesuatu (sekali per aksi / awal drag). */
    fun checkpoint() {
        undoStack.addLast(ProjectJson.encode(project))
        if (undoStack.size > 60) undoStack.removeFirst()
        redoStack.clear()
    }
    val canUndo get() = undoStack.isNotEmpty()
    val canRedo get() = redoStack.isNotEmpty()

    private fun restore(json: String) {
        project = ProjectJson.decode(json, { _, _ -> null }, ::nextUid)
        if (project.find(selectedId) == null) selectedId = project.layers.lastOrNull()?.id ?: -1L
        timeMs = timeMs.coerceIn(0, project.durationMs); touch()
    }
    fun undo() { if (undoStack.isEmpty()) return; redoStack.addLast(ProjectJson.encode(project)); restore(undoStack.removeLast()) }
    fun redo() { if (redoStack.isEmpty()) return; undoStack.addLast(ProjectJson.encode(project)); restore(redoStack.removeLast()) }

    /** Dipakai saat membuka proyek: ganti proyek tanpa membuat langkah undo (riwayat kosong). */
    fun setLoaded(p: Project) { project = p; selectedId = p.layers.lastOrNull()?.id ?: -1L; timeMs = 0; undoStack.clear(); redoStack.clear(); touch() }

    fun replaceProject(p: Project) { checkpoint(); project = p; selectedId = p.layers.lastOrNull()?.id ?: -1L; timeMs = 0; touch() }

    // ------------------------------------------------------------ layer
    fun addLayer(name: String, type: LayerType, content: LayerContent, fitW: Int = 0, fitH: Int = 0): Layer {
        checkpoint()
        val l = Layer(project.nextId(), name, type, content, timeMs, (timeMs + 5000).coerceAtMost(project.durationMs.coerceAtLeast(timeMs + 1000)))
        if (l.endMs <= l.startMs) l.endMs = l.startMs + 1000
        if (fitW > 0 && fitH > 0) {                       // gambar: muat ke dalam kanvas
            val s = minOf(project.width.toFloat() / fitW, project.height.toFloat() / fitH)
            l.scaleX.base = s; l.scaleY.base = s
        }
        project.add(l); selectedId = l.id; touch(); return l
    }

    fun deleteSelected() { val l = selected ?: return; checkpoint(); project.remove(l.id); selectedId = project.layers.lastOrNull()?.id ?: -1L; touch() }
    fun duplicateSelected() { val l = selected ?: return; checkpoint(); project.duplicate(l.id)?.let { selectedId = it.id }; touch() }
    fun splitSelected() { val l = selected ?: return; checkpoint(); project.split(l.id, timeMs)?.let { selectedId = it.id } ; touch() }
    fun moveSelected(delta: Int) { val l = selected ?: return; checkpoint(); project.moveLayer(l.id, delta); touch() }

    // ------------------------------------------------------------ properti + keyframe
    /**
     * Ubah nilai properti pada waktu playhead. Properti beranimasi -> set/update keyframe di playhead (jika autoKey),
     * properti statis -> ubah nilai dasar. Tidak memanggil checkpoint (pemanggil melakukannya di awal drag).
     */
    fun setProp(p: AnimatedFloat, v: Float) {
        if (p.isAnimated) { if (autoKey) p.setKey(timeMs, v) else p.base = v }
        else p.base = v
        touch()
    }

    fun toggleKey(p: AnimatedFloat) {
        checkpoint()
        val i = p.keyIndexAt(timeMs, project.frameMs())
        if (i >= 0) {
            if (p.keys.size == 1) p.base = p.keys[0].value          // keyframe terakhir dihapus -> nilai tetap
            p.removeKeyAt(p.keys[i].timeMs)
        } else p.setKey(timeMs, p.valueAt(timeMs))
        touch()
    }

    fun addEffect(kind: StackItem.Kind, refId: String, name: String) {
        val l = selected ?: return; checkpoint()
        l.effects.add(LayerEffect(nextUid(), kind, refId, name)); touch()
    }
    fun removeEffect(uid: Long) { val l = selected ?: return; checkpoint(); l.effects.removeAll { it.uid == uid }; touch() }
    fun moveEffect(uid: Long, d: Int) {
        val l = selected ?: return; val i = l.effects.indexOfFirst { it.uid == uid }; val j = i + d
        if (i < 0 || j !in l.effects.indices) return
        checkpoint(); val e = l.effects.removeAt(i); l.effects.add(j, e); touch()
    }

    fun seek(t: Long) { timeMs = t.coerceIn(0, project.durationMs) }
}
