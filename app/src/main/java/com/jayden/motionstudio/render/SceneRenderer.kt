package com.jayden.motionstudio.render

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.opengl.GLUtils
import android.os.Handler
import android.os.Looper
import com.jayden.motionstudio.effects.FxPreset
import com.jayden.motionstudio.effects.PresetCatalog
import com.jayden.motionstudio.engine.GlUtil
import com.jayden.motionstudio.engine.StackItem
import com.jayden.motionstudio.scene.BlendMode
import com.jayden.motionstudio.scene.Layer
import com.jayden.motionstudio.scene.Project
import com.jayden.motionstudio.scene.Transform
import com.jayden.motionstudio.scene.stateAt
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.min

/**
 * Compositor multi-layer. Satu fungsi gambar [drawScene] dipakai oleh preview DAN (nanti) export,
 * dengan waktu proyek (ms) sebagai satu-satunya sumber waktu, jadi hasil keduanya identik dan deterministik.
 *
 * Alur per layer: bitmap -> (opsional) rantai efek ping-pong di FBO ukuran bitmap -> gambar ke kanvas
 * dengan matriks transform, opasitas, dan blend mode. Semua GL di GL thread. Shader gagal -> dilewati + dilaporkan.
 */
class SceneRenderer(
    private val context: Context,
    private val bitmaps: LayerBitmapCache,
    private val onError: (String) -> Unit
) : GLSurfaceView.Renderer {

    private val main = Handler(Looper.getMainLooper())
    @Volatile var project: Project = Project()
    @Volatile var timeMs: Long = 0
    @Volatile var showOriginal: Boolean = false     // tampilkan tanpa efek
    @Volatile private var presets: Map<String, FxPreset> = emptyMap()
    fun setPresets(list: List<FxPreset>) { presets = list.associateBy { it.id } }

    private var viewW = 1; private var viewH = 1
    private var vertexSrc = ""; private var layerProg = 0; private var passthrough = 0
    private val programs = HashMap<String, Int>(); private val failed = HashSet<String>()
    private val auxTex = HashMap<String, Int>(); private val auxFailed = HashSet<String>()
    private class LayerTex(val id: Int, val w: Int, val h: Int)
    private val layerTex = HashMap<String, LayerTex>()
    private class Pair2(val fbo: IntArray, val tex: IntArray)
    private val fboCache = LinkedHashMap<String, Pair2>()
    private var errorOnce = false

    private val posBuf: FloatBuffer = fb(floatArrayOf(-1f, -1f, 1f, -1f, -1f, 1f, 1f, 1f))
    private val uvBuf: FloatBuffer = fb(floatArrayOf(0f, 0f, 1f, 0f, 0f, 1f, 1f, 1f))
    private fun fb(a: FloatArray): FloatBuffer = ByteBuffer.allocateDirect(a.size * 4).order(ByteOrder.nativeOrder()).asFloatBuffer().apply { put(a); position(0) }

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        // Context baru: semua objek GL lama tidak berlaku. Bitmap tetap di LayerBitmapCache, jadi tekstur di-upload ulang otomatis.
        programs.clear(); failed.clear(); auxTex.clear(); auxFailed.clear(); layerTex.clear(); layerKeys.clear(); fboCache.clear(); errorOnce = false
        GLES20.glDisable(GLES20.GL_DEPTH_TEST)
        try {
            vertexSrc = asset("shaders/common.vert")
            passthrough = GlUtil.link(vertexSrc, asset("shaders/passthrough.frag"))
            layerProg = GlUtil.link(asset("shaders/layer.vert"), asset("shaders/layer.frag"))
        } catch (e: Throwable) { report("Inisialisasi renderer gagal: ${e.message}") }
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) { viewW = width; viewH = height }

    override fun onDrawFrame(gl: GL10?) {
        val p = project
        // aspect-fit kanvas proyek ke view
        val s = min(viewW.toFloat() / p.width, viewH.toFloat() / p.height)
        val vw = (p.width * s).toInt().coerceAtLeast(1); val vh = (p.height * s).toInt().coerceAtLeast(1)
        GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, 0)
        GLES20.glViewport(0, 0, viewW, viewH)
        GLES20.glClearColor(0f, 0f, 0f, 1f); GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT)
        try {
            drawScene(p, timeMs, 0, (viewW - vw) / 2, (viewH - vh) / 2, vw, vh)
        } catch (e: Throwable) {
            if (!errorOnce) { errorOnce = true; report("Render gagal: ${e.message}") }
        }
    }

    /** Gambar seluruh scene pada waktu t ke framebuffer [targetFbo] (0 = layar) di viewport yang diberikan. */
    fun drawScene(p: Project, t: Long, targetFbo: Int, vx: Int, vy: Int, vw: Int, vh: Int) {
        GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, targetFbo)
        GLES20.glViewport(vx, vy, vw, vh)
        val c = p.bgColor
        GLES20.glClearColor(((c shr 16) and 255) / 255f, ((c shr 8) and 255) / 255f, (c and 255) / 255f, 1f)
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT)
        if (layerProg == 0) return
        val live = p.layers.toList()
        bitmaps.prune(live)
        // buang tekstur layer yang sudah dihapus
        val liveIds = live.map { it.id }.toSet()
        layerKeys.keys.filter { it !in liveIds }.forEach { id ->
            layerTex.remove("$id#cur")?.let { GLES20.glDeleteTextures(1, intArrayOf(it.id), 0) }; layerKeys.remove(id)
        }
        for (layer in live) {
            if (!layer.isActiveAt(t)) continue
            val entry = bitmaps.get(layer) ?: continue
            val lt = layerTexture(layer.id, entry.key, entry.bitmap)
            val st = layer.stateAt(t)
            if (st.opacity <= 0.001f) continue
            val fxTex = if (showOriginal) 0 else runEffects(layer, lt, t)
            // ---- komposit ke target
            GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, targetFbo)
            GLES20.glViewport(vx, vy, vw, vh)
            GLES20.glEnable(GLES20.GL_BLEND)
            when (layer.blend) {
                BlendMode.NORMAL -> GLES20.glBlendFunc(GLES20.GL_ONE, GLES20.GL_ONE_MINUS_SRC_ALPHA)
                BlendMode.ADD -> GLES20.glBlendFunc(GLES20.GL_ONE, GLES20.GL_ONE)
                BlendMode.SCREEN -> GLES20.glBlendFunc(GLES20.GL_ONE, GLES20.GL_ONE_MINUS_SRC_COLOR)
                BlendMode.MULTIPLY -> GLES20.glBlendFunc(GLES20.GL_DST_COLOR, GLES20.GL_ONE_MINUS_SRC_ALPHA)
            }
            GLES20.glUseProgram(layerProg)
            val m = Transform.clipMatrix(st, lt.w, lt.h, p.width, p.height)
            GLES20.glUniformMatrix3fv(GLES20.glGetUniformLocation(layerProg, "uM"), 1, false, m, 0)
            GLES20.glUniform1f(GLES20.glGetUniformLocation(layerProg, "uOpacity"), st.opacity)
            GLES20.glUniform1f(GLES20.glGetUniformLocation(layerProg, "uHasFx"), if (fxTex != 0) 1f else 0f)
            GLES20.glActiveTexture(GLES20.GL_TEXTURE0); GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, if (fxTex != 0) fxTex else lt.id)
            GLES20.glUniform1i(GLES20.glGetUniformLocation(layerProg, "uTex"), 0)
            GLES20.glActiveTexture(GLES20.GL_TEXTURE1); GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, lt.id)
            GLES20.glUniform1i(GLES20.glGetUniformLocation(layerProg, "uAlpha"), 1)
            GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
            quad(layerProg)
            GLES20.glDisable(GLES20.GL_BLEND)
        }
    }

    /** Harus dipanggil di GL thread. Render ke FBO berukuran kanvas proyek, baca piksel, balik vertikal. */
    fun snapshotNow(t: Long): Bitmap? {
        val p = project; val w = p.width; val h = p.height
        val tex = IntArray(1); val fbo = IntArray(1)
        GLES20.glGenTextures(1, tex, 0); GLES20.glGenFramebuffers(1, fbo, 0)
        try {
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, tex[0]); texParams()
            GLES20.glTexImage2D(GLES20.GL_TEXTURE_2D, 0, GLES20.GL_RGBA, w, h, 0, GLES20.GL_RGBA, GLES20.GL_UNSIGNED_BYTE, null)
            GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, fbo[0])
            GLES20.glFramebufferTexture2D(GLES20.GL_FRAMEBUFFER, GLES20.GL_COLOR_ATTACHMENT0, GLES20.GL_TEXTURE_2D, tex[0], 0)
            if (GLES20.glCheckFramebufferStatus(GLES20.GL_FRAMEBUFFER) != GLES20.GL_FRAMEBUFFER_COMPLETE) return null
            drawScene(p, t, fbo[0], 0, 0, w, h)
            val buf = ByteBuffer.allocateDirect(w * h * 4).order(ByteOrder.nativeOrder())
            GLES20.glReadPixels(0, 0, w, h, GLES20.GL_RGBA, GLES20.GL_UNSIGNED_BYTE, buf)
            val raw = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888); buf.position(0); raw.copyPixelsFromBuffer(buf)
            val m = android.graphics.Matrix().apply { postScale(1f, -1f) }   // GL: baris 0 = bawah
            return Bitmap.createBitmap(raw, 0, 0, w, h, m, true).also { raw.recycle() }
        } finally {
            GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, 0)
            GLES20.glDeleteFramebuffers(1, fbo, 0); GLES20.glDeleteTextures(1, tex, 0)
        }
    }

    // ------------------------------------------------------------ efek per layer
    /** Jalankan rantai efek layer. Mengembalikan id tekstur hasil, atau 0 jika layer tidak punya efek aktif. */
    private fun runEffects(layer: Layer, lt: LayerTex, t: Long): Int {
        val active = layer.effects.filter { it.enabled && it.intensity.valueAt(t) > 0.001f }
        if (active.isEmpty()) return 0
        val pair = fbos(lt.w, lt.h)
        var input = lt.id; var cur = -1
        val timeSec = t / 1000f      // waktu proyek, bukan jam dinding -> preview == export
        for (e in active) {
            val intensity = e.intensity.valueAt(t).coerceIn(0f, 1f)
            val passes: List<Triple<String, com.jayden.motionstudio.effects.FxLayer?, String?>> = when (e.kind) {
                StackItem.Kind.EFFECT -> listOf(Triple("shaders/effects/fx_${e.refId}.frag", null, null))
                StackItem.Kind.PRESET -> presets[e.refId]?.layers?.map { Triple("shaders/family/fx_${it.family}.frag", it, null) } ?: emptyList()
                StackItem.Kind.LUT -> listOf(Triple("shaders/lut.frag", null, "lut_${e.refId}"))
                StackItem.Kind.OVERLAY -> listOf(Triple("shaders/overlay.frag", null, "ov_${e.refId}"))
            }
            for ((path, fx, aux) in passes) {
                val prog = program(path) ?: continue
                val auxId = if (aux != null) (auxTexture(aux) ?: continue) else 0
                val target = if (cur == 0) 1 else 0
                GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, pair.fbo[target])
                GLES20.glViewport(0, 0, lt.w, lt.h)
                GLES20.glUseProgram(prog)
                GLES20.glActiveTexture(GLES20.GL_TEXTURE0); GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, input)
                GLES20.glUniform1i(GLES20.glGetUniformLocation(prog, "uTex"), 0)
                if (auxId != 0) {
                    GLES20.glActiveTexture(GLES20.GL_TEXTURE1); GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, auxId)
                    GLES20.glUniform1i(GLES20.glGetUniformLocation(prog, "uAux"), 1)
                    GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
                }
                if (fx != null) PresetCatalog.applyUniforms(prog, fx, timeSec, intensity, lt.w, lt.h)
                else {
                    GLES20.glUniform1f(GLES20.glGetUniformLocation(prog, "uTime"), timeSec)
                    GLES20.glUniform1f(GLES20.glGetUniformLocation(prog, "uIntensity"), intensity)
                    GLES20.glUniform2f(GLES20.glGetUniformLocation(prog, "uRes"), lt.w.toFloat(), lt.h.toFloat())
                }
                quad(prog)
                input = pair.tex[target]; cur = target
            }
        }
        return if (cur < 0) 0 else input
    }

    private fun fbos(w: Int, h: Int): Pair2 {
        val key = "${w}x$h"
        fboCache[key]?.let { return it }
        if (fboCache.size >= 6) { // batasi memori: buang yang paling lama
            val oldest = fboCache.keys.first(); fboCache.remove(oldest)?.let { GLES20.glDeleteFramebuffers(2, it.fbo, 0); GLES20.glDeleteTextures(2, it.tex, 0) }
        }
        val fbo = IntArray(2); val tex = IntArray(2)
        GLES20.glGenTextures(2, tex, 0); GLES20.glGenFramebuffers(2, fbo, 0)
        for (i in 0..1) {
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, tex[i]); texParams()
            GLES20.glTexImage2D(GLES20.GL_TEXTURE_2D, 0, GLES20.GL_RGBA, w, h, 0, GLES20.GL_RGBA, GLES20.GL_UNSIGNED_BYTE, null)
            GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, fbo[i])
            GLES20.glFramebufferTexture2D(GLES20.GL_FRAMEBUFFER, GLES20.GL_COLOR_ATTACHMENT0, GLES20.GL_TEXTURE_2D, tex[i], 0)
            val st = GLES20.glCheckFramebufferStatus(GLES20.GL_FRAMEBUFFER)
            if (st != GLES20.GL_FRAMEBUFFER_COMPLETE) report("Framebuffer tidak lengkap ${w}x$h (status=$st)")
        }
        return Pair2(fbo, tex).also { fboCache[key] = it }
    }

    // ------------------------------------------------------------ tekstur layer
    private fun layerTexture(layerId: Long, key: String, b: Bitmap): LayerTex {
        val ck = "$layerId#cur"
        val cached = layerTex[ck]
        if (cached != null && layerKeys[layerId] == key) return cached
        cached?.let { GLES20.glDeleteTextures(1, intArrayOf(it.id), 0) }
        val t = IntArray(1); GLES20.glGenTextures(1, t, 0)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, t[0]); texParams()
        GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, b, 0)
        return LayerTex(t[0], b.width, b.height).also { layerTex[ck] = it; layerKeys[layerId] = key }
    }
    private val layerKeys = HashMap<Long, String>()

    private fun auxTexture(name: String): Int? {
        auxTex[name]?.let { return it }
        if (name in auxFailed) return null
        val resId = context.resources.getIdentifier(name, "drawable", context.packageName)
        if (resId == 0) { auxFailed.add(name); report("Aset tidak ditemukan: $name"); return null }
        val o = BitmapFactory.Options().apply { inScaled = false; inPreferredConfig = Bitmap.Config.ARGB_8888 }
        val bmp = BitmapFactory.decodeResource(context.resources, resId, o) ?: run { auxFailed.add(name); report("Gagal decode aset: $name"); return null }
        val t = IntArray(1); GLES20.glGenTextures(1, t, 0)
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0); GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, t[0]); texParams()
        GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, bmp, 0); bmp.recycle()
        auxTex[name] = t[0]; return t[0]
    }

    private fun program(path: String): Int? {
        programs[path]?.let { return it }
        if (path in failed) return null
        return try { GlUtil.link(vertexSrc, asset(path)).also { programs[path] = it } }
        catch (e: Throwable) { failed.add(path); report("Shader gagal ($path): ${e.message}"); null }
    }

    private fun quad(prog: Int) {
        val aPos = GLES20.glGetAttribLocation(prog, "aPos"); val aUv = GLES20.glGetAttribLocation(prog, "aUv")
        GLES20.glEnableVertexAttribArray(aPos); GLES20.glVertexAttribPointer(aPos, 2, GLES20.GL_FLOAT, false, 0, posBuf)
        GLES20.glEnableVertexAttribArray(aUv); GLES20.glVertexAttribPointer(aUv, 2, GLES20.GL_FLOAT, false, 0, uvBuf)
        GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)
        GLES20.glDisableVertexAttribArray(aPos); GLES20.glDisableVertexAttribArray(aUv)
    }

    private fun texParams() {
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE)
    }

    private fun asset(path: String) = context.assets.open(path).bufferedReader().use { it.readText() }
    private fun report(msg: String) { main.post { onError(msg) } }
}

/** Ambil satu frame proyek pada waktu t sebagai Bitmap (ARGB, orientasi normal). Dijalankan di GL thread lewat GLSurfaceView.queueEvent. */
fun SceneRenderer.snapshot(view: GLSurfaceView, timeMs: Long, onDone: (Bitmap?) -> Unit) {
    view.queueEvent {
        val bmp = try { snapshotNow(timeMs) } catch (e: Throwable) { null }
        view.post { onDone(bmp) }
    }
}
