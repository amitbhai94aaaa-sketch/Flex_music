package com.lastwave.app.island

import androidx.compose.runtime.collectAsState
import com.lastwave.app.ui.theme.withFlexTheme
import android.accessibilityservice.AccessibilityService
import android.app.KeyguardManager
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.res.Configuration
import android.graphics.PixelFormat
import android.hardware.display.DisplayManager
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import android.view.Display
import android.view.Gravity
import android.view.MotionEvent
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.platform.ComposeView
import androidx.media3.common.Player
import com.lastwave.app.MainShellActivity
import com.lastwave.app.data.repository.ThemeRepository
import com.lastwave.app.playback.MusicPlayer
import com.lastwave.app.playback.MusicPlayerState
import com.lastwave.app.ui.common.FlexDynamicIsland
import com.lastwave.app.ui.common.IslandSize
import com.lastwave.app.ui.theme.FlexGlassConfig
import com.lastwave.app.widget.wave.WaveWidgetNavigation
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Draws the Dynamic Island over the camera while the app is in the background.
 *
 * An accessibility overlay is the only window type that sits above the status
 * bar and receives touches there. The service reads no screen content and
 * handles no events; it exists only to own this one small window.
 */
@AndroidEntryPoint
class FlexIslandService : AccessibilityService() {

    @Inject lateinit var musicPlayer: dagger.Lazy<MusicPlayer>
    @Inject lateinit var themeRepository: dagger.Lazy<ThemeRepository>

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val screenUsable = MutableStateFlow(true)

    private var playback by mutableStateOf(MusicPlayerState())
    private var expanded by mutableStateOf(false)
    private var hidden by mutableStateOf(false)
    private var cameraClearancePx by mutableStateOf(0)

    private var view: ComposeView? = null
    private var leaving by mutableStateOf(false)
    private var exitJob: kotlinx.coroutines.Job? = null
    private var owner: IslandWindowOwner? = null
    private var params: WindowManager.LayoutParams? = null
    private var windowSize = IslandSize.PILL
    private var connected = false

    private val windowManager get() = getSystemService(Context.WINDOW_SERVICE) as WindowManager

    private val screenReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) = refreshScreenState()
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        if (connected) return
        connected = true
        registerReceiver(
            screenReceiver,
            IntentFilter().apply {
                addAction(Intent.ACTION_SCREEN_ON)
                addAction(Intent.ACTION_SCREEN_OFF)
                addAction(Intent.ACTION_USER_PRESENT)
            },
        )
        refreshScreenState()
        val player = musicPlayer.get()
        themeRepository.get() // starts the appearance settings collector
        scope.launch {
            val settings = snapshotFlow { FlexGlassConfig.loaded && FlexGlassConfig.state.island }
            combine(player.stateWithoutProgress, AppForeground.visible, settings, screenUsable) { state, foreground, enabled, usable ->
                playback = state
                Visibility(
                    allowed = enabled && usable && !foreground && state.current != null,
                    playing = state.isPlaying,
                )
            }.collectLatest { visibility ->
                when {
                    !visibility.allowed -> removeIsland()
                    visibility.playing -> {
                        delay(250) // an activity restarting must not flash the island
                        showIsland()
                    }
                    // Paused: stay a while so it can be resumed from the island, then leave.
                    else -> {
                        delay(PAUSED_LINGER_MS)
                        removeIsland()
                    }
                }
            }
        }
    }

    private data class Visibility(val allowed: Boolean, val playing: Boolean)

    private fun refreshScreenState() {
        val power = getSystemService(Context.POWER_SERVICE) as PowerManager
        val keyguard = getSystemService(Context.KEYGUARD_SERVICE) as KeyguardManager
        val portrait = resources.configuration.orientation != Configuration.ORIENTATION_LANDSCAPE
        screenUsable.value = power.isInteractive && !keyguard.isKeyguardLocked && portrait
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        refreshScreenState()
    }

    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()

    /** Window position that centres the collapsed pill on the camera cutout. */
    private fun placeOnCamera(target: WindowManager.LayoutParams) {
        val display = (getSystemService(Context.DISPLAY_SERVICE) as DisplayManager)
            .getDisplay(Display.DEFAULT_DISPLAY)
        val metrics = resources.displayMetrics
        val camera = display?.cutout?.boundingRectTop?.takeIf { !it.isEmpty() }
        val pillHeight = dp(IslandSize.PILL_HEIGHT_DP)
        if (camera == null) {
            target.x = 0
            target.y = dp(4)
            cameraClearancePx = 0
            return
        }
        val offset = camera.centerX() - metrics.widthPixels / 2
        // A corner camera cannot hold a centred island, so stay in the middle then.
        target.x = if (kotlin.math.abs(offset) < metrics.widthPixels / 4) offset else 0
        // The cutout rect usually starts at the screen edge, so its middle sits above the lens.
        // The status bar middle lines up with the lens.
        val statusId = resources.getIdentifier("status_bar_height", "dimen", "android")
        val statusBar = if (statusId > 0) resources.getDimensionPixelSize(statusId) else 0
        val lensY = maxOf(camera.centerY(), statusBar / 2)
        target.y = (lensY - pillHeight / 2).coerceAtLeast(0)
        cameraClearancePx = (camera.bottom - target.y).coerceAtLeast(0)
    }

    private fun sizeFor(size: IslandSize, target: WindowManager.LayoutParams) {
        val screen = resources.displayMetrics.widthPixels
        when (size) {
            IslandSize.HANDLE -> {
                target.width = dp(IslandSize.HANDLE_WIDTH_DP)
                target.height = dp(IslandSize.PILL_HEIGHT_DP)
            }
            IslandSize.PILL -> {
                target.width = dp(IslandSize.PILL_WIDTH_DP)
                target.height = dp(IslandSize.PILL_HEIGHT_DP)
            }
            IslandSize.CARD -> {
                target.width = minOf(screen - dp(20), dp(IslandSize.CARD_MAX_WIDTH_DP))
                target.height = dp(IslandSize.CARD_HEIGHT_DP) + cameraClearancePx
            }
        }
    }

    private fun resize(size: IslandSize) {
        windowSize = size
        val current = view ?: return
        val layout = params ?: return
        sizeFor(size, layout)
        runCatching { windowManager.updateViewLayout(current, layout) }
    }

    private fun updateExpanded(value: Boolean) {
        // Grow the window before the animation; it shrinks again once collapse has finished.
        if (value) resize(IslandSize.CARD)
        expanded = value
    }

    private fun updateHidden(value: Boolean) {
        hidden = value
        if (value) expanded = false
        resize(if (value) IslandSize.HANDLE else IslandSize.PILL)
    }

    private fun showIsland() {
        exitJob?.cancel()
        leaving = false
        if (view != null) return
        val layout = WindowManager.LayoutParams(
            0,
            0,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
                WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH or
                WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED,
            PixelFormat.TRANSLUCENT,
        )
        layout.gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            layout.fitInsetsTypes = 0
            layout.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
        } else {
            layout.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
        }
        // The system animates a resized overlay window, which made the pill jump sideways on collapse.
        if (Build.VERSION.SDK_INT >= 34) layout.setCanPlayMoveAnimation(false)
        runCatching {
            val flags = WindowManager.LayoutParams::class.java.getField("privateFlags")
            flags.setInt(layout, flags.getInt(layout) or 0x40) // PRIVATE_FLAG_NO_MOVE_ANIMATION
        }
        layout.windowAnimations = 0
        placeOnCamera(layout)
        expanded = false
        windowSize = if (hidden) IslandSize.HANDLE else IslandSize.PILL
        sizeFor(windowSize, layout)

        val compose = ComposeView(this)
        val windowOwner = IslandWindowOwner().also { it.attach(compose) }
        compose.setOnTouchListener { _, event ->
            if (event.action == MotionEvent.ACTION_OUTSIDE && expanded) updateExpanded(false)
            false
        }
        compose.setContent { IslandContent() }
        runCatching { windowManager.addView(compose, layout) }
            .onSuccess {
                view = compose
                owner = windowOwner
                params = layout
            }
            .onFailure {
                windowOwner.destroy()
                android.util.Log.w("FlexIsland", "Could not add the island window", it)
            }
    }

    @androidx.compose.runtime.Composable
    private fun IslandContent() {
        val appTheme by themeRepository.get().uiState.collectAsState()
        val accent = appTheme.darkColorScheme.withFlexTheme(FlexGlassConfig.state.theme, true).primary
        val track = playback.current ?: return
        val player = musicPlayer.get()
        MaterialTheme(colorScheme = darkColorScheme(primary = accent)) {
            FlexDynamicIsland(
                title = track.title,
                artist = track.artist,
                artworkUrl = track.artworkUrl,
                isPlaying = playback.isPlaying,
                shuffleOn = playback.shuffleEnabled,
                repeatOn = playback.repeatMode != Player.REPEAT_MODE_OFF,
                repeatOne = playback.repeatMode == Player.REPEAT_MODE_ONE,
                progressState = player.progressState,
                expanded = expanded,
                hidden = hidden,
                cameraClearancePx = cameraClearancePx,
                onExpandedChange = ::updateExpanded,
                onHiddenChange = ::updateHidden,
                onCollapsed = { if (!expanded && !hidden) resize(IslandSize.PILL) },
                onToggle = { player.togglePlayPause() },
                onPrevious = { player.previous() },
                onNext = { player.next() },
                onShuffle = { player.toggleShuffle() },
                onRepeat = { player.cycleRepeatMode() },
                onSeek = { player.seekTo(it) },
                onOpenPlayer = ::openPlayer,
                leaving = leaving,
                appGlass = appTheme.liquidGlass,
                onGone = { view?.post { if (leaving) destroyIsland() } },
            )
        }
    }

    private fun openPlayer() {
        updateExpanded(false)
        runCatching {
            startActivity(
                Intent(this, MainShellActivity::class.java)
                    .setAction(WaveWidgetNavigation.ACTION_OPEN_NOW_PLAYING)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP),
            )
        }
    }

    /** Plays the slide-into-camera animation, then removes the window. */
    private fun removeIsland() {
        if (view == null) return
        if (hidden || !screenUsable.value) {
            destroyIsland()
            return
        }
        expanded = false
        leaving = true
        exitJob?.cancel()
        exitJob = scope.launch {
            delay(600) // fallback if the animation never finishes
            destroyIsland()
        }
    }

    private fun destroyIsland() {
        exitJob?.cancel()
        leaving = false
        val current = view ?: return
        view = null
        params = null
        expanded = false
        runCatching { windowManager.removeViewImmediate(current) }
        current.disposeComposition()
        owner?.destroy()
        owner = null
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) = Unit

    override fun onInterrupt() = Unit

    override fun onDestroy() {
        destroyIsland()
        scope.cancel()
        if (connected) runCatching { unregisterReceiver(screenReceiver) }
        connected = false
        super.onDestroy()
    }

    companion object {
        private const val PAUSED_LINGER_MS = 30_000L

        fun isEnabled(context: Context): Boolean {
            val wanted = ComponentName(context, FlexIslandService::class.java)
            val enabled = Settings.Secure.getString(context.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES)
            return enabled.orEmpty().split(':').any { ComponentName.unflattenFromString(it) == wanted }
        }
    }
}
