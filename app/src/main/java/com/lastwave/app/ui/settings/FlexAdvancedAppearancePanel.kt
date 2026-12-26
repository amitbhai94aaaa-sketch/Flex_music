package com.lastwave.app.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.datastore.preferences.core.edit
import kotlinx.coroutines.launch
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.size
import com.lastwave.app.data.local.FLEX_GLASS_MODE
import com.lastwave.app.data.local.FLEX_THEME_OFF
import com.lastwave.app.data.local.FlexAppearanceKeys
import com.lastwave.app.data.local.FlexThemes
import com.lastwave.app.data.local.SIMP_GLASS_MODE
import com.lastwave.app.data.local.flexAppearanceStore
import com.lastwave.app.data.local.toFlexAppearance
import com.lastwave.app.island.FlexIslandService
import androidx.lifecycle.repeatOnLifecycle

/** Advanced FLEX appearance controls. Values are persisted locally with Preferences DataStore. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun FlexAdvancedAppearancePanel() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val prefs by context.flexAppearanceStore.data.collectAsState(initial = androidx.datastore.preferences.core.emptyPreferences())
    val state = prefs.toFlexAppearance()
    fun save(key: androidx.datastore.preferences.core.Preferences.Key<String>, value: String) {
        scope.launch { context.flexAppearanceStore.edit { it[key] = value } }
    }
    fun save(key: androidx.datastore.preferences.core.Preferences.Key<Float>, value: Float) {
        scope.launch { context.flexAppearanceStore.edit { it[key] = value } }
    }
    fun save(key: androidx.datastore.preferences.core.Preferences.Key<Boolean>, value: Boolean) {
        scope.launch { context.flexAppearanceStore.edit { it[key] = value } }
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
        Text("Dynamic Island", style = MaterialTheme.typography.titleMedium)
        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                FlexSwitchRow("Dynamic Island", "Shows the song over the camera while FLEX MUSIC is in the background.", state.island) {
                    save(FlexAppearanceKeys.island, it)
                }
                FlexSwitchRow(
                    "Island Liquid Glass",
                    "Translucent glass finish with a bright rim.",
                    state.islandGlass,
                ) { save(FlexAppearanceKeys.islandGlass, it) }
                if (state.island) IslandPermissionRow()
            }
        }
        Text("FLEX Advanced Liquid Glass", style = MaterialTheme.typography.titleMedium)
        Text("Glass settings work when Liquid Glass is on (Android 12+, not on low-RAM phones). A theme overrides accent colors until set to Off.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Glass engine", style = MaterialTheme.typography.titleSmall)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    listOf(FLEX_GLASS_MODE, SIMP_GLASS_MODE).forEach { mode ->
                        FilterChip(selected = state.glassMode == mode, onClick = { save(FlexAppearanceKeys.glassMode, mode) }, label = { Text(mode) })
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.weight(1f)) {
                        Text("3D Liquid Glass", style = MaterialTheme.typography.bodyLarge)
                        Text("Adds a stronger depth preset when enabled.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(checked = state.threeD, onCheckedChange = { save(FlexAppearanceKeys.threeD, it) })
                }
                Text("App theme", style = MaterialTheme.typography.titleSmall)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(7.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    FilterChip(
                        selected = state.theme == FLEX_THEME_OFF,
                        onClick = { save(FlexAppearanceKeys.theme, FLEX_THEME_OFF) },
                        label = { Text(FLEX_THEME_OFF) },
                    )
                    FlexThemes.forEach { (name, hex) ->
                        val color = Color(android.graphics.Color.parseColor(hex))
                        FilterChip(
                            selected = state.theme == name,
                            onClick = { save(FlexAppearanceKeys.theme, name) },
                            label = { Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                androidx.compose.foundation.layout.Box(Modifier.size(10.dp).background(color, CircleShape))
                                Text(name)
                            } },
                        )
                    }
                }
            }
        }
        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Advanced material tuning", style = MaterialTheme.typography.titleSmall)
                FlexValueSlider("Blur strength", state.blur, "Lower values are smoother on entry-level phones.") { save(FlexAppearanceKeys.blur, it) }
                FlexValueSlider("Transparency / opacity", state.opacity, "Controls how solid the glass surface appears.") { save(FlexAppearanceKeys.opacity, it) }
                FlexValueSlider("Refraction / depth", state.refraction, "Keep this moderate to avoid visual distortion.") { save(FlexAppearanceKeys.refraction, it) }
                FlexValueSlider("Edge highlight", state.highlight, "Controls rim light and moving highlight intensity.") { save(FlexAppearanceKeys.highlight, it) }
                FlexValueSlider("Animation speed", state.motion, "1.0 is the default spring timing.", 0.5f, 1.5f) { save(FlexAppearanceKeys.motion, it) }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.weight(1f)) {
                        Text("Adaptive low-effects mode")
                        Text("Reduces expensive blur and layered effects on constrained devices.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(checked = state.reduced, onCheckedChange = { save(FlexAppearanceKeys.reduced, it) })
                }
            }
        }
    }
}

@Composable
private fun FlexValueSlider(
    title: String,
    value: Float,
    description: String,
    min: Float = 0f,
    max: Float = 1f,
    onValue: (Float) -> Unit,
) {
    var dragged by remember(value) { mutableFloatStateOf(value) }
    val shown = dragged
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
            Text(title, style = MaterialTheme.typography.bodyMedium)
            Text("${(shown * 100).toInt()}%", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
        }
        Slider(
            value = shown,
            onValueChange = { dragged = it },
            onValueChangeFinished = { onValue(dragged) },
            valueRange = min..max,
        )
        Text(description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun FlexSwitchRow(title: String, description: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

/** The overlay needs the user to switch the service on in Android's own settings. */
@Composable
private fun IslandPermissionRow() {
    val context = LocalContext.current
    val owner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    var enabled by remember { androidx.compose.runtime.mutableStateOf(FlexIslandService.isEnabled(context)) }
    androidx.compose.runtime.LaunchedEffect(owner) {
        owner.lifecycle.repeatOnLifecycle(androidx.lifecycle.Lifecycle.State.RESUMED) {
            enabled = FlexIslandService.isEnabled(context)
        }
    }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            if (enabled) {
                "Permission on. Play a song and leave the app to see the island."
            } else {
                "Permission needed: turn on FLEX MUSIC Island under Accessibility. If it is greyed out, first open App info > menu > Allow restricted settings."
            },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (!enabled) {
            androidx.compose.material3.Button(
                onClick = {
                    runCatching {
                        context.startActivity(android.content.Intent(android.provider.Settings.ACTION_ACCESSIBILITY_SETTINGS))
                    }
                },
            ) { Text("Open Accessibility settings") }
            androidx.compose.material3.TextButton(
                onClick = {
                    runCatching {
                        context.startActivity(
                            android.content.Intent(
                                android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                android.net.Uri.fromParts("package", context.packageName, null),
                            ),
                        )
                    }
                },
            ) { Text("Open App info") }
        }
    }
}
