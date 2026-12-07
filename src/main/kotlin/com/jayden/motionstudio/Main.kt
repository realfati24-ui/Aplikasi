package com.jayden.motionstudio

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import androidx.compose.ui.window.*
import java.awt.FileDialog
import java.awt.Frame
import java.io.File

private val Bg = Color(0xFF080306)
private val Panel = Color(0xFF14090E)
private val Panel2 = Color(0xFF1D0D14)
private val Red = Color(0xFFD3163F)
private val TextMain = Color(0xFFFFF4F6)
private val Muted = Color(0xFFB99AA4)

fun main() = application {
    Window(
        onCloseRequest = ::exitApplication,
        title = "Jayden Motion Studio",
        state = rememberWindowState(width = 1440.dp, height = 900.dp),
        resizable = true
    ) {
        MaterialTheme(
            colorScheme = darkColorScheme(
                primary = Red, background = Bg, surface = Panel,
                onPrimary = TextMain, onBackground = TextMain, onSurface = TextMain
            )
        ) {
            DesktopApp()
        }
    }
}

@Composable
private fun DesktopApp() {
    var page by remember { mutableStateOf("Beranda") }
    var imported by remember { mutableStateOf<List<String>>(emptyList()) }
    var selected by remember { mutableStateOf("Edit") }
    var projectName by remember { mutableStateOf("Proyek Tanpa Judul") }
    var status by remember { mutableStateOf("Siap • Jayden Motion Studio Desktop v0.3") }
    var showNew by remember { mutableStateOf(false) }

    Row(Modifier.fillMaxSize().background(Bg)) {
        Column(
            Modifier.width(230.dp).fillMaxHeight().background(Panel).padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text("JAYDEN", color = Red, fontSize = 27.sp, fontWeight = FontWeight.Black)
            Text("MOTION STUDIO", color = TextMain, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(24.dp))
            listOf("Beranda", "Proyek", "Efek", "Pengaturan").forEach {
                NavItem(it, page == it) { page = it }
            }
            Spacer(Modifier.weight(1f))
            Text("DESKTOP v0.3.0", color = Muted, fontSize = 11.sp)
            Text("Windows 10 / 11", color = Muted, fontSize = 11.sp)
        }

        Column(Modifier.fillMaxSize().padding(22.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column {
                    Text(page.uppercase(), color = Muted, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    Text(if (page == "Editor") projectName else "Workspace kreatif", fontSize = 25.sp, fontWeight = FontWeight.Bold)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ActionButton("＋ Proyek Baru") { showNew = true }
                    ActionButton("＋ Import Media") {
                        val files = chooseFiles()
                        if (files.isNotEmpty()) {
                            imported = imported + files
                            status = "${files.size} file berhasil ditambahkan ke daftar media"
                        }
                    }
                }
            }
            Spacer(Modifier.height(20.dp))
            when (page) {
                "Editor" -> EditorWorkspace(projectName, imported, selected, { selected = it }, { 
                    val f = chooseFiles()
                    if (f.isNotEmpty()) { imported = imported + f; status = "Media ditambahkan" }
                })
                "Proyek" -> ProjectPage(projectName) { page = "Editor" }
                "Efek" -> EffectsPage()
                "Pengaturan" -> SettingsPage()
                else -> HomePage(
                    onNew = { showNew = true },
                    onOpen = { page = "Editor" },
                    importedCount = imported.size
                )
            }
            Spacer(Modifier.weight(1f))
            Text(status, color = Muted, fontSize = 11.sp)
        }
    }

    if (showNew) {
        var name by remember { mutableStateOf("Proyek Baru") }
        AlertDialog(
            onDismissRequest = { showNew = false },
            containerColor = Panel2,
            title = { Text("Buat Proyek", color = TextMain) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Nama proyek") })
                    Text("Workspace desktop 16:9 • 1920 × 1080 • 30 FPS", color = Muted, fontSize = 12.sp)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    projectName = name.ifBlank { "Proyek Baru" }
                    page = "Editor"
                    showNew = false
                }) { Text("Buat", color = Red) }
            },
            dismissButton = { TextButton(onClick = { showNew = false }) { Text("Batal", color = Muted) } }
        )
    }
}

@Composable
private fun NavItem(label: String, active: Boolean, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp))
            .background(if (active) Red.copy(alpha = .18f) else Color.Transparent)
            .clickable(onClick = onClick).padding(13.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(if (active) "◆" else "◇", color = if (active) Red else Muted)
        Spacer(Modifier.width(12.dp))
        Text(label, color = if (active) TextMain else Muted, fontWeight = if (active) FontWeight.Bold else FontWeight.Normal)
    }
}

@Composable
private fun ActionButton(label: String, onClick: () -> Unit) {
    Button(onClick = onClick, colors = ButtonDefaults.buttonColors(containerColor = Red), shape = RoundedCornerShape(9.dp)) {
        Text(label, color = TextMain)
    }
}

@Composable
private fun HomePage(onNew: () -> Unit, onOpen: () -> Unit, importedCount: Int) {
    Column(verticalArrangement = Arrangement.spacedBy(18.dp)) {
        Box(
            Modifier.fillMaxWidth().height(230.dp).clip(RoundedCornerShape(20.dp))
                .background(Brush.linearGradient(listOf(Color(0xFF4A071B), Color(0xFF17070E), Color(0xFF090407))))
                .padding(28.dp),
            contentAlignment = Alignment.CenterStart
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("CREATE WITHOUT LIMITS", color = Color(0xFFFF8AA5), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                Text("Jayden Motion Studio", fontSize = 34.sp, fontWeight = FontWeight.Black)
                Text("Desktop workspace • Merah Gelap", color = Muted)
                ActionButton("Mulai Mengedit") { onNew() }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            InfoCard("MEDIA", "$importedCount file", Modifier.weight(1f))
            InfoCard("WORKSPACE", "Windows Desktop", Modifier.weight(1f))
            InfoCard("VERSI", "0.3.0 Desktop", Modifier.weight(1f))
        }
        Text("Mulai Cepat", fontSize = 19.sp, fontWeight = FontWeight.Bold)
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            QuickCard("Proyek Baru", "Buat workspace editing baru", onNew, Modifier.weight(1f))
            QuickCard("Buka Editor", "Masuk ke ruang kerja editor", onOpen, Modifier.weight(1f))
        }
    }
}

@Composable
private fun InfoCard(title: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier.clip(RoundedCornerShape(13.dp)).background(Panel).padding(18.dp)) {
        Text(title, color = Muted, fontSize = 11.sp, fontWeight = FontWeight.Bold)
        Text(value, fontSize = 19.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun QuickCard(title: String, subtitle: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Column(modifier.clip(RoundedCornerShape(13.dp)).background(Panel).clickable(onClick = onClick).padding(20.dp)) {
        Text(title, color = TextMain, fontSize = 17.sp, fontWeight = FontWeight.Bold)
        Text(subtitle, color = Muted, fontSize = 12.sp)
    }
}

@Composable
private fun ProjectPage(projectName: String, open: () -> Unit) {
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Panel).padding(22.dp)) {
        Text("Proyek Terbaru", fontSize = 20.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(14.dp))
        QuickCard(projectName, "Workspace lokal • Desktop", open, Modifier.fillMaxWidth())
    }
}

@Composable
private fun EffectsPage() {
    val effects = listOf("Blur", "Glow", "Sharpen", "Chromatic Aberration", "Color Balance", "Vignette", "Noise", "RGB Split")
    Column(Modifier.fillMaxSize()) {
        Text("Library Efek", fontSize = 20.sp, fontWeight = FontWeight.Bold)
        Text("Katalog efek dari paket sumber disertakan. Integrasi renderer desktop masih dalam tahap porting.", color = Muted)
        Spacer(Modifier.height(14.dp))
        LazyVerticalGrid(columns = GridCells.Adaptive(170.dp), verticalArrangement = Arrangement.spacedBy(10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            items(effects) { InfoCard("EFFECT", it, Modifier.fillMaxWidth()) }
        }
    }
}

@Composable
private fun SettingsPage() {
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Panel).padding(22.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Pengaturan", fontSize = 20.sp, fontWeight = FontWeight.Bold)
        Text("Tema: Merah Gelap", color = Muted)
        Text("Platform: Windows 10 / 11 (64-bit)", color = Muted)
        Text("Penyimpanan: File lokal komputer", color = Muted)
        Text("Versi desktop ini adalah fondasi migrasi. Fitur rendering Android belum otomatis aktif di Windows.", color = Color(0xFFFFA6B8))
    }
}

@Composable
private fun EditorWorkspace(projectName: String, media: List<String>, selected: String, onSelect: (String) -> Unit, onImport: () -> Unit) {
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Column(Modifier.weight(1f).height(390.dp).clip(RoundedCornerShape(14.dp)).background(Panel).padding(14.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("PREVIEW", color = Muted, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    Text("1920 × 1080 • 30 FPS", color = Muted, fontSize = 11.sp)
                }
                Box(Modifier.fillMaxSize().padding(16.dp).clip(RoundedCornerShape(8.dp))
                    .background(Brush.linearGradient(listOf(Color(0xFF260A14), Color(0xFF090609)))),
                    contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("JAYDEN", color = Red, fontSize = 30.sp, fontWeight = FontWeight.Black)
                        Text("MOTION STUDIO", color = TextMain, fontSize = 12.sp)
                        Text("Preview canvas desktop", color = Muted, fontSize = 11.sp)
                    }
                }
            }
            Column(Modifier.width(250.dp).height(390.dp).clip(RoundedCornerShape(14.dp)).background(Panel).padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("TOOLS", color = Muted, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                listOf("Edit", "Keyframe", "Kurva", "Audio", "Teks", "Overlay", "Efek", "Preset").forEach {
                    NavItem(it, selected == it) { onSelect(it) }
                }
            }
        }
        Column(Modifier.fillMaxWidth().weight(1f).clip(RoundedCornerShape(14.dp)).background(Panel).padding(14.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("TIMELINE", color = Muted, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("${media.size} media", color = Muted, fontSize = 11.sp)
                    TextButton(onClick = onImport) { Text("＋ Import", color = Red) }
                }
            }
            Spacer(Modifier.height(8.dp))
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                media.forEachIndexed { i, path ->
                    Column(Modifier.width(190.dp).clip(RoundedCornerShape(8.dp)).background(Panel2).padding(10.dp)) {
                        Text("MEDIA ${i + 1}", color = Red, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        Text(File(path).name, color = TextMain, fontSize = 12.sp, maxLines = 1)
                    }
                }
            }
            Spacer(Modifier.height(14.dp))
            repeat(3) { index ->
                Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(listOf("Video", "Overlay", "Audio")[index], color = Muted, modifier = Modifier.width(80.dp), fontSize = 11.sp)
                    Box(Modifier.fillMaxWidth().height(28.dp).clip(RoundedCornerShape(5.dp))
                        .background(if (index == 0) Red.copy(alpha = .45f) else Panel2)) {
                        if (index == 0 && media.isNotEmpty()) Text(File(media.first()).name, color = TextMain, fontSize = 10.sp, modifier = Modifier.padding(7.dp))
                    }
                }
            }
        }
    }
}

private fun chooseFiles(): List<String> {
    val dialog = FileDialog(null as Frame?, "Pilih media untuk diimpor", FileDialog.LOAD)
    dialog.isMultipleMode = true
    dialog.isVisible = true
    return dialog.files?.map { it.absolutePath } ?: emptyList()
}
