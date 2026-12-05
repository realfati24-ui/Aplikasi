package com.jayden.edit.data

import android.content.Context
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.flow.MutableSharedFlow
import java.io.File
import java.util.Date

/**
 * Pengaman crash:
 *  - exception fatal ditulis ke crash.txt lalu ditampilkan (bisa disalin) saat aplikasi dibuka lagi;
 *  - exception non-fatal di coroutine/efek ditangkap, dicatat ke errors.txt, dan hanya memunculkan toast (app tetap jalan).
 */
object CrashLog {
    private var dir: File? = null
    val events = MutableSharedFlow<String>(extraBufferCapacity = 8)

    fun install(ctx: Context) {
        dir = ctx.filesDir
        val prev = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { t, e ->
            runCatching { File(dir, "crash.txt").writeText("FATAL ${Date()} thread=${t.name}\n" + e.stackTraceToString().take(9000)) }
            prev?.uncaughtException(t, e)
        }
    }

    fun record(e: Throwable) {
        runCatching {
            val f = File(dir, "errors.txt")
            if (f.exists() && f.length() > 20_000) f.delete()
            f.appendText("NON-FATAL ${Date()}\n" + e.stackTraceToString().take(4000) + "\n\n")
        }
        events.tryEmit((e.message ?: e.javaClass.simpleName).take(120))
    }

    /** Isi laporan bila aplikasi sebelumnya berhenti tiba-tiba. */
    fun readFatal(): String? {
        val crash = File(dir, "crash.txt").takeIf { it.exists() && it.length() > 0 }?.readText() ?: return null
        val errs = File(dir, "errors.txt").takeIf { it.exists() }?.readText()?.takeLast(3000) ?: ""
        return crash + (if (errs.isNotEmpty()) "\n--- errors terakhir ---\n$errs" else "")
    }

    fun clear() { runCatching { File(dir, "crash.txt").delete(); File(dir, "errors.txt").delete() } }
}

/** Handler untuk viewModelScope / rememberCoroutineScope agar exception tidak mematikan aplikasi. */
val SafeHandler = CoroutineExceptionHandler { _, e -> CrashLog.record(e) }

/** Jalankan blok suspend dengan aman (cancellation tetap diteruskan). */
suspend fun safely(block: suspend () -> Unit) {
    try { block() } catch (e: CancellationException) { throw e } catch (e: Throwable) { CrashLog.record(e) }
}
