package com.jayden.motionstudio.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** Ikon vektor gambar sendiri (tanpa dependensi ikon, tanpa emoji). */
enum class JIcon { HOME, FOLDER, SPARKLE, GEAR, PLUS, BACK, PLAY, PAUSE, UNDO, REDO, SKIP_PREV, SKIP_NEXT, EYE, EYE_OFF, CROWN, EDIT, AUDIO, TEXT, OVERLAY, PRESET, DIAMOND, CURVE, SEARCH, CHECK, CLOSE, CHEVRON, EXPORT, TEMPLATE, TUTORIAL, TRASH, FULLSCREEN, LOOP }

@Composable
fun JIconView(icon: JIcon, size: Dp = 24.dp, tint: Color = JColors.White) {
    Canvas(Modifier.size(size)) { drawJIcon(icon, tint) }
}

private fun DrawScope.drawJIcon(icon: JIcon, c: Color) {
    val w = size.width; val h = size.height; val sw = w * 0.085f
    val st = Stroke(sw, cap = StrokeCap.Round, join = androidx.compose.ui.graphics.StrokeJoin.Round)
    fun P(x: Float, y: Float) = Offset(x * w, y * h)
    fun line(a: Offset, b: Offset) = drawLine(c, a, b, sw, StrokeCap.Round)
    when (icon) {
        JIcon.HOME -> drawPath(Path().apply { moveTo(.12f * w, .48f * h); lineTo(.5f * w, .14f * h); lineTo(.88f * w, .48f * h); moveTo(.22f * w, .42f * h); lineTo(.22f * w, .86f * h); lineTo(.78f * w, .86f * h); lineTo(.78f * w, .42f * h) }, c, style = st)
        JIcon.FOLDER -> drawPath(Path().apply { moveTo(.1f * w, .26f * h); lineTo(.4f * w, .26f * h); lineTo(.5f * w, .38f * h); lineTo(.9f * w, .38f * h); lineTo(.9f * w, .8f * h); lineTo(.1f * w, .8f * h); close() }, c, style = st)
        JIcon.SPARKLE -> drawPath(Path().apply { moveTo(.5f * w, .1f * h); quadraticBezierTo(.55f * w, .45f * h, .9f * w, .5f * h); quadraticBezierTo(.55f * w, .55f * h, .5f * w, .9f * h); quadraticBezierTo(.45f * w, .55f * h, .1f * w, .5f * h); quadraticBezierTo(.45f * w, .45f * h, .5f * w, .1f * h) }, c, style = st)
        JIcon.GEAR -> { drawCircle(c, w * 0.15f, center, style = st); drawCircle(c, w * 0.32f, center, style = st)
            for (i in 0 until 8) { val a = i * PI / 4; line(Offset(center.x + (w * .32f * cos(a)).toFloat(), center.y + (h * .32f * sin(a)).toFloat()), Offset(center.x + (w * .42f * cos(a)).toFloat(), center.y + (h * .42f * sin(a)).toFloat())) } }
        JIcon.PLUS -> { line(P(.5f, .18f), P(.5f, .82f)); line(P(.18f, .5f), P(.82f, .5f)) }
        JIcon.BACK -> { line(P(.8f, .5f), P(.2f, .5f)); line(P(.2f, .5f), P(.45f, .25f)); line(P(.2f, .5f), P(.45f, .75f)) }
        JIcon.PLAY -> drawPath(Path().apply { moveTo(.3f * w, .18f * h); lineTo(.8f * w, .5f * h); lineTo(.3f * w, .82f * h); close() }, c)
        JIcon.PAUSE -> { drawRoundRect(c, P(.25f, .18f), Size(.18f * w, .64f * h), CornerRadius(w * .04f)); drawRoundRect(c, P(.57f, .18f), Size(.18f * w, .64f * h), CornerRadius(w * .04f)) }
        JIcon.UNDO, JIcon.REDO -> { val f = if (icon == JIcon.UNDO) 1f else -1f
            fun X(x: Float) = (if (f > 0) x else 1f - x) * w
            drawPath(Path().apply { moveTo(X(.3f), .3f * h); lineTo(X(.15f), .45f * h); lineTo(X(.3f), .6f * h); moveTo(X(.15f), .45f * h); lineTo(X(.6f), .45f * h); quadraticBezierTo(X(.88f), .45f * h, X(.88f), .68f * h); quadraticBezierTo(X(.88f), .82f * h, X(.7f), .82f * h) }, c, style = st) }
        JIcon.SKIP_PREV -> { line(P(.25f, .22f), P(.25f, .78f)); drawPath(Path().apply { moveTo(.78f * w, .22f * h); lineTo(.38f * w, .5f * h); lineTo(.78f * w, .78f * h); close() }, c) }
        JIcon.SKIP_NEXT -> { line(P(.75f, .22f), P(.75f, .78f)); drawPath(Path().apply { moveTo(.22f * w, .22f * h); lineTo(.62f * w, .5f * h); lineTo(.22f * w, .78f * h); close() }, c) }
        JIcon.EYE -> { drawPath(Path().apply { moveTo(.08f * w, .5f * h); quadraticBezierTo(.5f * w, .12f * h, .92f * w, .5f * h); quadraticBezierTo(.5f * w, .88f * h, .08f * w, .5f * h) }, c, style = st); drawCircle(c, w * .12f, center) }
        JIcon.EYE_OFF -> { drawPath(Path().apply { moveTo(.08f * w, .5f * h); quadraticBezierTo(.5f * w, .12f * h, .92f * w, .5f * h); quadraticBezierTo(.5f * w, .88f * h, .08f * w, .5f * h) }, c.copy(alpha = .4f), style = st); line(P(.15f, .85f), P(.85f, .15f)) }
        JIcon.CROWN -> drawPath(Path().apply { moveTo(.1f * w, .78f * h); lineTo(.14f * w, .3f * h); lineTo(.34f * w, .52f * h); lineTo(.5f * w, .2f * h); lineTo(.66f * w, .52f * h); lineTo(.86f * w, .3f * h); lineTo(.9f * w, .78f * h); close() }, c, style = st)
        JIcon.EDIT -> { line(P(.15f, .3f), P(.85f, .3f)); line(P(.15f, .5f), P(.85f, .5f)); line(P(.15f, .7f), P(.85f, .7f)); drawCircle(c, w * .08f, P(.35f, .3f)); drawCircle(c, w * .08f, P(.65f, .5f)); drawCircle(c, w * .08f, P(.45f, .7f)) }
        JIcon.AUDIO -> { drawCircle(c, w * .13f, P(.34f, .74f), style = st); line(P(.47f, .74f), P(.47f, .2f)); line(P(.47f, .2f), P(.78f, .3f)) }
        JIcon.TEXT -> { line(P(.2f, .25f), P(.8f, .25f)); line(P(.5f, .25f), P(.5f, .8f)) }
        JIcon.OVERLAY -> { drawRoundRect(c, P(.12f, .12f), Size(.5f * w, .5f * h), CornerRadius(w * .06f), style = st); drawRoundRect(c, P(.38f, .38f), Size(.5f * w, .5f * h), CornerRadius(w * .06f), style = st) }
        JIcon.PRESET -> { drawRoundRect(c, P(.14f, .14f), Size(.3f * w, .3f * h), CornerRadius(w * .05f), style = st); drawRoundRect(c, P(.56f, .14f), Size(.3f * w, .3f * h), CornerRadius(w * .05f), style = st); drawRoundRect(c, P(.14f, .56f), Size(.3f * w, .3f * h), CornerRadius(w * .05f), style = st); drawRoundRect(c, P(.56f, .56f), Size(.3f * w, .3f * h), CornerRadius(w * .05f), style = st) }
        JIcon.DIAMOND -> drawPath(Path().apply { moveTo(.5f * w, .12f * h); lineTo(.88f * w, .5f * h); lineTo(.5f * w, .88f * h); lineTo(.12f * w, .5f * h); close() }, c, style = st)
        JIcon.CURVE -> drawPath(Path().apply { moveTo(.12f * w, .84f * h); cubicTo(.5f * w, .84f * h, .5f * w, .16f * h, .88f * w, .16f * h) }, c, style = st)
        JIcon.SEARCH -> { drawCircle(c, w * .26f, P(.44f, .44f), style = st); line(P(.64f, .64f), P(.86f, .86f)) }
        JIcon.CHECK -> { line(P(.2f, .52f), P(.42f, .74f)); line(P(.42f, .74f), P(.82f, .26f)) }
        JIcon.CLOSE -> { line(P(.22f, .22f), P(.78f, .78f)); line(P(.78f, .22f), P(.22f, .78f)) }
        JIcon.CHEVRON -> { line(P(.38f, .24f), P(.64f, .5f)); line(P(.64f, .5f), P(.38f, .76f)) }
        JIcon.EXPORT -> { line(P(.5f, .64f), P(.5f, .14f)); line(P(.5f, .14f), P(.3f, .34f)); line(P(.5f, .14f), P(.7f, .34f)); drawPath(Path().apply { moveTo(.2f * w, .5f * h); lineTo(.2f * w, .86f * h); lineTo(.8f * w, .86f * h); lineTo(.8f * w, .5f * h) }, c, style = st) }
        JIcon.TEMPLATE -> drawPath(Path().apply { moveTo(.5f * w, .1f * h); lineTo(.88f * w, .3f * h); lineTo(.88f * w, .7f * h); lineTo(.5f * w, .9f * h); lineTo(.12f * w, .7f * h); lineTo(.12f * w, .3f * h); close(); moveTo(.12f * w, .3f * h); lineTo(.5f * w, .5f * h); lineTo(.88f * w, .3f * h); moveTo(.5f * w, .5f * h); lineTo(.5f * w, .9f * h) }, c, style = st)
        JIcon.TUTORIAL -> drawPath(Path().apply { moveTo(.12f * w, .24f * h); lineTo(.12f * w, .8f * h); lineTo(.5f * w, .7f * h); lineTo(.88f * w, .8f * h); lineTo(.88f * w, .24f * h); lineTo(.5f * w, .34f * h); close(); moveTo(.5f * w, .34f * h); lineTo(.5f * w, .7f * h) }, c, style = st)
        JIcon.TRASH -> { line(P(.18f, .28f), P(.82f, .28f)); drawPath(Path().apply { moveTo(.28f * w, .28f * h); lineTo(.32f * w, .84f * h); lineTo(.68f * w, .84f * h); lineTo(.72f * w, .28f * h) }, c, style = st); line(P(.4f, .16f), P(.6f, .16f)) }
        JIcon.FULLSCREEN -> { listOf(Triple(.16f, .16f, 1), Triple(.84f, .16f, 2), Triple(.16f, .84f, 3), Triple(.84f, .84f, 4)).forEach { (x, y, k) ->
            val dx = if (x < .5f) .2f else -.2f; val dy = if (y < .5f) .2f else -.2f; line(P(x, y), P(x + dx, y)); line(P(x, y), P(x, y + dy)); if (k < 0) Unit } }
        JIcon.LOOP -> { drawRoundRect(c, P(.14f, .26f), Size(.72f * w, .48f * h), CornerRadius(w * .16f), style = st) }
    }
}

// ------------------------------------------------------------------ komponen
fun Modifier.neonCard(radius: Dp = 16.dp, fill: Color = JColors.Card, glow: Color = JColors.Line): Modifier =
    this.clip(RoundedCornerShape(radius)).background(Brush.verticalGradient(listOf(fill, JColors.Surface))).border(1.dp, glow, RoundedCornerShape(radius))

@Composable
fun PrimaryButton(text: String, modifier: Modifier = Modifier, icon: JIcon? = null, enabled: Boolean = true, onClick: () -> Unit) {
    Box(modifier.fillMaxWidth().height(52.dp).clip(RoundedCornerShape(14.dp))
        .background(Brush.horizontalGradient(if (enabled) listOf(Color(0xFFB80F36), Color(0xFFF0264E)) else listOf(Color(0xFF3A2128), Color(0xFF3A2128))))
        .clickable(enabled = enabled, onClick = onClick), contentAlignment = Alignment.Center) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (icon != null) JIconView(icon, 20.dp)
            Text(text, color = JColors.White, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
fun SmallIconButton(icon: JIcon, tint: Color = JColors.White, size: Dp = 24.dp, onClick: () -> Unit) {
    Box(Modifier.size(44.dp).clip(RoundedCornerShape(22.dp)).clickable(onClick = onClick), contentAlignment = Alignment.Center) { JIconView(icon, size, tint) }
}

@Composable
fun ScreenTopBar(title: String, onBack: (() -> Unit)?, trailing: @Composable () -> Unit = {}) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        if (onBack != null) SmallIconButton(JIcon.BACK, onClick = onBack) else Box(Modifier.size(12.dp))
        Text(title, color = JColors.White, fontSize = 18.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
        trailing()
    }
}

/** Logo: mahkota + "Jayden Motion Studio" (huruf miring). Artwork asli dari mockup tidak bisa dipakai, jadi logo digambar vektor. */
@Composable
fun JaydenLogo(big: Boolean = false) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        JIconView(JIcon.CROWN, if (big) 64.dp else 30.dp, JColors.Cyan)
        Text("Jayden", color = JColors.White, fontSize = if (big) 40.sp else 20.sp, fontFamily = FontFamily.Cursive, fontStyle = FontStyle.Italic, fontWeight = FontWeight.Bold)
        Text("Motion Studio", color = JColors.Cyan, fontSize = if (big) 28.sp else 14.sp, fontFamily = FontFamily.Cursive, fontStyle = FontStyle.Italic)
    }
}

@Composable
fun BottomNav(items: List<Pair<String, JIcon>>, selected: Int, onSelect: (Int) -> Unit) {
    Row(Modifier.fillMaxWidth().background(JColors.Surface).border(1.dp, JColors.Line.copy(alpha = .25f)).padding(vertical = 6.dp)) {
        items.forEachIndexed { i, (label, icon) ->
            val on = i == selected
            Column(Modifier.weight(1f).clickable { onSelect(i) }.padding(vertical = 4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                JIconView(icon, 24.dp, if (on) JColors.Cyan else JColors.Silver)
                Text(label, color = if (on) JColors.Cyan else JColors.Silver, fontSize = 11.sp, textAlign = TextAlign.Center)
                Box(Modifier.padding(top = 3.dp).height(2.dp).fillMaxWidth(0.4f).background(if (on) JColors.Cyan else Color.Transparent))
            }
        }
    }
}

/** Latar gradien merah-gelap dengan kilau (pengganti artwork). */
fun Modifier.crimsonBackdrop(): Modifier = this.background(Brush.verticalGradient(listOf(Color(0xFF2A0610), Color(0xFF0B0407), Color(0xFF080306))))
