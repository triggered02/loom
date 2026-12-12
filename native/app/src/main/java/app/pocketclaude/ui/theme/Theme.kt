package app.pocketclaude.ui.theme

import android.app.Activity
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Density
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import app.pocketclaude.R

data class PocketPalette(
    val bg: Color,
    val bgDeep: Color,
    val sidebar: Color,
    val panel: Color,
    val panel2: Color,
    val composer: Color,
    val userBubble: Color,
    val selected: Color,
    val hover: Color,
    val chip: Color,
    val text: Color,
    val textSoft: Color,
    val muted: Color,
    val muted2: Color,
    val border: Color,
    val borderSoft: Color,
    val accent: Color,
    val danger: Color,
    val success: Color,
    val isDark: Boolean,
)

val LocalPocketPalette = compositionLocalOf { pocketPalette("claude-dark", null) }

data class Skin(
    val id: String,
    val name: String,
    val description: String,
    val swatch: List<Color>,
    val dark: Boolean,
)

val SKINS = listOf(
    Skin(
        "claude-dark", "Claude Dark", "Warm graphite, the original",
        listOf(Color(0xFF1F1F1E), Color(0xFF2B2B29), Color(0xFFF0EEE7), Color(0xFFD97757)), true,
    ),
    Skin(
        "claude-light", "Claude Light", "Paper, ink and terracotta",
        listOf(Color(0xFFFAF9F5), Color(0xFFFFFFFF), Color(0xFF1F1E1B), Color(0xFFC96442)), false,
    ),
    Skin(
        "oled", "True Black", "OLED-friendly pure black",
        listOf(Color(0xFF000000), Color(0xFF111110), Color(0xFFF4F2EC), Color(0xFFE08A68)), true,
    ),
    Skin(
        "midnight", "Midnight", "Deep blue, cool accent",
        listOf(Color(0xFF0D1320), Color(0xFF172033), Color(0xFFE8EEFC), Color(0xFF7AA2F7)), true,
    ),
    Skin(
        "sepia", "Sepia", "Warm reading mode",
        listOf(Color(0xFFF3EAD7), Color(0xFFFBF5E7), Color(0xFF3A2F24), Color(0xFFA35D2A)), false,
    ),
    Skin(
        "rose", "Rosewood", "Muted plum and blush",
        listOf(Color(0xFF1C1416), Color(0xFF2A1D21), Color(0xFFF6E9E8), Color(0xFFE58A9A)), true,
    ),
)

val ACCENTS = listOf(
    "#d97757", "#c96442", "#e0a458", "#7aa2f7",
    "#8fbc8f", "#b48cf2", "#e58a9a", "#d6d3c8",
)

fun pocketPalette(themeId: String, accentHex: String?): PocketPalette {
    val base = when (themeId) {
        "claude-light" -> PocketPalette(
            bg = Color(0xFFFAF9F5), bgDeep = Color(0xFFF3F1EA), sidebar = Color(0xFFF0EEE8),
            panel = Color(0xFFFFFFFF), panel2 = Color(0xFFF2F0EA), composer = Color(0xFFFFFFFF),
            userBubble = Color(0xFFECE9E1), selected = Color(0xFFDEDBD2), hover = Color(0xFFE8E5DD),
            chip = Color(0xFFEFEDE6), text = Color(0xFF1F1E1B), textSoft = Color(0xFF3B3934),
            muted = Color(0xFF6F6D66), muted2 = Color(0xFF9A978E), border = Color(0xFFE2DFD6),
            borderSoft = Color(0xFFEBE8E0), accent = Color(0xFFC96442), danger = Color(0xFFB84C3A),
            success = Color(0xFF5E8A5E), isDark = false,
        )
        "oled" -> PocketPalette(
            bg = Color(0xFF000000), bgDeep = Color(0xFF000000), sidebar = Color(0xFF050505),
            panel = Color(0xFF0D0D0C), panel2 = Color(0xFF141413), composer = Color(0xFF10100F),
            userBubble = Color(0xFF171716), selected = Color(0xFF292927), hover = Color(0xFF171716),
            chip = Color(0xFF171716), text = Color(0xFFF4F2EC), textSoft = Color(0xFFD4D2CB),
            muted = Color(0xFF93918A), muted2 = Color(0xFF63615C), border = Color(0xFF262624),
            borderSoft = Color(0xFF1A1A19), accent = Color(0xFFE08A68), danger = Color(0xFFE0715F),
            success = Color(0xFF8FBC8F), isDark = true,
        )
        "midnight" -> PocketPalette(
            bg = Color(0xFF0D1320), bgDeep = Color(0xFF090E18), sidebar = Color(0xFF0A0F18),
            panel = Color(0xFF151D2B), panel2 = Color(0xFF1B2536), composer = Color(0xFF151D2B),
            userBubble = Color(0xFF1C2A40), selected = Color(0xFF273852), hover = Color(0xFF172132),
            chip = Color(0xFF1A263A), text = Color(0xFFE8EEFC), textSoft = Color(0xFFC7D2E6),
            muted = Color(0xFF8794AA), muted2 = Color(0xFF5C6980), border = Color(0xFF263248),
            borderSoft = Color(0xFF1A2435), accent = Color(0xFF7AA2F7), danger = Color(0xFFE0715F),
            success = Color(0xFF8FBC8F), isDark = true,
        )
        "sepia" -> PocketPalette(
            bg = Color(0xFFF3EAD7), bgDeep = Color(0xFFECE1CA), sidebar = Color(0xFFEFE4CF),
            panel = Color(0xFFFBF5E7), panel2 = Color(0xFFF0E6D2), composer = Color(0xFFFBF5E7),
            userBubble = Color(0xFFE8DCC4), selected = Color(0xFFDDCFB4), hover = Color(0xFFE9DEC9),
            chip = Color(0xFFEDE2CD), text = Color(0xFF3A2F24), textSoft = Color(0xFF554636),
            muted = Color(0xFF7D6B57), muted2 = Color(0xFFA18D76), border = Color(0xFFDDCFB8),
            borderSoft = Color(0xFFE7DBC7), accent = Color(0xFFA35D2A), danger = Color(0xFF9E4434),
            success = Color(0xFF5E7F4E), isDark = false,
        )
        "rose" -> PocketPalette(
            bg = Color(0xFF1C1416), bgDeep = Color(0xFF150F11), sidebar = Color(0xFF171012),
            panel = Color(0xFF261B1E), panel2 = Color(0xFF302126), composer = Color(0xFF261B1E),
            userBubble = Color(0xFF342329), selected = Color(0xFF48313A), hover = Color(0xFF2B1E22),
            chip = Color(0xFF322227), text = Color(0xFFF6E9E8), textSoft = Color(0xFFDFCAC9),
            muted = Color(0xFFA78E8F), muted2 = Color(0xFF745F61), border = Color(0xFF3D2B31),
            borderSoft = Color(0xFF2A1D21), accent = Color(0xFFE58A9A), danger = Color(0xFFE0715F),
            success = Color(0xFF8FBC8F), isDark = true,
        )
        else -> PocketPalette(
            bg = Color(0xFF1F1F1E), bgDeep = Color(0xFF191918), sidebar = Color(0xFF1B1B1A),
            panel = Color(0xFF262624), panel2 = Color(0xFF2C2C29), composer = Color(0xFF2B2B29),
            userBubble = Color(0xFF30302D), selected = Color(0xFF4A4A47), hover = Color(0xFF2A2A28),
            chip = Color(0xFF30302D), text = Color(0xFFF0EEE7), textSoft = Color(0xFFD8D6CF),
            muted = Color(0xFF9B9A93), muted2 = Color(0xFF6F6E68), border = Color(0xFF3A3A37),
            borderSoft = Color(0xFF2C2C2A), accent = Color(0xFFD97757), danger = Color(0xFFE0715F),
            success = Color(0xFF8FBC8F), isDark = true,
        )
    }
    val parsed = accentHex?.let { runCatching { Color(android.graphics.Color.parseColor(it)) }.getOrNull() }
    return if (parsed != null) base.copy(accent = parsed) else base
}

val InstrumentSerif = FontFamily(Font(R.font.instrument_serif, FontWeight.Normal))
val Inter = FontFamily(
    Font(R.font.inter_regular, FontWeight.Normal),
    Font(R.font.inter_medium, FontWeight.Medium),
    Font(R.font.inter_semibold, FontWeight.SemiBold),
)

private fun baseTypography(): Typography {
    val family = Inter
    return Typography(
        displayLarge = TextStyle(fontFamily = InstrumentSerif, fontSize = 52.sp, lineHeight = 56.sp),
        displayMedium = TextStyle(fontFamily = InstrumentSerif, fontSize = 42.sp, lineHeight = 46.sp),
        displaySmall = TextStyle(fontFamily = InstrumentSerif, fontSize = 34.sp, lineHeight = 38.sp),
        headlineLarge = TextStyle(fontFamily = family, fontWeight = FontWeight.SemiBold, fontSize = 28.sp, lineHeight = 34.sp, letterSpacing = (-0.4).sp),
        headlineMedium = TextStyle(fontFamily = family, fontWeight = FontWeight.SemiBold, fontSize = 23.sp, lineHeight = 29.sp, letterSpacing = (-0.3).sp),
        headlineSmall = TextStyle(fontFamily = family, fontWeight = FontWeight.SemiBold, fontSize = 19.sp, lineHeight = 24.sp, letterSpacing = (-0.2).sp),
        titleLarge = TextStyle(fontFamily = family, fontWeight = FontWeight.SemiBold, fontSize = 17.sp, lineHeight = 22.sp, letterSpacing = (-0.2).sp),
        titleMedium = TextStyle(fontFamily = family, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, lineHeight = 20.sp, letterSpacing = (-0.1).sp),
        titleSmall = TextStyle(fontFamily = family, fontWeight = FontWeight.Medium, fontSize = 13.sp, lineHeight = 18.sp),
        bodyLarge = TextStyle(fontFamily = family, fontWeight = FontWeight.Normal, fontSize = 16.sp, lineHeight = 24.sp, letterSpacing = (-0.1).sp),
        bodyMedium = TextStyle(fontFamily = family, fontWeight = FontWeight.Normal, fontSize = 14.sp, lineHeight = 21.sp),
        bodySmall = TextStyle(fontFamily = family, fontWeight = FontWeight.Normal, fontSize = 12.sp, lineHeight = 17.sp),
        labelLarge = TextStyle(fontFamily = family, fontWeight = FontWeight.Medium, fontSize = 14.sp, lineHeight = 18.sp),
        labelMedium = TextStyle(fontFamily = family, fontWeight = FontWeight.Medium, fontSize = 12.sp, lineHeight = 16.sp),
        labelSmall = TextStyle(fontFamily = family, fontWeight = FontWeight.Medium, fontSize = 10.sp, lineHeight = 14.sp, letterSpacing = 0.4.sp),
    )
}

@Composable
fun PocketClaudeTheme(
    themeId: String,
    accentHex: String?,
    content: @Composable () -> Unit,
) {
    val target = pocketPalette(themeId, accentHex)
    val duration = 300
    val animated = PocketPalette(
        bg = animateColorAsState(target.bg, tween(duration), label = "bg").value,
        bgDeep = animateColorAsState(target.bgDeep, tween(duration), label = "bgDeep").value,
        sidebar = animateColorAsState(target.sidebar, tween(duration), label = "sidebar").value,
        panel = animateColorAsState(target.panel, tween(duration), label = "panel").value,
        panel2 = animateColorAsState(target.panel2, tween(duration), label = "panel2").value,
        composer = animateColorAsState(target.composer, tween(duration), label = "composer").value,
        userBubble = animateColorAsState(target.userBubble, tween(duration), label = "userBubble").value,
        selected = animateColorAsState(target.selected, tween(duration), label = "selected").value,
        hover = animateColorAsState(target.hover, tween(duration), label = "hover").value,
        chip = animateColorAsState(target.chip, tween(duration), label = "chip").value,
        text = animateColorAsState(target.text, tween(duration), label = "text").value,
        textSoft = animateColorAsState(target.textSoft, tween(duration), label = "textSoft").value,
        muted = animateColorAsState(target.muted, tween(duration), label = "muted").value,
        muted2 = animateColorAsState(target.muted2, tween(duration), label = "muted2").value,
        border = animateColorAsState(target.border, tween(duration), label = "border").value,
        borderSoft = animateColorAsState(target.borderSoft, tween(duration), label = "borderSoft").value,
        accent = animateColorAsState(target.accent, tween(duration), label = "accent").value,
        danger = animateColorAsState(target.danger, tween(duration), label = "danger").value,
        success = animateColorAsState(target.success, tween(duration), label = "success").value,
        isDark = target.isDark,
    )

    val colorScheme = if (animated.isDark) {
        darkColorScheme(
            primary = animated.accent,
            onPrimary = Color.White,
            background = animated.bg,
            onBackground = animated.text,
            surface = animated.panel,
            onSurface = animated.text,
            surfaceVariant = animated.panel2,
            onSurfaceVariant = animated.muted,
            outline = animated.border,
            error = animated.danger,
        )
    } else {
        lightColorScheme(
            primary = animated.accent,
            onPrimary = Color.White,
            background = animated.bg,
            onBackground = animated.text,
            surface = animated.panel,
            onSurface = animated.text,
            surfaceVariant = animated.panel2,
            onSurfaceVariant = animated.muted,
            outline = animated.border,
            error = animated.danger,
        )
    }

    val density = LocalDensity.current
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            window.statusBarColor = Color.Transparent.toArgb()
            window.navigationBarColor = Color.Transparent.toArgb()
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = !animated.isDark
                isAppearanceLightNavigationBars = !animated.isDark
            }
        }
    }

    CompositionLocalProvider(
        LocalPocketPalette provides animated,
        LocalDensity provides Density(density.density, 1f),
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = baseTypography(),
            content = content,
        )
    }
}
