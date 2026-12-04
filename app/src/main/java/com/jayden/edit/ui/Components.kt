package com.jayden.edit.ui

import androidx.compose.foundation.*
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
        Slider(value.coerceIn(range.start, range.endInclusive), onChange, valueRange = range, modifier = Modifier.weight(1f).height(28.dp))
        Text(fmt(value), color = JColors.Text, fontSize = 12.sp, modifier = Modifier.width(48.dp))
    }
}

@Composable
fun SmallBtn(icon: ImageVector, label: String, onClick: () -> Unit, enabled: Boolean = true) {
    Column(
        Modifier.clip(RoundedCornerShape(12.dp)).clickable(enabled = enabled, onClick = onClick).padding(horizontal = 10.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(icon, null, tint = if (enabled) JColors.Cyan else Color.Gray, modifier = Modifier.size(22.dp))
        Text(label, fontSize = 10.sp, color = if (enabled) JColors.Text else Color.Gray, maxLines = 1)
    }
}

@Composable
fun Dot(color: Color, size: Int = 8) = Box(Modifier.size(size.dp).clip(CircleShape).background(color))
