package com.lastwave.app.data.local

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore

internal val Context.flexAppearanceStore by preferencesDataStore(name = "flex_advanced_appearance")

internal object FlexAppearanceKeys {
    val glassMode = stringPreferencesKey("glass_mode")
    val theme = stringPreferencesKey("liquid_theme")
    val threeD = booleanPreferencesKey("three_d_liquid_glass")
    val blur = floatPreferencesKey("blur_strength")
    val opacity = floatPreferencesKey("glass_opacity")
    val refraction = floatPreferencesKey("refraction")
    val highlight = floatPreferencesKey("highlight_strength")
    val motion = floatPreferencesKey("motion_speed")
    val reduced = booleanPreferencesKey("adaptive_low_effects")
    val island = booleanPreferencesKey("dynamic_island")
    val islandGlass = booleanPreferencesKey("dynamic_island_glass")
}

internal const val FLEX_GLASS_MODE = "FLEX Glass"
internal const val SIMP_GLASS_MODE = "SimpMusic Glass"
/** No FLEX preset: the app keeps its normal accent / wallpaper / artwork colors. */
internal const val FLEX_THEME_OFF = "Off"

internal data class FlexAppearanceState(
    val glassMode: String = FLEX_GLASS_MODE,
    val theme: String = FLEX_THEME_OFF,
    val threeD: Boolean = false,
    val blur: Float = 0.28f,
    val opacity: Float = 0.78f,
    val refraction: Float = 0.42f,
    val highlight: Float = 0.55f,
    val motion: Float = 1.0f,
    val reduced: Boolean = false,
    val island: Boolean = true,
    val islandGlass: Boolean = true,
)

internal fun Preferences.toFlexAppearance(): FlexAppearanceState {
    val d = FlexAppearanceState()
    return FlexAppearanceState(
        glassMode = this[FlexAppearanceKeys.glassMode] ?: d.glassMode,
        theme = this[FlexAppearanceKeys.theme] ?: d.theme,
        threeD = this[FlexAppearanceKeys.threeD] ?: d.threeD,
        blur = this[FlexAppearanceKeys.blur] ?: d.blur,
        opacity = this[FlexAppearanceKeys.opacity] ?: d.opacity,
        refraction = this[FlexAppearanceKeys.refraction] ?: d.refraction,
        highlight = this[FlexAppearanceKeys.highlight] ?: d.highlight,
        motion = this[FlexAppearanceKeys.motion] ?: d.motion,
        reduced = this[FlexAppearanceKeys.reduced] ?: d.reduced,
        island = this[FlexAppearanceKeys.island] ?: d.island,
        islandGlass = this[FlexAppearanceKeys.islandGlass] ?: d.islandGlass,
    )
}

/** Theme name to seed color. */
internal val FlexThemes: List<Pair<String, String>> = listOf(
    "White" to "#FFFFFF", "Pure Black" to "#000000", "Pink" to "#FF8FB8",
    "Aurora" to "#71D9D1", "Obsidian" to "#9AA4B2", "Violet Haze" to "#B69CFF",
    "Arctic" to "#8BD7FF", "Rose Quartz" to "#FFA6C8", "Emerald" to "#65D6A4",
    "Solar Flare" to "#FFB45C", "Midnight Blue" to "#729BFF", "Crimson" to "#FF7474",
    "Amethyst" to "#C69BFF", "Golden Hour" to "#FFD36E", "Mint" to "#9CE8C3",
    "Cyber Cyan" to "#50E5F2", "Graphite" to "#B8BEC8", "Prism" to "#D7A7FF",
)
