package com.jayden.motionstudio.scene

import android.content.Context
import com.jayden.motionstudio.engine.StackItem
import java.io.File

/** Penyimpanan proyek di filesDir/projects/<nama>.json. Tulis lewat file sementara lalu rename, supaya tidak rusak jika app mati saat menyimpan. */
object ProjectStore {
    private fun dir(ctx: Context) = File(ctx.filesDir, "projects").apply { mkdirs() }
    private fun safe(name: String) = name.trim().ifEmpty { "Proyek" }.replace(Regex("[^A-Za-z0-9 _.-]"), "_").take(60)

    fun save(ctx: Context, p: Project): Boolean = runCatching {
        val f = File(dir(ctx), safe(p.name) + ".json"); val tmp = File(f.path + ".tmp")
        tmp.writeText(ProjectJson.encode(p)); if (f.exists()) f.delete(); tmp.renameTo(f)
    }.getOrDefault(false)

    fun list(ctx: Context): List<String> = dir(ctx).listFiles { f -> f.extension == "json" }?.sortedByDescending { it.lastModified() }?.map { it.nameWithoutExtension } ?: emptyList()

    fun load(ctx: Context, name: String, resolve: (StackItem.Kind, String) -> String?, uid: () -> Long): Project? = runCatching {
        ProjectJson.decode(File(dir(ctx), safe(name) + ".json").readText(), resolve, uid)
    }.getOrNull()

    fun delete(ctx: Context, name: String) = File(dir(ctx), safe(name) + ".json").delete()
}
