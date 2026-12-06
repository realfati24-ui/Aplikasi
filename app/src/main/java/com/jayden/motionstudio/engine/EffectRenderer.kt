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
import com.jayden.motionstudio.CrashLogger
import com.jayden.motionstudio.effects.EffectCatalog
import com.jayden.motionstudio.effects.FxLayer
import com.jayden.motionstudio.effects.FxPreset
import com.jayden.motionstudio.effects.PresetCatalog
import java.lang.ref.WeakReference
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.max
import kotlin.math.min

/**
 * Merender satu gambar melalui effect stack (ping-pong framebuffer, tanpa feedback loop).
 *
 * Anti-crash:
 *  - Setiap pass dibungkus try/catch + pengecekan glGetError. Efek yang gagal TIDAK menjatuhkan app:
 *    efek itu dilewati, dilaporkan lewat onItemFailed (UI mematikannya), dan sisa stack tetap dirender.
 *  - Semua callback GL (surface created/changed/draw) dilindungi try/catch.
 *  - Ukuran gambar dibatasi GL_MAX_TEXTURE_SIZE; OOM saat upload dilaporkan, bukan crash.
 *  - Render hanya berjalan saat ada perubahan (WHEN_DIRTY). Loop terus-menerus hanya jika ada efek beranimasi.
 *  - Context loss ditangani: semua objek GL dibuat ulang dari bitmap yang masih disimpan.
 *
 * Bitmap HARUS sudah di-flip vertikal (lihat ImageLoader): semua pass memakai UV = posisi*0.5+0.5.
 */
class EffectRenderer(
    private val context: Context,
    private val onError: (String) -> Unit,
    private val onItemFailed: (uid: Long, name: String, message: String) -> Unit
) : GLSurfaceView.Renderer {

    private val main = Handler(Looper.getMainLooper())
    private val lock = Any()
    private var bitmap: Bitmap? = null
    private var needUpload = false
    private var viewRef: WeakReference<GLSurfaceView>? = null

    @Volatile private var stack: List<StackItem> = emptyList()
    @Volatile private var presets: Map<String, FxPreset> = emptyMap()
    @Volatile private var animatedNow = false
    private val faulty = HashSet<Long>()          // hanya diakses di GL thread, kecuali lewat setStack (disinkronkan)
    private val faultyLock = Any()

    var showOriginal: Boolean = false
        set(v) { field = v; requestRender() }

    private var viewW = 1
    private var viewH = 1
    private var imgW = 0
    private var imgH = 0
    private var maxTex = 2048
    private var srcTex = 0
    private val fbo = IntArray(2)
    private val fboTex = IntArray(2)
    private var fboW = 0
    private var fboH = 0
    private val programs = HashMap<String, Int>()
    private val failedPrograms = HashMap<String, String>()
    private val auxTex = HashMap<String, Int>()
    private val auxFailed = HashMap<String, String>()
    private var vertexSrc = ""
    private var passthrough = 0
    private var frameErrorReported = false
    private val t0 = SystemClock.elapsedRealtime()
    private val animatedEffectIds: Set<String> by lazy {
        EffectCatalog.effects.filter { it.animated }.map { it.id }.toSet()
    }

    private val posBuf: FloatBuffer = buf(floatArrayOf(-1f, -1f, 1f, -1f, -1f, 1f, 1f, 1f))
    private val uvBuf: FloatBuffer = buf(floatArrayOf(0f, 0f, 1f, 0f, 0f, 1f, 1f, 1f))

    private fun buf(a: FloatArray): FloatBuffer =
        ByteBuffer.allocateDirect(a.size * 4).order(ByteOrder.nativeOrder()).asFloatBuffer().apply { put(a); position(0) }

    // ------------------------------------------------------------ API (aman dipanggil dari thread mana pun)
    fun attach(view: GLSurfaceView) { viewRef = WeakReference(view) }
    private fun requestRender() { viewRef?.get()?.requestRender() }

    fun setBitmap(b: Bitmap) { synchronized(lock) { bitmap = b; needUpload = true }; requestRender() }

    fun setStack(list: List<StackItem>) {
        stack = list.toList()
        // Item yang sudah dimatikan UI (atau dihapus) boleh dicoba lagi bila diaktifkan kembali.
        synchronized(faultyLock) {
            val enabledUids = list.filter { it.enabled }.map { it.uid }.toSet()
            faulty.retainAll(enabledUids)
        }
        requestRender()
    }

    fun setPresets(list: List<FxPreset>) { presets = list.associateBy { it.id }; requestRender() }

    // ------------------------------------------------------------ GLSurfaceView.Renderer
    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        try {
            // Context baru (awal / setelah context loss): objek GL lama tidak berlaku lagi.
            programs.clear(); failedPrograms.clear(); auxTex.clear(); auxFailed.clear()
            srcTex = 0; fbo.fill(0); fboTex.fill(0); fboW = 0; fboH = 0; passthrough = 0
            GLES20.glDisable(GLES20.GL_DEPTH_TEST); GLES20.glDisable(GLES20.GL_BLEND)
            frameErrorReported = false
            val v = IntArray(1)
            GLES20.glGetIntegerv(GLES20.GL_MAX_TEXTURE_SIZE, v, 0)
            maxTex = if (v[0] > 0) v[0] else 2048
            CrashLogger.gpuInfo = "${GLES20.glGetString(GLES20.GL_RENDERER)} | ${GLES20.glGetString(GLES20.GL_VERSION)} | maxTex=$maxTex"
            vertexSrc = readAsset("shaders/common.vert")
            passthrough = GlUtil.link(vertexSrc, readAsset("shaders/passthrough.frag"))
            synchronized(lock) { if (bitmap != null) needUpload = true }
        } catch (e: Throwable) {
            report("Inisialisasi renderer gagal: ${e.message}")
        }
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        viewW = max(width, 1); viewH = max(height, 1)
    }

    override fun onDrawFrame(gl: GL10?) {
        try {
            drawFrame()
        } catch (e: Throwable) {
            if (!frameErrorReported) { frameErrorReported = true; report("Render gagal: ${e.message ?: e.javaClass.simpleName}") }
            runCatching { GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, 0) }
        }
        if (animatedNow) requestRender()   // loop hanya bila ada efek beranimasi
    }

    // ------------------------------------------------------------ render
    private fun drawFrame() {
        GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, 0)
        GLES20.glViewport(0, 0, viewW, viewH)
        GLES20.glClearColor(0.031f, 0.043f, 0.071f, 1f)
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT)

        val pending: Bitmap? = synchronized(lock) { if (needUpload) { needUpload = false; bitmap } else null }
        if (pending != null) {
            try { upload(pending) } catch (e: Throwable) {
                srcTex = 0; report("Gagal mengunggah gambar ke GPU: ${e.message ?: e.javaClass.simpleName}")
            }
        }
        if (srcTex == 0 || passthrough == 0 || imgW <= 0 || imgH <= 0) { animatedNow = false; return }
        ensureTargets(imgW, imgH)

        var input = srcTex
        var cur = -1
        var anim = false
        val time = (SystemClock.elapsedRealtime() - t0) / 1000f

        if (!showOriginal) {
            for (item in stack) {
                if (!item.enabled || isFaulty(item.uid)) continue
                if (isAnimated(item)) anim = true
                val passes = layersOf(item)
                if (passes.isEmpty()) { failItem(item, "Preset tidak ditemukan di katalog"); continue }
                for (pass in passes) {
                    try {
                        val prog = program(pass.path)
                        val auxId = if (pass.aux != null) auxTexture(pass.aux) else 0
                        while (GLES20.glGetError() != GLES20.GL_NO_ERROR) { /* bersihkan error lama */ }
                        val target = if (cur == 0) 1 else 0
                        GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, fbo[target])
                        GLES20.glViewport(0, 0, imgW, imgH)
                        GLES20.glUseProgram(prog)
                        bindInput(prog, input)
                        if (auxId != 0) bindAux(prog, auxId)
                        val layer = pass.layer
                        if (layer != null) {
                            PresetCatalog.applyUniforms(prog, layer, time, item.intensity.coerceIn(0f, 1f), imgW, imgH)
                        } else {
                            GLES20.glUniform1f(GLES20.glGetUniformLocation(prog, "uTime"), time)
                            GLES20.glUniform1f(GLES20.glGetUniformLocation(prog, "uIntensity"), item.intensity.coerceIn(0f, 1f))
                            GLES20.glUniform2f(GLES20.glGetUniformLocation(prog, "uRes"), imgW.toFloat(), imgH.toFloat())
                        }
                        drawQuad(prog)
                        val err = GLES20.glGetError()
                        if (err != GLES20.GL_NO_ERROR) throw IllegalStateException("GL error 0x${err.toString(16)}")
                        input = fboTex[target]; cur = target       // hanya maju jika pass sukses
                    } catch (e: Throwable) {
                        failItem(item, e.message ?: e.javaClass.simpleName)
                        GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, 0)
                        break
                    }
                }
            }
        }
        animatedNow = anim

        // present ke layar, aspect-fit
        GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, 0)
        val s = min(viewW.toFloat() / imgW, viewH.toFloat() / imgH)
        val vw = max((imgW * s).toInt(), 1); val vh = max((imgH * s).toInt(), 1)
        GLES20.glViewport((viewW - vw) / 2, (viewH - vh) / 2, vw, vh)
        GLES20.glUseProgram(passthrough)
        bindInput(passthrough, input)
        drawQuad(passthrough)
    }

    // ------------------------------------------------------------ item gagal
    private fun isFaulty(uid: Long) = synchronized(faultyLock) { uid in faulty }
    private fun failItem(item: StackItem, msg: String) {
        val first = synchronized(faultyLock) { faulty.add(item.uid) }
        if (first) main.post { onItemFailed(item.uid, item.name, msg) }
    }

    private fun isAnimated(item: StackItem): Boolean = when (item.kind) {
        StackItem.Kind.EFFECT -> item.refId in animatedEffectIds
        StackItem.Kind.PRESET -> presets[item.refId]?.layers?.any { l ->
            when (l.family) {
                "glitch" -> l.a[3] > 0f || l.a[1] > 0f || l.b[1] > 0f
                "distort" -> l.mode == 0f || l.mode == 6f
                "grade" -> l.b[3] > 0f
                else -> false
            }
        } ?: false
        else -> false
    }

    /** Satu render pass: shader + (opsional) layer preset + (opsional) tekstur tambahan di unit 1. */
    private class Pass(val path: String, val layer: FxLayer?, val aux: String? = null)

    private fun layersOf(item: StackItem): List<Pass> = when (item.kind) {
        StackItem.Kind.EFFECT -> listOf(Pass("shaders/effects/fx_${item.refId}.frag", null))
        StackItem.Kind.PRESET -> presets[item.refId]?.layers
            ?.map { Pass("shaders/family/fx_${it.family}.frag", it) } ?: emptyList()
        StackItem.Kind.LUT -> listOf(Pass("shaders/lut.frag", null, "lut_${item.refId}"))
        StackItem.Kind.OVERLAY -> listOf(Pass("shaders/overlay.frag", null, "ov_${item.refId}"))
    }

    // ------------------------------------------------------------ GL helper
    /** Compile + link dengan cache. Melempar exception (ditangkap per pass) dan mengingat kegagalan. */
    private fun program(path: String): Int {
        programs[path]?.let { return it }
        failedPrograms[path]?.let { throw IllegalStateException(it) }
        return try {
            GlUtil.link(vertexSrc, readAsset(path)).also { programs[path] = it }
        } catch (e: Throwable) {
            val m = "Shader gagal ($path): ${e.message}"
            failedPrograms[path] = m
            throw IllegalStateException(m)
        }
    }

    /** Muat drawable (strip LUT / overlay) sebagai tekstur, di-cache. Tanpa scaling density. */
    private fun auxTexture(name: String): Int {
        auxTex[name]?.let { return it }
        auxFailed[name]?.let { throw IllegalStateException(it) }
        try {
            val resId = context.resources.getIdentifier(name, "drawable", context.packageName)
            if (resId == 0) throw IllegalStateException("Aset tidak ditemukan: $name")
            val opts = BitmapFactory.Options().apply { inScaled = false; inPreferredConfig = Bitmap.Config.ARGB_8888 }
            val bmp = BitmapFactory.decodeResource(context.resources, resId, opts)
                ?: throw IllegalStateException("Gagal decode aset: $name")
            val t = IntArray(1)
            GLES20.glGenTextures(1, t, 0)
            GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, t[0])
            texParams()
            GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, bmp, 0)
            bmp.recycle()
            auxTex[name] = t[0]
            return t[0]
        } catch (e: Throwable) {
            val m = e.message ?: e.javaClass.simpleName
            auxFailed[name] = m
            throw IllegalStateException(m)
        }
    }

    private fun bindInput(prog: Int, tex: Int) {
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, tex)
        GLES20.glUniform1i(GLES20.glGetUniformLocation(prog, "uTex"), 0)
    }

    private fun bindAux(prog: Int, tex: Int) {
        GLES20.glActiveTexture(GLES20.GL_TEXTURE1)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, tex)
        GLES20.glUniform1i(GLES20.glGetUniformLocation(prog, "uAux"), 1)
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
    }

    private fun drawQuad(prog: Int) {
        val aPos = GLES20.glGetAttribLocation(prog, "aPos")
        val aUv = GLES20.glGetAttribLocation(prog, "aUv")
        if (aPos < 0 || aUv < 0) throw IllegalStateException("Atribut aPos/aUv tidak ditemukan di program")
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

    private fun upload(src: Bitmap) {
        var b = src
        val longest = max(b.width, b.height)
        if (longest > maxTex) {                       // GPU tidak sanggup tekstur sebesar ini
            val k = maxTex.toFloat() / longest
            b = Bitmap.createScaledBitmap(b, max((b.width * k).toInt(), 1), max((b.height * k).toInt(), 1), true)
        }
        if (srcTex == 0) { val t = IntArray(1); GLES20.glGenTextures(1, t, 0); srcTex = t[0] }
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, srcTex)
        texParams()
        GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, b, 0)
        imgW = b.width; imgH = b.height
        if (b !== src) b.recycle()
    }

    private fun ensureTargets(w: Int, h: Int) {
        if (w == fboW && h == fboH && fbo[0] != 0) return
        if (fbo[0] != 0) { GLES20.glDeleteFramebuffers(2, fbo, 0); GLES20.glDeleteTextures(2, fboTex, 0) }
        GLES20.glGenTextures(2, fboTex, 0); GLES20.glGenFramebuffers(2, fbo, 0)
        for (i in 0..1) {
            GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, fboTex[i]); texParams()
            GLES20.glTexImage2D(GLES20.GL_TEXTURE_2D, 0, GLES20.GL_RGBA, w, h, 0, GLES20.GL_RGBA, GLES20.GL_UNSIGNED_BYTE, null)
            GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, fbo[i])
            GLES20.glFramebufferTexture2D(GLES20.GL_FRAMEBUFFER, GLES20.GL_COLOR_ATTACHMENT0, GLES20.GL_TEXTURE_2D, fboTex[i], 0)
            val st = GLES20.glCheckFramebufferStatus(GLES20.GL_FRAMEBUFFER)
            if (st != GLES20.GL_FRAMEBUFFER_COMPLETE) {
                GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, 0)
                fboW = 0; fboH = 0
                throw IllegalStateException("Framebuffer tidak lengkap (status=0x${st.toString(16)}); gambar terlalu besar untuk GPU ini?")
            }
        }
        GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, 0)
        fboW = w; fboH = h
    }

    private fun readAsset(path: String): String =
        context.assets.open(path).bufferedReader().use { it.readText() }

    private fun report(msg: String) { main.post { onError(msg) } }
}
