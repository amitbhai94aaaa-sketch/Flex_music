package com.lastwave.app.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import com.lastwave.app.data.local.FLEX_THEME_OFF
import com.lastwave.app.data.local.FlexThemes

/** Whether a theme forces dark or light; null follows the app's Light/Dark/System setting. */
internal fun flexForcedDark(theme: String): Boolean? = when (theme) {
    "Pure Black" -> true
    "White" -> false
    else -> null
}

/** One set of page, panel and accent colors, so every screen matches the chosen theme. */
internal fun ColorScheme.withFlexTheme(theme: String, dark: Boolean): ColorScheme {
    val seed = when (theme) {
        "White" -> Color(0xFF2F6BFF)
        "Pure Black" -> Color(0xFFE8E8E8)
        else -> FlexThemes.firstOrNull { it.first == theme }
            ?.let { Color(android.graphics.Color.parseColor(it.second)) }
            ?: Color(0xFFFF6FA5)
    }
    val neutral = theme == "White" || theme == "Pure Black"
    val base = if (dark) Color.Black else Color.White
    fun mix(amount: Float) = lerp(base, seed, amount)
    val page = when {
        theme == "Pure Black" -> Color.Black
        theme == "White" -> Color.White
        theme == FLEX_THEME_OFF && dark -> Color.Black
        else -> mix(if (dark) 0.10f else 0.14f)
    }
    fun panel(amount: Float) =
        if (neutral || (dark && theme == FLEX_THEME_OFF)) lerp(page, if (dark) Color.White else Color.Black, amount * 0.5f)
        else mix((if (dark) 0.10f else 0.14f) + amount)
    val accent = if (dark) lerp(seed, Color.White, 0.2f) else lerp(seed, Color.Black, if (neutral) 0.05f else 0.35f)
    val onAccent = if (dark) Color.Black else Color.White
    val ink = if (dark) Color(0xFFF4F4F6) else Color(0xFF14141C)
    val soft = lerp(ink, page, 0.3f)
    val chip = lerp(page, accent, 0.28f)
    return copy(
        primary = accent, onPrimary = onAccent,
        primaryContainer = chip, onPrimaryContainer = ink,
        secondary = accent, onSecondary = onAccent,
        secondaryContainer = chip, onSecondaryContainer = ink,
        tertiary = accent, onTertiary = onAccent,
        tertiaryContainer = chip, onTertiaryContainer = ink,
        background = page, onBackground = ink,
        surface = page, onSurface = ink,
        surfaceVariant = panel(0.10f), onSurfaceVariant = soft,
        surfaceContainerLowest = page,
        surfaceContainerLow = panel(0.04f),
        surfaceContainer = panel(0.07f),
        surfaceContainerHigh = panel(0.11f),
        surfaceContainerHighest = panel(0.15f),
        surfaceTint = accent,
        outline = soft,
        outlineVariant = panel(0.20f),
    )
}
