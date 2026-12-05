package com.jayden.edit.data

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.room.*
import com.jayden.edit.engine.TimelineOps
import com.jayden.edit.model.*
import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File

@Entity(tableName = "projects")
data class ProjectEntity(
    @PrimaryKey val id: String,
    val name: String,
    val json: String,
    val updatedAt: Long,
    val isDraft: Boolean,
    val thumbUri: String?,
    val thumbIsImage: Boolean,
    val durationMs: Long
)

@Dao
interface ProjectDao {
    @Query("SELECT * FROM projects ORDER BY updatedAt DESC") fun all(): Flow<List<ProjectEntity>>
    @Query("SELECT * FROM projects WHERE id = :id") suspend fun get(id: String): ProjectEntity?
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun upsert(p: ProjectEntity)
    @Query("DELETE FROM projects WHERE id = :id") suspend fun delete(id: String)
}

@Database(entities = [ProjectEntity::class], version = 1, exportSchema = false)
abstract class AppDb : RoomDatabase() {
    abstract fun dao(): ProjectDao
    companion object {
        @Volatile private var inst: AppDb? = null
        fun get(ctx: Context): AppDb = inst ?: synchronized(this) {
            inst ?: Room.databaseBuilder(ctx.applicationContext, AppDb::class.java, "jayden.db").build().also { inst = it }
        }
    }
}

val AppJson = Json { ignoreUnknownKeys = true; encodeDefaults = true }

class ProjectRepository(private val ctx: Context) {
    private val dao = AppDb.get(ctx).dao()
    fun all() = dao.all()

    suspend fun save(p: Project, draft: Boolean = false) {
        val np = p.copy(updatedAt = System.currentTimeMillis())
        val first = TimelineOps.main(np).firstOrNull()
        dao.upsert(ProjectEntity(np.id, np.name, AppJson.encodeToString(np), np.updatedAt, draft,
            first?.uri, first?.isImage ?: false, TimelineOps.totalMs(np)))
    }

    suspend fun load(id: String): Project? = dao.get(id)?.let { e -> runCatching { TimelineOps.normalize(AppJson.decodeFromString<Project>(e.json)) }.getOrNull() }

    suspend fun duplicate(id: String) {
        val p = load(id) ?: return
        save(p.copy(id = uid(), name = p.name + " (copy)"))
    }

    suspend fun rename(id: String, name: String) { load(id)?.let { save(it.copy(name = name)) } }
    suspend fun delete(id: String) = dao.delete(id)

    /** Ekspor file .jedit (JSON) sebagai backup / pindah perangkat. */
    suspend fun exportFile(id: String): File? {
        val e = dao.get(id) ?: return null
        val dir = File(ctx.getExternalFilesDir(null), "backup").apply { mkdirs() }
        return File(dir, "${e.name.replace(Regex("[^A-Za-z0-9_-]"), "_")}.jedit").also { it.writeText(e.json) }
    }

    suspend fun importJson(json: String): Boolean = try {
        val p = AppJson.decodeFromString<Project>(json); save(p.copy(id = uid(), name = p.name + " (import)")); true
    } catch (e: Exception) { false }

    /** Relink media: ganti URI lama dengan URI baru di seluruh klip. */
    suspend fun relink(id: String, oldUri: String, newUri: String) {
        val p = load(id) ?: return
        save(p.copy(tracks = p.tracks.map { t -> t.copy(clips = t.clips.map { if (it.uri == oldUri) it.copy(uri = newUri) else it }) }))
    }
}

/** Pengaturan aplikasi (SharedPreferences) yang observable oleh Compose. */
object Prefs {
    private lateinit var sp: SharedPreferences
    var lang by mutableStateOf("id")
    var amoled by mutableStateOf(false)
    var previewQuality by mutableStateOf(720)
    var exportHeight by mutableStateOf(1080)
    var exportFps by mutableStateOf(30)
    var autosaveSec by mutableStateOf(30)
    var notifications by mutableStateOf(true)
    var premium by mutableStateOf(false)
    var onboarded by mutableStateOf(false)
    var favFx by mutableStateOf(setOf<String>())
    var favAssets by mutableStateOf(setOf<String>())
    var assets by mutableStateOf(listOf<String>()) // "type|uri|name"
    var accProvider by mutableStateOf("")   // "", "google", "tiktok"
    var accName by mutableStateOf("")
    var accEmail by mutableStateOf("")
    var accAvatar by mutableStateOf("")
    var loginSkipped by mutableStateOf(false)
    var inbox by mutableStateOf(listOf<String>())   // pesan terbaru di depan

    fun init(ctx: Context) {
        sp = ctx.getSharedPreferences("jayden", Context.MODE_PRIVATE)
        lang = sp.getString("lang", "id")!!; amoled = sp.getBoolean("amoled", false)
        previewQuality = sp.getInt("pq", 720); exportHeight = sp.getInt("eh", 1080); exportFps = sp.getInt("ef", 30)
        autosaveSec = sp.getInt("as", 30); notifications = sp.getBoolean("nt", true); premium = sp.getBoolean("pr", false)
        onboarded = sp.getBoolean("ob", false)
        favFx = sp.getStringSet("favFx", emptySet())!!.toSet(); favAssets = sp.getStringSet("favAs", emptySet())!!.toSet()
        assets = sp.getStringSet("assets", emptySet())!!.toList()
        accProvider = sp.getString("accP", "")!!; accName = sp.getString("accN", "")!!
        accEmail = sp.getString("accE", "")!!; accAvatar = sp.getString("accA", "")!!; loginSkipped = sp.getBoolean("skipLogin", false)
        inbox = sp.getString("inbox", "")!!.split("\n").filter { it.isNotBlank() }
    }
    fun addInbox(msg: String) { inbox = (listOf(msg.replace("\n", " ")) + inbox).take(30); save() }
    fun save() = sp.edit().putString("lang", lang).putBoolean("amoled", amoled).putInt("pq", previewQuality)
        .putInt("eh", exportHeight).putInt("ef", exportFps).putInt("as", autosaveSec).putBoolean("nt", notifications)
        .putBoolean("pr", premium).putBoolean("ob", onboarded).putStringSet("favFx", favFx).putStringSet("favAs", favAssets)
        .putStringSet("assets", assets.toSet()).putString("inbox", inbox.joinToString("\n"))
        .putString("accP", accProvider).putString("accN", accName).putString("accE", accEmail).putString("accA", accAvatar).putBoolean("skipLogin", loginSkipped).apply()
}

fun tr(id: String, en: String) = if (Prefs.lang == "id") id else en
