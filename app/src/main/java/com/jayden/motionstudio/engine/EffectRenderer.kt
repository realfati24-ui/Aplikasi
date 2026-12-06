package com.jayden.motionstudio.engine

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.opengl.GLUtils
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import com.jayden.motionstudio.effects.FxLayer
import com.jayden.motionstudio.effects.FxPreset
import com.jayden.motionstudio.effects.PresetCatalog
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.min

/**
 * Merender satu gambar melalui effect stack (ping-pong framebuffer, tanpa feedback loop).
 * Semua operasi GL berjalan di GL thread. Bitmap HARUS sudah di-flip vertikal (lihat ImageLoader),
 * karena semua pass memakai UV = posisi*0.5+0.5.
 * Jika sebuah shader gagal compile, efek itu dilewati dan error dilaporkan ke onError.
 */
class EffectRenderer(
    private val context: Context,
    private val onError: (String) -> Unit
) : GLSurfaceView.Renderer {

    private val main = Handler(Looper.getMainLooper())
    private val lock = Any()
    private var bitmap: Bitmap? = null
    private var needUpload = false

    @Volatile private var stack: List<StackItem> = emptyList()
    @Volatile private var presets: Map<String, FxPreset> = emptyMap()
    @Volatile var showOriginal: Boolean = false

    private var viewW = 1
    private var viewH = 1
    private var imgW = 0
    private var imgH = 0
    private var srcTex = 0
    private val fbo = IntArray(2)
    private val fboTex = IntArray(2)
    private var fboW = 0
    private var fboH = 0
    private val programs = HashMap<String, Int>()
    private val failed = HashSet<String>()
    private val auxTex = HashMap<String, Int>()
    private val auxFailed = HashSet<String>()
    private var vertexSrc = ""
    private var passthrough = 0
    private var frameErrorReported = false
    private val t0 = SystemClock.elapsedRealtime()

    private val posBuf: FloatBuffer = buf(floatArrayOf(-1f, -1f, 1f, -1f, -1f, 1f, 1f, 1f))
    private val uvBuf: FloatBuffer = buf(floatArrayOf(0f, 0f, 1f, 0f, 0f, 1f, 1f, 1f))

    private fun buf(a: FloatArray): FloatBuffer =
        ByteBuffer.allocateDirect(a.size * 4).order(ByteOrder.nativeOrder()).asFloatBuffer().apply { put(a); position(0) }

    // ------------------------------------------------------------ API (thread mana pun)
    fun setBitmap(b: Bitmap) = synchronized(lock) { bitmap = b; needUpload = true }
    fun setStack(list: List<StackItem>) { stack = list.toList() }
    fun setPresets(list: List<FxPreset>) { presets = list.associateBy { it.id } }

    // ------------------------------------------------------------ GLSurfaceView.Renderer
    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        // Context baru (awal / setelah context loss): semua objek GL lama tidak berlaku.
        programs.clear(); failed.clear(); auxTex.clear(); auxFailed.clear()
        srcTex = 0; fbo.fill(0); fboTex.fill(0); fboW = 0; fboH = 0
        GLES20.glDisable(GLES20.GL_DEPTH_TEST); GLES20.glDisable(GLES20.GL_BLEND)
        frameErrorReported = false
        try {
            vertexSrc = readAsset("shaders/common.vert")
            passthrough = GlUtil.link(vertexSrc, readAsset("shaders/passthrough.frag"))
        } catch (e: Throwable) { report("Inisialisasi renderer gagal: ${e.message}") }
        synchronized(lock) { if (bitmap != null) needUpload = true }
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) { viewW = width; viewH = height }

    override fun onDrawFrame(gl: GL10?) {
        GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, 0)
        GLES20.glViewport(0, 0, viewW, viewH)
        GLES20.glClearColor(0.031f, 0.043f, 0.071f, 1f)
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT)
        try {
            synchronized(lock) { if (needUpload) { upload(); needUpload = false } }
            if (srcTex == 0 || passthrough == 0) return
            ensureTargets(imgW, imgH)
            var input = srcTex
            var cur = -1
            val time = (SystemClock.elapsedRealtime() - t0) / 1000f
            if (!showOriginal) {
                for (item in stack) {
                    if (!item.enabled) continue
                    for (pass in layersOf(item)) {
                        val path = pass.path
                        val layer = pass.layer
                        val prog = program(path) ?: continue
                        val auxId = if (pass.aux != null) (auxTexture(pass.aux) ?: continue) else 0
                        val target = if (cur == 0) 1 else 0
                        GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, fbo[target])
                        GLES20.glViewport(0, 0, imgW, imgH)
                        GLES20.glUseProgram(prog)
                        bindInput(prog, input)
                        if (auxId != 0) bindAux(prog, auxId)
                        if (layer != null) {
                            PresetCatalog.applyUniforms(prog, layer, time, item.intensity, imgW, imgH)
                        } else {
                            GLES20.glUniform1f(GLES20.glGetUniformLocation(prog, "uTime"), time)
                            GLES20.glUniform1f(GLES20.glGetUniformLocation(prog, "uIntensity"), item.intensity)
                            GLES20.glUniform2f(GLES20.glGetUniformLocation(prog, "uRes"), imgW.toFloat(), imgH.toFloat())
                        }
                        drawQuad(prog)
                        input = fboTex[target]; cur = target
                    }
                }
            }
            // present ke layar, aspect-fit
            GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, 0)
            val s = min(viewW.toFloat() / imgW, viewH.toFloat() / imgH)
            val vw = (imgW * s).toInt().coerceAtLeast(1); val vh = (imgH * s).toInt().coerceAtLeast(1)
            GLES20.glViewport((viewW - vw) / 2, (viewH - vh) / 2, vw, vh)
            GLES20.glUseProgram(passthrough)
            bindInput(passthrough, input)
            drawQuad(passthrough)
        } catch (e: Throwable) {
            if (!frameErrorReported) { frameErrorReported = true; report("Render gagal: ${e.message}") }
        }
    }

    // ------------------------------------------------------------ internal
    /** Satu render pass: shader + (opsional) layer preset + (opsional) tekstur tambahan di unit 1. */
    private class Pass(val path: String, val layer: FxLayer?, val aux: String? = null)

    private fun layersOf(item: StackItem): List<Pass> = when (item.kind) {
        StackItem.Kind.EFFECT -> listOf(Pass("shaders/effects/fx_${item.refId}.frag", null))
        StackItem.Kind.PRESET -> presets[item.refId]?.layers
            ?.map { Pass("shaders/family/fx_${it.family}.frag", it) } ?: emptyList()
        StackItem.Kind.LUT -> listOf(Pass("shaders/lut.frag", null, "lut_${item.refId}"))
        StackItem.Kind.OVERLAY -> listOf(Pass("shaders/overlay.frag", null, "ov_${item.refId}"))
    }

    /** Muat drawable (strip LUT / overlay) sebagai tekstur, di-cache. Tanpa scaling density. */
    private fun auxTexture(name: String): Int? {
        auxTex[name]?.let { return it }
        if (name in auxFailed) return null
        val resId = context.resources.getIdentifier(name, "drawable", context.packageName)
        if (resId == 0) { auxFailed.add(name); report("Aset tidak ditemukan: $name"); return null }
        val opts = BitmapFactory.Options().apply { inScaled = false; inPreferredConfig = Bitmap.Config.ARGB_8888 }
        val bmp = BitmapFactory.decodeResource(context.resources, resId, opts)
        if (bmp == null) { auxFailed.add(name); report("Gagal decode aset: $name"); return null }
        val t = IntArray(1)
        GLES20.glGenTextures(1, t, 0)
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, t[0])
        texParams()
        GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, bmp, 0)
        bmp.recycle()
        auxTex[name] = t[0]
        return t[0]
    }

    private fun bindAux(prog: Int, tex: Int) {
        GLES20.glActiveTexture(GLES20.GL_TEXTURE1)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, tex)
        GLES20.glUniform1i(GLES20.glGetUniformLocation(prog, "uAux"), 1)
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
    }

    private fun program(path: String): Int? {
        programs[path]?.let { return it }
        if (path in failed) return null
        return try {
            GlUtil.link(vertexSrc, readAsset(path)).also { programs[path] = it }
        } catch (e: Throwable) {
            failed.add(path); report("Shader gagal ($path): ${e.message}"); null
        }
    }

    private fun bindInput(prog: Int, tex: Int) {
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, tex)
        GLES20.glUniform1i(GLES20.glGetUniformLocation(prog, "uTex"), 0)
    }

    private fun drawQuad(prog: Int) {
        val aPos = GLES20.glGetAttribLocation(prog, "aPos")
        val aUv = GLES20.glGetAttribLocation(prog, "aUv")
        GLES20.glEnableVertexAttribArray(aPos)
        GLES20.glVertexAttribPointer(aPos, 2, GLES20.GL_FLOAT, false, 0, posBuf)
        GLES20.glEnableVertexAttribArray(aUv)
        GLES20.glVertexAttribPointer(aUv, 2, GLES20.GL_FLOAT, false, 0, uvBuf)
        GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)
        GLES20.glDisableVertexAttribArray(aPos); GLES20.glDisableVertexAttribArray(aUv)
    }

    private fun texParams() {
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE)
    }

    private fun upload() {
        val b = bitmap ?: return
        if (srcTex == 0) { val t = IntArray(1); GLES20.glGenTextures(1, t, 0); srcTex = t[0] }
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, srcTex)
        texParams()
        GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, b, 0)
        imgW = b.width; imgH = b.height
    }

    private fun ensureTargets(w: Int, h: Int) {
        if (w == fboW && h == fboH && fbo[0] != 0) return
        if (fbo[0] != 0) { GLES20.glDeleteFramebuffers(2, fbo, 0); GLES20.glDeleteTextures(2, fboTex, 0) }
        GLES20.glGenTextures(2, fboTex, 0); GLES20.glGenFramebuffers(2, fbo, 0)
        for (i in 0..1) {
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, fboTex[i]); texParams()
            GLES20.glTexImage2D(GLES20.GL_TEXTURE_2D, 0, GLES20.GL_RGBA, w, h, 0, GLES20.GL_RGBA, GLES20.GL_UNSIGNED_BYTE, null)
            GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, fbo[i])
            GLES20.glFramebufferTexture2D(GLES20.GL_FRAMEBUFFER, GLES20.GL_COLOR_ATTACHMENT0, GLES20.GL_TEXTURE_2D, fboTex[i], 0)
            val st = GLES20.glCheckFramebufferStatus(GLES20.GL_FRAMEBUFFER)
            if (st != GLES20.GL_FRAMEBUFFER_COMPLETE) report("Framebuffer tidak lengkap (status=$st)")
        }
        GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, 0)
        fboW = w; fboH = h
    }

    private fun readAsset(path: String): String =
        context.assets.open(path).bufferedReader().use { it.readText() }

    private fun report(msg: String) { main.post { onError(msg) } }
}
