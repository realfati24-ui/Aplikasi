package com.jayden.edit.ui

import androidx.compose.foundation.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jayden.edit.data.Prefs

object JColors {
    val Navy = Color(0xFF050A1A)
    val Navy2 = Color(0xFF0B1630)
    val Panel = Color(0xFF0E1B3D)
    val Blue = Color(0xFF2D7BFF)
    val Electric = Color(0xFF3B82F6)
    val Cyan = Color(0xFF22D3EE)
    val Gold = Color(0xFFFBBF24)
    val Text = Color(0xFFE6F0FF)
    val Muted = Color(0xFF8CA3CC)
    val bg get() = if (Prefs.amoled) Color.Black else Navy
}

@Composable
fun JaydenTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = JColors.Blue, secondary = JColors.Cyan, background = JColors.bg, surface = JColors.Navy2,
            onPrimary = Color.White, onBackground = JColors.Text, onSurface = JColors.Text
        ), content = content
    )
}

/** Panel kaca (glassmorphism): gradien transparan + garis tepi neon. */
fun Modifier.glass(radius: Int = 18) = this
    .clip(RoundedCornerShape(radius.dp))
    .background(Brush.verticalGradient(listOf(Color(0xCC12244F), Color(0xCC0A1531))))
    .border(1.dp, Brush.linearGradient(listOf(JColors.Blue.copy(alpha = .8f), JColors.Cyan.copy(alpha = .25f))), RoundedCornerShape(radius.dp))

fun Modifier.screenBg() = this.fillMaxSize().background(Brush.verticalGradient(listOf(JColors.bg, Color(0xFF071230), JColors.bg)))

/** Ikon bergaya 3D: bola gradien radial + highlight glossy. */
@Composable
fun GlowIcon(icon: ImageVector, label: String, onClick: () -> Unit, modifier: Modifier = Modifier, size: Int = 46) {
    Column(modifier.clickable(onClick = onClick).padding(4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier.size(size.dp).clip(RoundedCornerShape(14.dp))
                .background(Brush.radialGradient(listOf(Color(0xFF5AA0FF), JColors.Blue, Color(0xFF0B2A78))))
                .border(1.dp, Color.White.copy(alpha = .35f), RoundedCornerShape(14.dp)),
            contentAlignment = Alignment.Center
        ) {
            Box(Modifier.align(Alignment.TopCenter).padding(top = 3.dp).fillMaxWidth(.7f).height((size / 4).dp)
                .clip(RoundedCornerShape(50)).background(Color.White.copy(alpha = .22f)))
            Icon(icon, null, tint = Color.White, modifier = Modifier.size((size * .5f).dp))
        }
        Spacer(Modifier.height(4.dp))
        Text(label, color = JColors.Text, fontSize = 11.sp, maxLines = 1)
    }
}

@Composable
fun GradientButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    Box(
        modifier.clip(RoundedCornerShape(26.dp))
            .background(Brush.horizontalGradient(if (enabled) listOf(JColors.Blue, JColors.Cyan) else listOf(Color.Gray, Color.DarkGray)))
            .clickable(enabled = enabled, onClick = onClick).padding(horizontal = 24.dp, vertical = 14.dp),
        contentAlignment = Alignment.Center
    ) { Text(text, color = Color.White, fontWeight = FontWeight.Bold) }
}

@Composable
fun JChip(text: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        Modifier.padding(end = 6.dp).clip(RoundedCornerShape(50))
            .background(if (selected) JColors.Blue else Color(0x3322D3EE))
            .clickable(onClick = onClick).padding(horizontal = 14.dp, vertical = 7.dp)
    ) { Text(text, color = Color.White, fontSize = 12.sp) }
}

@Composable
fun LabeledSlider(label: String, value: Float, range: ClosedFloatingPointRange<Float>, onChange: (Float) -> Unit, fmt: (Float) -> String = { "%.2f".format(it) }) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = JColors.Muted, fontSize = 12.sp, modifier = Modifier.width(78.dp))
        Slider((if (value.isNaN()) range.start else value).coerceIn(range.start, range.endInclusive), onChange, valueRange = range, modifier = Modifier.weight(1f).height(28.dp))
        Text(fmt(value), color = JColors.Text, fontSize = 12.sp, modifier = Modifier.width(48.dp))
    }
}

@Composable
fun SmallBtn(icon: ImageVector, label: String, onClick: () -> Unit, enabled: Boolean = true) {
    Column(
        Modifier.clip(RoundedCornerShape(12.dp)).clickable(enabled = enabled, onClick = onClick).padding(horizontal = 7.dp, vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            Modifier.size(38.dp).clip(RoundedCornerShape(12.dp))
                .background(if (enabled) Brush.linearGradient(listOf(Color(0xFF16336E), Color(0xFF0E2352))) else Brush.linearGradient(listOf(Color(0xFF2A2A2A), Color(0xFF1E1E1E))))
                .border(1.dp, if (enabled) JColors.Cyan.copy(alpha = .35f) else Color.Transparent, RoundedCornerShape(12.dp)),
            contentAlignment = Alignment.Center
        ) { Icon(icon, null, tint = if (enabled) JColors.Cyan else Color.Gray, modifier = Modifier.size(21.dp)) }
        Text(label, fontSize = 10.sp, color = if (enabled) JColors.Text else Color.Gray, maxLines = 1, modifier = Modifier.padding(top = 2.dp))
    }
}

/** Ikon kategori efek. */
fun catIcon(cat: String): ImageVector = when (cat) {
    "Semua" -> Icons.Filled.Apps; "★" -> Icons.Filled.Star; "Blur" -> Icons.Filled.BlurOn; "Cahaya" -> Icons.Filled.WbSunny
    "Glitch" -> Icons.Filled.Bolt; "Distorsi" -> Icons.Filled.Waves; "Warna" -> Icons.Filled.Palette
    "Stilisasi" -> Icons.Filled.Brush; "Retro" -> Icons.Filled.Tv; else -> Icons.Filled.AutoAwesome
}

/** Chip dengan ikon (kategori). */
@Composable
fun IconChip(icon: ImageVector, label: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        Modifier.padding(end = 6.dp).clip(RoundedCornerShape(50))
            .background(if (selected) Brush.horizontalGradient(listOf(JColors.Blue, JColors.Cyan)) else Brush.horizontalGradient(listOf(Color(0x3322D3EE), Color(0x3322D3EE))))
            .clickable(onClick = onClick).padding(horizontal = 11.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, null, tint = Color.White, modifier = Modifier.size(15.dp))
        Spacer(Modifier.width(5.dp))
        Text(label, color = Color.White, fontSize = 12.sp, maxLines = 1)
    }
}

/** Gambar pratinjau efek (fx_*) / transisi (tr_*) dari res/drawable-nodpi. */
@Composable
fun FxThumb(prefix: String, type: String, modifier: Modifier = Modifier) {
    val ctx = LocalContext.current
    val id = remember(prefix, type) { ctx.resources.getIdentifier(prefix + "_" + type, "drawable", ctx.packageName) }
    if (id != 0) Image(painterResource(id), null, modifier, contentScale = ContentScale.Crop)
    else Box(modifier.background(JColors.Panel), contentAlignment = Alignment.Center) { Icon(Icons.Filled.AutoAwesome, null, tint = JColors.Cyan) }
}

/** Kartu efek/transisi bergambar. [onFav] != null -> tampil bintang favorit. */
@Composable
fun FxCard(prefix: String, type: String, label: String, selected: Boolean, fav: Boolean = false, onFav: (() -> Unit)? = null, size: Int = 74, onClick: () -> Unit) {
    Column(Modifier.padding(end = 8.dp).width(size.dp).clickable(onClick = onClick), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(size.dp).clip(RoundedCornerShape(14.dp)).border(if (selected) 2.dp else 1.dp, if (selected) JColors.Cyan else Color.White.copy(alpha = .18f), RoundedCornerShape(14.dp))) {
            FxThumb(prefix, type, Modifier.fillMaxSize())
            Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(22.dp).background(Brush.verticalGradient(listOf(Color.Transparent, Color(0xCC000000)))))
            if (onFav != null) Icon(
                if (fav) Icons.Filled.Star else Icons.Filled.StarBorder, null, tint = if (fav) JColors.Gold else Color.White,
                modifier = Modifier.align(Alignment.TopEnd).padding(3.dp).size(20.dp).clip(CircleShape).background(Color(0x66000000)).clickable { onFav() }.padding(2.dp)
            )
        }
        Text(label, color = if (selected) JColors.Cyan else JColors.Text, fontSize = 10.sp, maxLines = 1, textAlign = androidx.compose.ui.text.style.TextAlign.Center, modifier = Modifier.padding(top = 3.dp))
    }
}

/** Warna khas tiap tool di toolbar editor. */
fun toolColor(index: Int): Color = listOf(
    Color(0xFF22D3EE), Color(0xFF34D399), Color(0xFF60A5FA), Color(0xFFFBBF24), Color(0xFFA78BFA),
    Color(0xFFF472B6), Color(0xFFFB923C), Color(0xFF2DD4BF), Color(0xFF38BDF8)
)[index % 9]

@Composable
fun Dot(color: Color, size: Int = 8) = Box(Modifier.size(size.dp).clip(CircleShape).background(color))
