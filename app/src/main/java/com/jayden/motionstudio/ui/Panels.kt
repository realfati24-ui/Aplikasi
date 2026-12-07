package com.jayden.motionstudio.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jayden.motionstudio.effects.EffectCatalog
import com.jayden.motionstudio.effects.FxPreset
import com.jayden.motionstudio.effects.MediaCatalog
import com.jayden.motionstudio.effects.MediaItem
import com.jayden.motionstudio.effects.PresetCatalog
import com.jayden.motionstudio.engine.StackItem
import com.jayden.motionstudio.scene.AnimatedFloat
import com.jayden.motionstudio.scene.BlendMode
import com.jayden.motionstudio.scene.LayerContent
import com.jayden.motionstudio.scene.LayerType
import com.jayden.motionstudio.scene.Project
import com.jayden.motionstudio.scene.ProjectStore
import com.jayden.motionstudio.scene.ShapeKind

@Composable
private fun Chip(text: String, on: Boolean = false, onClick: () -> Unit) {
    Text(text, color = JColors.White, fontSize = 12.sp, modifier = Modifier.clip(RoundedCornerShape(14.dp))
        .background(if (on) JColors.Blue else JColors.Card).clickable(onClick = onClick).padding(horizontal = 12.dp, vertical = 6.dp))
}

private val PALETTE = listOf(0xFFFFFFFF, 0xFF000000, 0xFF168CFF, 0xFF4DEBFF, 0xFFFF5470, 0xFFFFC857, 0xFF22C7A9, 0xFF7C5CFF, 0xFFFF8A3D).map { it.toInt() }

@Composable
private fun ColorRow(current: Int, onPick: (Int) -> Unit) {
    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(PALETTE) { c ->
            Box(Modifier.size(28.dp).clip(RoundedCornerShape(14.dp)).background(Color(c)).clickable { onPick(c) })
        }
    }
}

// =================================================================== LAYER
@Composable
fun LayerPanel(state: StudioState, onPickImage: () -> Unit, stickers: List<MediaItem>) {
    val v = state.version; val l = state.selected
    var showStickers by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            item { Chip("+ Gambar") { onPickImage() } }
            item { Chip("+ Teks") { state.addLayer("Teks", LayerType.TEXT, LayerContent(text = "Teks Baru")) } }
            item { Chip("+ Bentuk") { state.addLayer("Bentuk", LayerType.SHAPE, LayerContent(color = 0xFF168CFF.toInt(), shapeW = 500f, shapeH = 500f)) } }
            item { Chip("+ Stiker", showStickers) { showStickers = !showStickers } }
        }
        if (showStickers) {
            val ctx = LocalContext.current
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(stickers, key = { it.id }) { s ->
                    val res = MediaCatalog.stickerRes(ctx, s.id)
                    if (res != 0) Image(painterResource(res), s.name, Modifier.size(56.dp).clip(RoundedCornerShape(8.dp)).background(JColors.Card).clickable {
                        state.addLayer(s.name, LayerType.STICKER, LayerContent(stickerRes = "st_${s.id}")); showStickers = false
                    }.padding(4.dp))
                }
            }
        }
        if (l == null) { Text("Belum ada layer terpilih.", color = JColors.Silver, fontSize = 12.sp); return@Column }

        Text("Layer: ${l.name}  (${fmt(l.startMs)} - ${fmt(l.endMs)})", color = JColors.Cyan, fontSize = 12.sp)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            item { Chip("Potong di playhead") { state.splitSelected() } }
            item { Chip("Duplikat") { state.duplicateSelected() } }
            item { Chip("Naik") { state.moveSelected(+1) } }
            item { Chip("Turun") { state.moveSelected(-1) } }
            item { Chip(if (l.locked) "Buka kunci" else "Kunci", l.locked) { state.checkpoint(); l.locked = !l.locked; state.touch() } }
            item { Chip(if (l.visible) "Sembunyikan" else "Tampilkan", !l.visible) { state.checkpoint(); l.visible = !l.visible; state.touch() } }
            item { Chip("Hapus") { state.deleteSelected() } }
        }
        Text("Blend mode", color = JColors.Silver, fontSize = 11.sp)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(BlendMode.values().toList()) { b -> Chip(b.name, l.blend == b) { state.checkpoint(); l.blend = b; state.touch() } }
        }
        if (l.type == LayerType.TEXT) {
            OutlinedTextField(l.content.text, { t -> l.content = l.content.copy(text = t); state.touch() }, label = { Text("Isi teks") }, modifier = Modifier.fillMaxWidth())
            Text("Ukuran huruf ${l.content.fontSizePx.toInt()}", color = JColors.Silver, fontSize = 11.sp)
            Slider(l.content.fontSizePx, { s -> l.content = l.content.copy(fontSizePx = s); state.touch() }, valueRange = 20f..400f)
            Row { Chip("Tebal", l.content.fontBold) { l.content = l.content.copy(fontBold = !l.content.fontBold); state.touch() } }
            Text("Warna teks", color = JColors.Silver, fontSize = 11.sp); ColorRow(l.content.color) { c -> l.content = l.content.copy(color = c); state.touch() }
            Text("Outline", color = JColors.Silver, fontSize = 11.sp)
            ColorRow(l.content.strokeColor) { c -> l.content = l.content.copy(strokeColor = c, strokeWidthPx = if (l.content.strokeWidthPx == 0f) 6f else l.content.strokeWidthPx); state.touch() }
            Slider(l.content.strokeWidthPx, { s -> l.content = l.content.copy(strokeWidthPx = s); state.touch() }, valueRange = 0f..30f)
        }
        if (l.type == LayerType.SHAPE) {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(ShapeKind.values().toList()) { s -> Chip(s.name, l.content.shape == s) { l.content = l.content.copy(shape = s); state.touch() } }
            }
            Text("Warna", color = JColors.Silver, fontSize = 11.sp); ColorRow(l.content.color) { c -> l.content = l.content.copy(color = c); state.touch() }
            Text("Lebar ${l.content.shapeW.toInt()}", color = JColors.Silver, fontSize = 11.sp)
            Slider(l.content.shapeW, { s -> l.content = l.content.copy(shapeW = s); state.touch() }, valueRange = 40f..1500f)
            Text("Tinggi ${l.content.shapeH.toInt()}", color = JColors.Silver, fontSize = 11.sp)
            Slider(l.content.shapeH, { s -> l.content = l.content.copy(shapeH = s); state.touch() }, valueRange = 40f..1500f)
        }
        if (v < 0) Text("")
    }
}

// =================================================================== PROPERTI
@Composable
fun PropertyPanel(state: StudioState) {
    val v = state.version; val l = state.selected
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(8.dp)) {
        if (l == null) { Text("Pilih layer dulu.", color = JColors.Silver, fontSize = 12.sp); return@Column }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Auto-key (ubah nilai = buat keyframe)", color = JColors.Silver, fontSize = 11.sp, modifier = Modifier.weight(1f))
            Switch(state.autoKey, { state.autoKey = it })
        }
        val cw = state.project.width.toFloat(); val ch = state.project.height.toFloat()
        val ranges = mapOf("Posisi X" to (-cw..cw), "Posisi Y" to (-ch..ch), "Skala X" to (-5f..5f), "Skala Y" to (-5f..5f), "Rotasi" to (-360f..360f), "Opasitas" to (0f..1f))
        l.properties().forEach { (name, prop) ->
            PropRow(state, name, prop, ranges[name] ?: (0f..1f))
        }
        if (v < 0) Text("")
    }
}

@Composable
fun PropRow(state: StudioState, name: String, prop: AnimatedFloat, range: ClosedFloatingPointRange<Float>) {
    val t = state.timeMs
    val value = prop.valueAt(t)
    val onKey = prop.keyIndexAt(t, state.project.frameMs()) >= 0
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text("$name  ${"%.2f".format(value)}", color = JColors.Silver, fontSize = 11.sp, modifier = Modifier.weight(0.9f))
        Slider(value.coerceIn(range.start, range.endInclusive), { x ->
            if (!sliding) { state.checkpoint(); sliding = true }
            state.setProp(prop, x)
        }, onValueChangeFinished = { sliding = false }, valueRange = range, modifier = Modifier.weight(1.6f))
        // tombol keyframe: berlian terisi = ada keyframe tepat di playhead
        Text(if (onKey) "◆" else if (prop.isAnimated) "◇" else "◇", color = if (onKey) JColors.Key else JColors.Silver, fontSize = 20.sp,
            modifier = Modifier.clickable { state.toggleKey(prop) }.padding(8.dp))
    }
}
private var sliding = false

// =================================================================== EFEK
private data class Pick(val key: String, val kind: StackItem.Kind, val id: String, val name: String, val thumb: Int)
private val FX_TABS = listOf("Efek Dasar" to null, "Warna" to "WARNA", "Glitch" to "GLITCH", "Distorsi" to "DISTORSI", "Cahaya" to "CAHAYA",
    "Stilisasi" to "STILISASI", "Blur" to "BLUR", "Kombo" to "KOMBO", "LUT" to "LUT", "Overlay" to "OVERLAY")

@Composable
fun EffectPanel(state: StudioState, presets: List<FxPreset>, luts: List<MediaItem>, overlays: List<MediaItem>, initialTab: Int = 0) {
    val ctx = LocalContext.current; val v = state.version; val l = state.selected
    var tab by remember(initialTab) { mutableIntStateOf(initialTab) }
    var query by remember { mutableStateOf("") }
    if (l == null) { Text("Pilih layer dulu.", color = JColors.Silver, fontSize = 12.sp, modifier = Modifier.padding(12.dp)); return }
    var selFx by remember(l.id) { mutableStateOf<Long?>(null) }
    val picks = remember(tab, query, presets, luts, overlays) {
        val q = query.trim()
        when (val cat = FX_TABS[tab].second) {
            null -> EffectCatalog.effects.filter { it.name.contains(q, true) }.map { Pick("e_${it.id}", StackItem.Kind.EFFECT, it.id, it.name, EffectCatalog.drawableRes(ctx, "fx", it.id)) }
            "LUT" -> luts.filter { it.name.contains(q, true) }.map { Pick("l_${it.id}", StackItem.Kind.LUT, it.id, it.name, EffectCatalog.drawableRes(ctx, "lutp", it.id)) }
            "OVERLAY" -> overlays.filter { it.name.contains(q, true) }.map { Pick("o_${it.id}", StackItem.Kind.OVERLAY, it.id, it.name, MediaCatalog.overlayRes(ctx, it.id)) }
            else -> presets.filter { it.category == cat && it.name.contains(q, true) }.map { Pick("p_${it.id}", StackItem.Kind.PRESET, it.id, it.name, PresetCatalog.thumbRes(ctx, it)) }
        }
    }
    Column(Modifier.fillMaxSize().padding(horizontal = 8.dp)) {
        Text("Efek pada \"${l.name}\" (${l.effects.size}), urutan = urutan render", color = JColors.Cyan, fontSize = 11.sp)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(l.effects, key = { it.uid }) { e -> Chip(e.name, e.uid == selFx) { selFx = e.uid } }
        }
        l.effects.firstOrNull { it.uid == selFx }?.let { e ->
            PropRow(state, "Intensitas", e.intensity, 0f..1f)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                item { Chip("Naik") { state.moveEffect(e.uid, -1) } }
                item { Chip("Turun") { state.moveEffect(e.uid, +1) } }
                item { Chip(if (e.enabled) "Matikan" else "Aktifkan", !e.enabled) { state.checkpoint(); e.enabled = !e.enabled; state.touch() } }
                item { Chip("Hapus") { state.removeEffect(e.uid); selFx = null } }
            }
        }
        OutlinedTextField(query, { query = it }, singleLine = true, label = { Text("Cari efek / preset") }, modifier = Modifier.fillMaxWidth())
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(FX_TABS.size) { i -> Chip(FX_TABS[i].first, tab == i) { tab = i } }
        }
        LazyVerticalGrid(GridCells.Adaptive(76.dp), contentPadding = PaddingValues(6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            items(picks, key = { it.key }) { p ->
                Column(Modifier.clip(RoundedCornerShape(8.dp)).background(JColors.Card).clickable { state.addEffect(p.kind, p.id, p.name) }.padding(3.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    if (p.thumb != 0) Image(painterResource(p.thumb), p.name, Modifier.size(68.dp).clip(RoundedCornerShape(6.dp))) else Box(Modifier.size(68.dp).background(JColors.Surface))
                    Text(p.name, color = JColors.White, fontSize = 9.sp, maxLines = 1)
                }
            }
        }
        if (v < 0) Text("")
    }
}

// =================================================================== KURVA
@Composable
fun CurvePanel(state: StudioState) {
    val v = state.version; val l = state.selected
    var which by remember { mutableIntStateOf(0) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        if (l == null) { Text("Pilih layer dulu.", color = JColors.Silver, fontSize = 12.sp, modifier = Modifier.padding(12.dp)); return@Column }
        val props = l.properties() + l.effects.map { "Intensitas: ${it.name}" to it.intensity }
        LazyRow(Modifier.padding(8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(props.size) { i -> Chip(props[i].first + if (props[i].second.keys.isNotEmpty()) " (${props[i].second.keys.size})" else "", which == i) { which = i } }
        }
        val (n, p) = props[which.coerceIn(0, props.size - 1)]
        GraphEditor(state, p, n)
        if (v < 0) Text("")
    }
}

// =================================================================== PROYEK
@Composable
fun ProjectPanel(state: StudioState, resolve: (StackItem.Kind, String) -> String?) {
    val ctx = LocalContext.current; val v = state.version; val p = state.project
    var saved by remember { mutableStateOf(ProjectStore.list(ctx)) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(p.name, { p.name = it; state.touch() }, singleLine = true, label = { Text("Nama proyek") }, modifier = Modifier.fillMaxWidth())
        Text("Kanvas ${p.width} x ${p.height}", color = JColors.Silver, fontSize = 11.sp)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("9:16" to (1080 to 1920), "16:9" to (1920 to 1080), "1:1" to (1080 to 1080), "4:5" to (1080 to 1350), "3:4" to (1080 to 1440)).forEach { (n, wh) ->
                item { Chip(n, p.width == wh.first && p.height == wh.second) { state.checkpoint(); p.width = wh.first; p.height = wh.second; state.touch() } }
            }
        }
        Text("Frame rate", color = JColors.Silver, fontSize = 11.sp)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) { listOf(24, 25, 30, 50, 60).forEach { f -> item { Chip("$f fps", p.fps == f) { state.checkpoint(); p.fps = f; state.touch() } } } }
        Text("Durasi ${fmt(p.durationMs)} detik", color = JColors.Silver, fontSize = 11.sp)
        Slider(p.durationMs / 1000f, { p.durationMs = (it * 1000).toLong().coerceAtLeast(1000); state.touch() }, valueRange = 1f..120f)
        Text("Warna latar", color = JColors.Silver, fontSize = 11.sp); ColorRow(p.bgColor) { c -> state.checkpoint(); p.bgColor = c; state.touch() }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Chip("Simpan") { android.widget.Toast.makeText(ctx, if (ProjectStore.save(ctx, p)) "Proyek disimpan" else "Gagal menyimpan", android.widget.Toast.LENGTH_SHORT).show(); saved = ProjectStore.list(ctx) }
            Chip("Proyek baru") { state.replaceProject(Project()) }
        }
        Text("Proyek tersimpan", color = JColors.Cyan, fontSize = 11.sp)
        saved.forEach { name ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(name, color = JColors.White, fontSize = 12.sp, modifier = Modifier.weight(1f))
                TextButton(onClick = {
                    val loaded = ProjectStore.load(ctx, name, resolve, state::nextUid)
                    if (loaded != null) state.replaceProject(loaded) else android.widget.Toast.makeText(ctx, "Gagal memuat $name", android.widget.Toast.LENGTH_SHORT).show()
                }) { Text("Buka", fontSize = 12.sp) }
                TextButton(onClick = { ProjectStore.delete(ctx, name); saved = ProjectStore.list(ctx) }) { Text("Hapus", fontSize = 12.sp) }
            }
        }
        Text("Ekspor video (MP4): belum ada. Saat ini tersedia Ekspor Frame (PNG) di bar atas.", color = JColors.Silver, fontSize = 11.sp)
        if (v < 0) Text("")
    }
}
