package com.lastwave.app.ui.theme

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.lastwave.app.data.local.FlexAppearanceState
import com.lastwave.app.data.local.SIMP_GLASS_MODE

/**
 * Live values read by every glass renderer. Each factor is 1f at the default
 * slider position, so an untouched install looks exactly as before.
 * Snapshot state: draw/effect blocks that read it redraw on change.
 */
internal object FlexGlassConfig {
    var state by mutableStateOf(FlexAppearanceState())

    /** False until the saved settings are read, so a disabled island never flashes at startup. */
    var loaded by mutableStateOf(false)

    private val defaults = FlexAppearanceState()

    val simp get() = state.glassMode == SIMP_GLASS_MODE
    val depth get() = state.threeD && !state.reduced
    val dispersion get() = simp && !state.reduced

    val blur: Float
        get() {
            val f = state.blur / defaults.blur * (if (simp) 1.22f else 1f)
            return if (state.reduced) f.coerceAtMost(0.75f) else f
        }
    val opacity get() = state.opacity / defaults.opacity
    val refraction get() = state.refraction / defaults.refraction * (if (state.threeD && !state.reduced) 1.35f else 1f)
    val highlight get() = state.highlight / defaults.highlight
    val motion get() = state.motion.coerceIn(0.5f, 1.5f)

    /** Scrim multipliers: SimpMusic glass uses the lighter 0.10..0.42 recipe. */
    val minScrim get() = opacity * (if (simp) 0.56f else 1f)
    val maxScrim get() = opacity * (if (simp) 0.75f else 1f)
}
