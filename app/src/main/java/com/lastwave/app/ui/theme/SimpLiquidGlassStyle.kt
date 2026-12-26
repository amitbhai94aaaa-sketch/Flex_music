package com.lastwave.app.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.dp

/**
 * Alternate glass recipe ported conceptually from the supplied SimpMusic UI.
 * It reuses the already-installed Kyant Backdrop 2.0.1 pipeline in this project,
 * avoiding a second incompatible Backdrop runtime/dependency graph.
 *
 * This is a reusable alternate surface modifier. It is not yet connected to a
 * persisted app-wide style selector; see FLEX_MUSIC_DELIVERY_STATUS.md.
 */
@Composable
fun Modifier.simpLiquidGlassStyle(
    shape: Shape = RoundedCornerShape(24.dp),
    interactive: Boolean = true,
): Modifier {
    val backdrop = LocalLiquidGlassBackdrop.current ?: return this
    if (!isLiquidGlassBackdropSupported()) return this
    val interaction = if (interactive) rememberGlassInteraction() else null
    return drawInteractiveGlass(
        isDark = androidx.compose.foundation.isSystemInDarkTheme(),
        backdrop = backdrop,
        luminanceAnimation = 0.5f,
        shape = shape,
        interaction = interaction,
        pressedScale = 1.045f,
        blurScale = 1.22f,
        minScrim = 0.10f,
        maxScrim = 0.42f,
        chromaticAberration = true,
        backdropAlpha = 0.96f,
    )
}
