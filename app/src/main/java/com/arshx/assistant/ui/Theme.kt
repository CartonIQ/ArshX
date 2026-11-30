package com.arshx.assistant.ui

import android.app.Activity
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import com.arshx.assistant.R
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * "Calm" look (v1.3.0): friendly, rounded, readable. Light = warm white with Parrot Green; dark = Midnight navy with soft indigo.
 * Cards are white (or navy) with a thin line, buttons are pills, one family (Inter Tight, SIL Open Font License, bundled in res/font).
 * The old hard-edged "Signal" look is still available as the last palette.
 */
class Pal(
    val text: Color, val muted: Color, val glass: Color, val glassDeep: Color, val accent: Color,
    val bg: Color, val surface: Color, val edgeTop: Color, val edgeBottom: Color, val dark: Boolean,
    val slab: Color, val onSlab: Color, val shadow: Color,
    val signal: Color = Color(0xFF3D5BFF), val onSignal: Color = Color(0xFFFFFFFF),
)

/** Colour palettes the user can pick in Appearance. Each has a dark and a light version. */
val PALETTE_NAMES = listOf("Calm", "Parrot Green", "Midnight", "Dawn", "Orange Red", "Aqua", "Ronin")
/** The accent swatch shown in the picker (dark, light). */
val PALETTE_SWATCH = listOf(Color(0xFF16803A), Color(0xFF2FBF4A), Color(0xFF7C9CFF), Color(0xFFFF8A5B), Color(0xFFFF4A1C), Color(0xFF4FD1C5), Color(0xFFD91E2B))

private fun mk(
    dark: Boolean, text: Long, muted: Long, bg: Long, surface: Long, line: Long, accent: Long, signal: Long, onSignal: Long,
) = Pal(
    text = Color(text), muted = Color(muted),
    glass = if (dark) Color(text).copy(alpha = 0.05f) else Color(text).copy(alpha = 0.06f),
    glassDeep = if (dark) Color(0x99000000) else Color(0x14000000),
    accent = Color(accent), bg = Color(bg), surface = Color(surface), edgeTop = Color(line), edgeBottom = Color(line), dark = dark,
    slab = Color(signal), onSlab = Color(onSignal), shadow = Color(signal), signal = Color(signal), onSignal = Color(onSignal),
)

private fun palette(id: Int, dark: Boolean): Pal = when (id) {
    1 -> if (dark) mk(true, 0xFFEAF3E6, 0xFF9DB097, 0xFF0A110B, 0xFF131C14, 0xFF3B4D3D, 0xFF4BD865, 0xFF2FBF4A, 0xFF07130A)
         else mk(false, 0xFF0B1A0E, 0xFF4A5C4B, 0xFFEEF4E8, 0xFFF8FBF4, 0xFF0B1A0E, 0xFF0F7A28, 0xFF2FBF4A, 0xFF07130A)
    2 -> if (dark) mk(true, 0xFFE8ECFA, 0xFF97A0C4, 0xFF070B1C, 0xFF0F1530, 0xFF2E3869, 0xFF8EA8FF, 0xFF7C9CFF, 0xFF060A1E)
         else mk(false, 0xFF0A1030, 0xFF4B5379, 0xFFE9ECF8, 0xFFF6F7FD, 0xFF0A1030, 0xFF2A3DAA, 0xFF3A4FD0, 0xFFFFFFFF)
    3 -> if (dark) mk(true, 0xFFFBEDE4, 0xFFC4A99B, 0xFF170F11, 0xFF221619, 0xFF5A3F44, 0xFFFF9C78, 0xFFFF8A5B, 0xFF1A0D08)
         else mk(false, 0xFF2A1410, 0xFF7A5A50, 0xFFFBEFE6, 0xFFFFF8F2, 0xFF2A1410, 0xFFC4471C, 0xFFFF8A5B, 0xFF1A0D08)
    4 -> if (dark) mk(true, 0xFFF4EFEA, 0xFFAFA59C, 0xFF0E0C0B, 0xFF1A1715, 0xFF4F4540, 0xFFFF6A3F, 0xFFFF4A1C, 0xFF140805)
         else mk(false, 0xFF140C08, 0xFF5E524A, 0xFFF5F0EA, 0xFFFCF9F5, 0xFF140C08, 0xFFC92F06, 0xFFFF4A1C, 0xFF140805)
    // 6 = Ronin (default since 2.2): black, crimson and white, built around the ARSHX logo
    6 -> if (dark) mk(true, 0xFFF6F2EF, 0xFFA89E9B, 0xFF070707, 0xFF121010, 0xFF2E1C1F, 0xFFFF4B55, 0xFFD91E2B, 0xFFFFFFFF)
         else mk(false, 0xFF140C0C, 0xFF6B5B5B, 0xFFF6F2F0, 0xFFFFFFFF, 0xFFE4D8D6, 0xFFB3121F, 0xFFC8102E, 0xFFFFFFFF)
    // 5 = Aqua (default since 2.1): graphite with a cool teal at night, soft white-teal by day
    5 -> if (dark) mk(true, 0xFFE9F3F2, 0xFF8FA9A8, 0xFF0A1012, 0xFF121B1E, 0xFF223337, 0xFF5FD6C8, 0xFF4FD1C5, 0xFF04211F)
         else mk(false, 0xFF0B1F20, 0xFF4A6465, 0xFFF1F6F6, 0xFFFFFFFF, 0xFFD6E3E3, 0xFF0B7C79, 0xFF0B7F7B, 0xFFFFFFFF)
    // 0 = Calm: warm white + Parrot Green by day, Midnight navy + soft indigo at night
    else -> if (dark) mk(true, 0xFFEAEEFB, 0xFF9AA5CF, 0xFF0B1020, 0xFF141B33, 0xFF28325C, 0xFF8FA8FF, 0xFF8FA8FF, 0xFF0B1020)
            else mk(false, 0xFF17201A, 0xFF5E6A61, 0xFFF6F5F1, 0xFFFFFFFF, 0xFFE3E1D9, 0xFF16803A, 0xFF16803A, 0xFFFFFFFF)
}

private val DarkPal = Pal(
    text = Color(0xFFF2F1EC), muted = Color(0xFFA3A39C), glass = Color(0x0DF2F1EC), glassDeep = Color(0x99000000), accent = Color(0xFF6C86FF),
    bg = Color(0xFF0C0C0E), surface = Color(0xFF17171A), edgeTop = Color(0xFF4A4A52), edgeBottom = Color(0xFF4A4A52), dark = true,
    slab = Color(0xFFF2F1EC), onSlab = Color(0xFF0C0C0E), shadow = Color(0xFF3D5BFF),
)
private val LightPal = Pal(
    text = Color(0xFF0C0C0E), muted = Color(0xFF55554F), glass = Color(0x0F0C0C0E), glassDeep = Color(0x14000000), accent = Color(0xFF1B36E8),
    bg = Color(0xFFF2F1EC), surface = Color(0xFFFAFAF6), edgeTop = Color(0xFF0C0C0E), edgeBottom = Color(0xFF0C0C0E), dark = false,
    slab = Color(0xFF0C0C0E), onSlab = Color(0xFFF2F1EC), shadow = Color(0xFF3D5BFF),
)

val LocalPal = staticCompositionLocalOf { DarkPal }
val LocalReduce = staticCompositionLocalOf { false }
val LocalHaptics = staticCompositionLocalOf { true }

// One variable font file; Compose picks the weight from it (Android 8+, which is our minSdk).
val SansFamily = FontFamily(
    Font(R.font.inter_tight, FontWeight.Normal),
    Font(R.font.inter_tight, FontWeight.Medium),
    Font(R.font.inter_tight, FontWeight.SemiBold),
    Font(R.font.inter_tight, FontWeight.Bold),
    Font(R.font.inter_tight, FontWeight.ExtraBold),
)

object Ax {
    val InkColor = Color(0xFF0C0C0E)
    val Paper = Color(0xFFF2F1EC)
    /** The main colour of the chosen palette (cobalt by default). */
    val Signal: Color @Composable get() = LocalPal.current.signal
    /** Text colour for text drawn on a Signal fill; each palette picks one that stays readable. */
    val OnSignal: Color @Composable get() = LocalPal.current.onSignal
    // theme-dependent colours
    val Text: Color @Composable get() = LocalPal.current.text
    val Muted: Color @Composable get() = LocalPal.current.muted
    val Glass: Color @Composable get() = LocalPal.current.glass
    val GlassDeep: Color @Composable get() = LocalPal.current.glassDeep
    val Accent: Color @Composable get() = LocalPal.current.accent
    val Surface: Color @Composable get() = LocalPal.current.surface
    val Line: Color @Composable get() = LocalPal.current.edgeTop
    /** Text colour to use on top of a slab (the solid paper button in dark mode, the ink button in light mode). */
    val Ink: Color @Composable get() = LocalPal.current.onSlab
}

val HeadStyle: TextStyle
    @Composable get() = TextStyle(fontFamily = SansFamily, fontWeight = FontWeight.ExtraBold, color = Ax.Text, letterSpacing = (-0.6).sp)
val AccentStyle: TextStyle
    @Composable get() = TextStyle(fontFamily = SansFamily, fontWeight = FontWeight.Bold, color = Ax.Accent, letterSpacing = (-0.5).sp)
val LabelStyle: TextStyle
    @Composable get() = TextStyle(fontFamily = SansFamily, fontSize = 12.sp, letterSpacing = 1.sp, fontWeight = FontWeight.Bold, color = Ax.Muted)

private fun typo(): Typography {
    val d = Typography()
    fun TextStyle.f() = copy(fontFamily = SansFamily)
    return d.copy(
        displayLarge = d.displayLarge.f(), displayMedium = d.displayMedium.f(), displaySmall = d.displaySmall.f(),
        headlineLarge = d.headlineLarge.f(), headlineMedium = d.headlineMedium.f(), headlineSmall = d.headlineSmall.f(),
        titleLarge = d.titleLarge.f(), titleMedium = d.titleMedium.f(), titleSmall = d.titleSmall.f(),
        bodyLarge = d.bodyLarge.f(), bodyMedium = d.bodyMedium.f(), bodySmall = d.bodySmall.f(),
        labelLarge = d.labelLarge.f(), labelMedium = d.labelMedium.f(), labelSmall = d.labelSmall.f(),
    )
}

/** mode: 0 follow system, 1 dark, 2 light. */
@Composable
fun ArshXTheme(mode: Int, reduceEffects: Boolean, haptics: Boolean = true, paletteId: Int = 0, textScale: Float = 1f, content: @Composable () -> Unit) {
    val dark = when (mode) { 1 -> true; 2 -> false; else -> isSystemInDarkTheme() }
    val pal = palette(paletteId, dark)
    val view = LocalView.current
    SideEffect {
        val w = (view.context as? Activity)?.window ?: return@SideEffect
        val c = WindowCompat.getInsetsController(w, view)
        c.isAppearanceLightStatusBars = !dark
        c.isAppearanceLightNavigationBars = !dark
    }
    val scheme = if (dark) darkColorScheme(primary = pal.signal, onPrimary = pal.onSignal, background = pal.bg, surface = pal.surface, onSurface = pal.text)
    else lightColorScheme(primary = pal.signal, onPrimary = pal.onSignal, background = pal.bg, surface = pal.surface, onSurface = pal.text)
    val square = if (paletteId == 5) RoundedCornerShape(0.dp).let { Shapes(it, it, it, it, it) }
    else Shapes(RoundedCornerShape(12.dp), RoundedCornerShape(16.dp), RoundedCornerShape(20.dp), RoundedCornerShape(24.dp), RoundedCornerShape(28.dp))
    val base = androidx.compose.ui.platform.LocalDensity.current
    val dens = androidx.compose.ui.unit.Density(base.density, base.fontScale * textScale.coerceIn(0.85f, 1.4f))
    CompositionLocalProvider(androidx.compose.ui.platform.LocalDensity provides dens, LocalPal provides pal, LocalReduce provides reduceEffects, LocalHaptics provides haptics) {
        MaterialTheme(colorScheme = scheme, typography = typo(), shapes = square) { Surface(color = Color.Transparent, contentColor = pal.text, content = content) }
    }
}

private val Card = RoundedCornerShape(20.dp)

/** A card: surface colour with a thin line and rounded corners. */
@Composable
fun Modifier.glass(shape: Shape = Card): Modifier {
    val p = LocalPal.current
    return this.clip(shape).background(p.surface).border(1.dp, p.edgeTop, shape)
}

/** A solid block in the main colour (rounded). */
@Composable
fun Modifier.metal(shape: Shape = RoundedCornerShape(16.dp)): Modifier {
    val p = LocalPal.current
    return this.clip(shape).background(p.slab)
}

/** Solid main-colour button body. The old hard shadow is gone; [offset] is kept so existing callers still compile. */
@Composable
@Suppress("UNUSED_PARAMETER")
fun Modifier.slab(offset: Dp = 0.dp): Modifier {
    val p = LocalPal.current
    return this.clip(RoundedCornerShape(26.dp)).background(p.slab)
}

@Composable
fun Rule(modifier: Modifier = Modifier, color: Color = Ax.Line) {
    Box(modifier.fillMaxWidth().height(1.dp).background(color))
}

/** Backdrop: one flat colour. Cheap to draw and kind to the battery. */
@Composable
fun PaintBackground() {
    val p = LocalPal.current
    Canvas(Modifier.fillMaxSize()) { drawRect(p.bg) }
}

/** The assistant's mark: a soft disc that breathes while the model is working. */
@Composable
fun Orb(dp: Dp, modifier: Modifier = Modifier, active: Boolean = false) {
    val reduce = LocalReduce.current
    val p = LocalPal.current
    val phase = if (reduce) 0f else rememberInfiniteTransition(label = "orb").animateFloat(
        0f, 1f, infiniteRepeatable(tween(if (active) 1400 else 4200, easing = LinearEasing), RepeatMode.Restart), label = "phase",
    ).value
    Canvas(modifier.size(dp)) {
        val half = size.minDimension / 2f
        val c = Offset(size.width / 2f, size.height / 2f)
        drawCircle(p.signal.copy(alpha = 0.16f), radius = half * (0.78f + 0.2f * phase), center = c)
        drawCircle(p.signal, radius = half * 0.52f, center = c)
        drawCircle(p.onSignal.copy(alpha = 0.9f), radius = half * 0.16f, center = Offset(c.x - half * 0.14f, c.y - half * 0.14f))
    }
}

/** Main call-to-action: a solid slab with a gold offset shadow. Needs about 6dp of free space on the right and below. */
@Composable
fun MetalButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    Box(
        modifier.heightIn(min = 52.dp).alpha(if (enabled) 1f else 0.45f).slab()
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick).padding(horizontal = 24.dp),
        contentAlignment = Alignment.Center,
    ) { Text(text, color = Ax.Ink, fontWeight = FontWeight.Bold, fontSize = 15.sp) }
}

@Composable
fun GlassChip(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, selected: Boolean = false, enabled: Boolean = true) {
    val p = LocalPal.current
    val pill = RoundedCornerShape(999.dp)
    val m = if (selected) modifier.clip(pill).background(p.slab) else modifier.clip(pill).border(1.dp, p.edgeTop, pill)
    Box(
        m.heightIn(min = 44.dp).alpha(if (enabled) 1f else 0.4f).clickable(enabled = enabled, role = Role.Button, onClick = onClick).padding(horizontal = 16.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, color = if (selected) p.onSlab else p.text, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
    }
}

@Composable
fun MicIcon(color: Color, dp: Dp = 22.dp) {
    Canvas(Modifier.size(dp)) {
        val w = size.width; val h = size.height; val sw = w * 0.09f
        drawRoundRect(color, topLeft = Offset(w * 0.35f, h * 0.06f), size = Size(w * 0.30f, h * 0.52f), cornerRadius = CornerRadius(w * 0.15f))
        drawArc(color, 0f, 180f, false, topLeft = Offset(w * 0.2f, h * 0.28f), size = Size(w * 0.6f, h * 0.46f), style = Stroke(sw, cap = StrokeCap.Round))
        drawLine(color, Offset(w * 0.5f, h * 0.74f), Offset(w * 0.5f, h * 0.92f), strokeWidth = sw, cap = StrokeCap.Round)
    }
}

/** Small drawn icons so no icon library is needed. */
@Composable
fun LineIcon(kind: String, color: Color, dp: Dp = 22.dp) {
    Canvas(Modifier.size(dp)) {
        val w = size.width; val sw = w * 0.075f
        val st = Stroke(sw, cap = StrokeCap.Round)
        fun line(x1: Float, y1: Float, x2: Float, y2: Float) = drawLine(color, Offset(w * x1, w * y1), Offset(w * x2, w * y2), sw, StrokeCap.Round)
        when (kind) {
            "back" -> { line(0.8f, 0.5f, 0.2f, 0.5f); line(0.2f, 0.5f, 0.45f, 0.25f); line(0.2f, 0.5f, 0.45f, 0.75f) }
            "chevron" -> { line(0.38f, 0.22f, 0.66f, 0.5f); line(0.66f, 0.5f, 0.38f, 0.78f) }
            "send" -> { line(0.5f, 0.8f, 0.5f, 0.2f); line(0.5f, 0.2f, 0.22f, 0.48f); line(0.5f, 0.2f, 0.78f, 0.48f) }
            "plus" -> { line(0.5f, 0.2f, 0.5f, 0.8f); line(0.2f, 0.5f, 0.8f, 0.5f) }
            "stop" -> drawRect(color, topLeft = Offset(w * 0.25f, w * 0.25f), size = Size(w * 0.5f, w * 0.5f))
            "clock" -> { drawCircle(color, radius = w * 0.38f, center = Offset(w * 0.5f, w * 0.5f), style = st); line(0.5f, 0.3f, 0.5f, 0.5f); line(0.5f, 0.5f, 0.64f, 0.58f) }
            "search" -> { drawCircle(color, radius = w * 0.26f, center = Offset(w * 0.45f, w * 0.45f), style = st); line(0.65f, 0.65f, 0.84f, 0.84f) }
            "gear" -> {
                drawCircle(color, radius = w * 0.17f, center = Offset(w * 0.5f, w * 0.5f), style = st)
                for (i in 0 until 8) {
                    val a = i * (PI.toFloat() / 4f)
                    line(0.5f + 0.30f * cos(a), 0.5f + 0.30f * sin(a), 0.5f + 0.40f * cos(a), 0.5f + 0.40f * sin(a))
                }
            }
            "dots" -> for (i in 0..2) drawCircle(color, radius = w * 0.07f, center = Offset(w * (0.2f + 0.3f * i), w * 0.5f))
            "copy" -> { drawRect(color, topLeft = Offset(w * 0.34f, w * 0.34f), size = Size(w * 0.46f, w * 0.46f), style = st); line(0.2f, 0.62f, 0.2f, 0.2f); line(0.2f, 0.2f, 0.62f, 0.2f) }
            "speak" -> { line(0.2f, 0.4f, 0.2f, 0.6f); line(0.2f, 0.4f, 0.4f, 0.4f); line(0.4f, 0.4f, 0.6f, 0.22f); line(0.6f, 0.22f, 0.6f, 0.78f); line(0.6f, 0.78f, 0.4f, 0.6f); line(0.4f, 0.6f, 0.2f, 0.6f); line(0.76f, 0.38f, 0.76f, 0.62f) }
            "redo" -> { drawArc(color, 40f, 280f, false, topLeft = Offset(w * 0.2f, w * 0.2f), size = Size(w * 0.6f, w * 0.6f), style = st); line(0.5f, 0.1f, 0.62f, 0.2f); line(0.5f, 0.3f, 0.62f, 0.2f) }
            "lock" -> { drawRect(color, topLeft = Offset(w * 0.24f, w * 0.46f), size = Size(w * 0.52f, w * 0.38f), style = st); drawArc(color, 180f, 180f, false, topLeft = Offset(w * 0.34f, w * 0.18f), size = Size(w * 0.32f, w * 0.5f), style = st) }
            "doc" -> { drawRect(color, topLeft = Offset(w * 0.25f, w * 0.14f), size = Size(w * 0.5f, w * 0.72f), style = st); line(0.36f, 0.4f, 0.64f, 0.4f); line(0.36f, 0.55f, 0.64f, 0.55f); line(0.36f, 0.7f, 0.56f, 0.7f) }
            "clip" -> { drawRect(color, topLeft = Offset(w * 0.24f, w * 0.2f), size = Size(w * 0.52f, w * 0.66f), style = st); drawRect(color, topLeft = Offset(w * 0.38f, w * 0.1f), size = Size(w * 0.24f, w * 0.16f)) }
            "lang" -> { drawCircle(color, radius = w * 0.36f, center = Offset(w * 0.5f, w * 0.5f), style = st); line(0.14f, 0.5f, 0.86f, 0.5f); drawOval(color, topLeft = Offset(w * 0.36f, w * 0.14f), size = Size(w * 0.28f, w * 0.72f), style = st) }
            "menu" -> { line(0.2f, 0.3f, 0.8f, 0.3f); line(0.2f, 0.5f, 0.8f, 0.5f); line(0.2f, 0.7f, 0.6f, 0.7f) }
            "code" -> { line(0.34f, 0.3f, 0.14f, 0.5f); line(0.14f, 0.5f, 0.34f, 0.7f); line(0.66f, 0.3f, 0.86f, 0.5f); line(0.86f, 0.5f, 0.66f, 0.7f); line(0.56f, 0.22f, 0.44f, 0.78f) }
            "bulb" -> { drawCircle(color, radius = w * 0.24f, center = Offset(w * 0.5f, w * 0.4f), style = st); line(0.42f, 0.74f, 0.58f, 0.74f); line(0.44f, 0.86f, 0.56f, 0.86f) }
            "chat" -> { drawRoundRect(color, topLeft = Offset(w * 0.16f, w * 0.2f), size = Size(w * 0.68f, w * 0.46f), cornerRadius = CornerRadius(w * 0.1f), style = st); line(0.34f, 0.66f, 0.3f, 0.84f); line(0.3f, 0.84f, 0.5f, 0.66f) }
            "palette" -> {
                drawCircle(color, radius = w * 0.36f, center = Offset(w * 0.5f, w * 0.5f), style = st)
                drawCircle(color, radius = w * 0.05f, center = Offset(w * 0.36f, w * 0.42f)); drawCircle(color, radius = w * 0.05f, center = Offset(w * 0.52f, w * 0.34f)); drawCircle(color, radius = w * 0.05f, center = Offset(w * 0.64f, w * 0.48f))
            }
            "edit" -> { line(0.24f, 0.76f, 0.7f, 0.3f); line(0.7f, 0.3f, 0.78f, 0.38f); line(0.78f, 0.38f, 0.32f, 0.84f); line(0.24f, 0.76f, 0.32f, 0.84f); line(0.2f, 0.86f, 0.4f, 0.86f) }
            "flag" -> { line(0.3f, 0.14f, 0.3f, 0.88f); line(0.3f, 0.2f, 0.78f, 0.3f); line(0.78f, 0.3f, 0.3f, 0.52f) }
            "chip" -> {
                drawRoundRect(color, topLeft = Offset(w * 0.28f, w * 0.28f), size = Size(w * 0.44f, w * 0.44f), cornerRadius = CornerRadius(w * 0.06f), style = st)
                for (t in listOf(0.4f, 0.6f)) { line(t, 0.12f, t, 0.28f); line(t, 0.72f, t, 0.88f); line(0.12f, t, 0.28f, t); line(0.72f, t, 0.88f, t) }
            }
            "mic" -> { drawRoundRect(color, topLeft = Offset(w * 0.38f, w * 0.14f), size = Size(w * 0.24f, w * 0.44f), cornerRadius = CornerRadius(w * 0.12f), style = st); drawArc(color, 0f, 180f, false, topLeft = Offset(w * 0.26f, w * 0.34f), size = Size(w * 0.48f, w * 0.36f), style = st); line(0.5f, 0.7f, 0.5f, 0.86f) }
            "down" -> { line(0.25f, 0.4f, 0.5f, 0.65f); line(0.5f, 0.65f, 0.75f, 0.4f) }
            "up" -> { line(0.25f, 0.62f, 0.5f, 0.37f); line(0.5f, 0.37f, 0.75f, 0.62f) }
            else -> drawCircle(color, radius = w * 0.1f, center = Offset(w * 0.5f, w * 0.5f))
        }
    }
}

/** Rounded toggle in the main colour when on. 52 x 32 dp visual, 48dp touch height. [onSlab] = drawn on top of a main-colour block. */
@Composable
fun SquareSwitch(checked: Boolean, onChange: (Boolean) -> Unit, modifier: Modifier = Modifier, onSlab: Boolean = false) {
    val p = LocalPal.current
    val haptic = LocalHapticFeedback.current
    val buzz = LocalHaptics.current
    val edge = if (onSlab) p.onSlab else p.muted
    val trackOn = if (onSlab) p.onSlab else p.accent
    val knobOn = if (onSlab) p.accent else p.onSignal
    val pill = RoundedCornerShape(999.dp)
    Box(
        modifier.heightIn(min = 48.dp).clickable(role = Role.Switch) {
            if (buzz) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onChange(!checked)
        },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier.size(52.dp, 32.dp).clip(pill).background(if (checked) trackOn else Color.Transparent).border(1.5.dp, if (checked) trackOn else edge, pill),
        ) {
            Box(
                Modifier.padding(4.dp).size(24.dp).align(if (checked) Alignment.CenterEnd else Alignment.CenterStart)
                    .clip(CircleShape).background(if (checked) knobOn else edge),
            )
        }
    }
}
