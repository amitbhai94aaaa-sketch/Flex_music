package com.lastwave.app.ui.common

import androidx.compose.ui.graphics.lerp
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import kotlinx.coroutines.launch
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.lerp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import coil.compose.AsyncImage
import com.lastwave.app.playback.PlaybackProgressState
import com.lastwave.app.ui.theme.FlexGlassConfig
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.StateFlow

/** Window sizes shared between the composable and the overlay window that hosts it. */
enum class IslandSize {
    HANDLE,
    PILL,
    CARD,
    ;

    companion object {
        const val HANDLE_WIDTH_DP = 80
        const val PILL_WIDTH_DP = 156
        const val PILL_HEIGHT_DP = 34
        const val CARD_MAX_WIDTH_DP = 400
        const val CARD_HEIGHT_DP = 164
    }
}

private val CollapsedWidth = IslandSize.PILL_WIDTH_DP.dp
private val CollapsedHeight = IslandSize.PILL_HEIGHT_DP.dp

/** Full open takes about 0.41 s, matching the stopwatch reference recording. */
private const val OPEN_MS = 410
private const val CLOSE_MS = 320
private val OpenEasing = CubicBezierEasing(0.22f, 1f, 0.28f, 1.04f)
private val CloseEasing = CubicBezierEasing(0.3f, 0f, 0.15f, 1f)
private const val AUTO_CLOSE_MS = 6_000L

/**
 * The playback island, hosted by FlexIslandService over the camera.
 *
 * The open/close animation is read only in the layout and draw phases, so no
 * composable recomposes per frame. The expanded content is measured once at
 * its final size and revealed by the growing clip. A sideways swipe hides the
 * island; a sideways swipe on the same spot brings it back.
 */
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun FlexDynamicIsland(
    title: String,
    artist: String,
    artworkUrl: String?,
    isPlaying: Boolean,
    shuffleOn: Boolean,
    repeatOn: Boolean,
    repeatOne: Boolean,
    progressState: StateFlow<PlaybackProgressState>,
    expanded: Boolean,
    hidden: Boolean,
    cameraClearancePx: Int,
    onExpandedChange: (Boolean) -> Unit,
    onHiddenChange: (Boolean) -> Unit,
    onCollapsed: () -> Unit,
    onToggle: () -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onShuffle: () -> Unit,
    onRepeat: () -> Unit,
    onSeek: (Long) -> Unit,
    onOpenPlayer: () -> Unit,
    leaving: Boolean = false,
    appGlass: Boolean = true,
    onGone: () -> Unit = {},
) {
    val latestExpandedChange by rememberUpdatedState(onExpandedChange)
    val latestHiddenChange by rememberUpdatedState(onHiddenChange)
    val latestExpanded by rememberUpdatedState(expanded)

    if (hidden) {
        // Invisible strip over the camera; swipe it sideways to bring the island back.
        Box(
            Modifier.fillMaxSize().pointerInput(Unit) {
                var x = 0f
                val threshold = 20.dp.toPx()
                detectDragGestures(
                    onDragStart = { x = 0f },
                    onDrag = { change, amount ->
                        change.consume()
                        x += amount.x
                    },
                    onDragEnd = { if (kotlin.math.abs(x) > threshold) latestHiddenChange(false) },
                )
            },
        )
        return
    }

    // Bumped on every control press so the auto-close timer restarts.
    var interaction by remember { mutableIntStateOf(0) }
    val progress = remember { Animatable(if (expanded) 1f else 0f) }
    val slide = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    val showExpanded by remember { derivedStateOf { latestExpanded || progress.value > 0.01f } }
    val showCollapsed by remember { derivedStateOf { !latestExpanded || progress.value < 0.99f } }

    // 0 = tucked inside the camera, 1 = the full island.
    val presence = remember { Animatable(0f) }
    LaunchedEffect(leaving) {
        presence.animateTo(if (leaving) 0f else 1f, tween(if (leaving) 320 else 480, easing = OpenEasing))
        if (leaving) onGone()
    }

    LaunchedEffect(expanded) {
        val base = if (expanded) OPEN_MS else CLOSE_MS
        progress.animateTo(
            if (expanded) 1f else 0f,
            tween((base / FlexGlassConfig.motion).toInt(), easing = if (expanded) OpenEasing else CloseEasing),
        )
        if (!expanded) onCollapsed()
    }
    LaunchedEffect(expanded, interaction) {
        if (expanded) {
            delay(AUTO_CLOSE_MS)
            latestExpandedChange(false)
        }
    }

    val density = LocalDensity.current
    // In the card, content starts below the camera instead of underneath it.
    val topPadding = maxOf(14.dp, with(density) { cameraClearancePx.toDp() } + 2.dp)
    val expandedHeight = IslandSize.CARD_HEIGHT_DP.dp + with(density) { cameraClearancePx.toDp() }

    val glass = appGlass && FlexGlassConfig.state.islandGlass
    val shape = remember(progress) { RoundedCornerShape(CornerAnimated(progress)) }
    // Other apps' pixels cannot be sampled, so outside the app "glass" is a
    // translucent gradient with a bright rim rather than a live blur.
    // The same sliders as in-app glass. Reading them here redraws the island as they change.
    val opacity = FlexGlassConfig.opacity
    val highlight = FlexGlassConfig.highlight
    val lens = FlexGlassConfig.refraction.coerceIn(0f, 2.5f)
    val frost = (0.07f * FlexGlassConfig.blur).coerceIn(0f, 0.3f)
    val raised = FlexGlassConfig.depth
    fun tint(color: Long, alpha: Float) =
        lerp(Color(color), Color.White, frost).copy(alpha = (alpha * opacity).coerceIn(0.08f, 0.96f))
    val fill = if (glass) {
        Brush.verticalGradient(listOf(tint(0xFF504058, 0.65f), tint(0xFF24202E, 0.55f), tint(0xFF463C54, 0.60f)))
    } else {
        Brush.verticalGradient(listOf(Color.Black, Color.Black))
    }
    fun shine(alpha: Float) = Color.White.copy(alpha = (alpha * highlight).coerceIn(0f, 0.95f))

    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        val expandedWidth = minOf(screenWidthDp() - 20.dp, IslandSize.CARD_MAX_WIDTH_DP.dp)
        Box(
            Modifier
                .layout { measurable, _ ->
                    val p = progress.value
                    val out = presence.value.coerceIn(0f, 1f)
                    val fullW = lerp(CollapsedWidth.toPx(), expandedWidth.toPx(), p)
                    val fullH = lerp(CollapsedHeight.toPx(), expandedHeight.toPx(), p)
                    val dot = CollapsedHeight.toPx()
                    val w = lerp(dot, fullW, out).toInt()
                    val h = lerp(dot, fullH, out).toInt()
                    val placeable = measurable.measure(Constraints.fixed(w, h))
                    layout(w, h) { placeable.place(0, 0) }
                }
                .graphicsLayer {
                    translationX = slide.value
                    alpha = (presence.value * 3f).coerceIn(0f, 1f)
                }
                .clip(shape)
                .background(fill)
                .then(if (glass) Modifier
                    // Lens edge: refraction sets its width, highlight its brightness.
                    .border((7f * lens).dp, shine(0.07f), shape)
                    .border((3f * lens).dp, shine(0.10f), shape)
                    .border(
                        if (raised) 1.6.dp else 1.dp,
                        Brush.verticalGradient(listOf(shine(if (raised) 0.85f else 0.55f), shine(0.15f), shine(if (raised) 0.30f else 0.55f))),
                        shape,
                    ) else Modifier)
                .pointerInput(Unit) {
                    var x = 0f
                    var y = 0f
                    val threshold = 24.dp.toPx()
                    detectDragGestures(
                        onDragStart = { x = 0f; y = 0f },
                        onDrag = { change, amount ->
                            change.consume()
                            x += amount.x
                            y += amount.y
                            if (kotlin.math.abs(x) > kotlin.math.abs(y)) scope.launch { slide.snapTo(x) }
                        },
                        onDragEnd = {
                            val sideways = kotlin.math.abs(x) > kotlin.math.abs(y)
                            scope.launch {
                                if (sideways && kotlin.math.abs(x) > threshold * 2) {
                                    launch { slide.animateTo(0f, tween(260)) }
                                    presence.animateTo(0f, tween(260))
                                    latestHiddenChange(true)
                                } else {
                                    slide.animateTo(0f, tween(180))
                                    if (!sideways && y > threshold) latestExpandedChange(true)
                                    if (!sideways && y < -threshold) latestExpandedChange(false)
                                }
                            }
                        },
                        onDragCancel = { scope.launch { slide.animateTo(0f, tween(180)) } },
                    )
                }
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                ) { if (latestExpanded) interaction++ else latestExpandedChange(true) },
        ) {
            if (showCollapsed) {
                Row(
                    Modifier
                        .align(Alignment.TopCenter)
                        .requiredSize(CollapsedWidth, CollapsedHeight)
                        .graphicsLayer { alpha = (1f - progress.value * 3f).coerceIn(0f, 1f) }
                        .padding(horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IslandArtwork(artworkUrl, Modifier.size(24.dp).clip(RoundedCornerShape(7.dp)))
                    Spacer(Modifier.weight(1f))
                    EqualizerBars(isPlaying)
                    Spacer(Modifier.width(4.dp))
                }
            }
            if (showExpanded) {
                Column(
                    Modifier
                        .align(Alignment.TopCenter)
                        .requiredSize(expandedWidth, expandedHeight)
                        .graphicsLayer {
                            val p = progress.value.coerceIn(0f, 1f)
                            alpha = ((p - 0.3f) / 0.7f).coerceIn(0f, 1f)
                            val s = 0.9f + 0.1f * p
                            scaleX = s
                            scaleY = s
                            transformOrigin = TransformOrigin(0.5f, 0f)
                        }
                        .padding(start = 20.dp, end = 20.dp, top = topPadding, bottom = 8.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IslandArtwork(
                            artworkUrl,
                            Modifier.size(48.dp).clip(RoundedCornerShape(14.dp)).clickable { onOpenPlayer() },
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                title,
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                fontSize = 16.sp,
                                maxLines = 1,
                                modifier = if (expanded) Modifier.basicMarquee() else Modifier,
                            )
                            Text(
                                artist,
                                color = Color.White.copy(alpha = 0.65f),
                                fontSize = 13.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        IslandButton(Icons.Rounded.OpenInFull, "Open player", iconSize = 20) { onOpenPlayer() }
                    }
                    Spacer(Modifier.height(4.dp))
                    IslandSeekBar(progressState) {
                        interaction++
                        onSeek(it)
                    }
                    Spacer(Modifier.weight(1f))
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        IslandButton(Icons.Rounded.Shuffle, "Shuffle", active = shuffleOn) { interaction++; onShuffle() }
                        IslandButton(Icons.Rounded.SkipPrevious, "Previous", iconSize = 30) { interaction++; onPrevious() }
                        IslandButton(
                            if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            if (isPlaying) "Pause" else "Play",
                            iconSize = 36,
                        ) { interaction++; onToggle() }
                        IslandButton(Icons.Rounded.SkipNext, "Next", iconSize = 30) { interaction++; onNext() }
                        IslandButton(
                            if (repeatOne) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat,
                            "Repeat",
                            active = repeatOn,
                        ) { interaction++; onRepeat() }
                    }
                }
            }
        }
    }
}

/** Corner radius that follows the animation without creating a new shape per frame. */
private class CornerAnimated(
    private val progress: Animatable<Float, *>,
) : androidx.compose.foundation.shape.CornerSize {
    override fun toPx(shapeSize: Size, density: androidx.compose.ui.unit.Density): Float =
        with(density) { lerp(18.dp.toPx(), 40.dp.toPx(), progress.value.coerceIn(0f, 1f)) }
}

@Composable
private fun screenWidthDp(): androidx.compose.ui.unit.Dp = androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp.dp

/** Loaded with Coil directly: the overlay has no Activity, so no Hilt view model. */
@Composable
private fun IslandArtwork(artworkUrl: String?, modifier: Modifier) {
    Box(modifier.background(Color(0xFF3A2A55)), contentAlignment = Alignment.Center) {
        Icon(Icons.Rounded.MusicNote, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
        if (!artworkUrl.isNullOrBlank()) {
            AsyncImage(
                model = artworkUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

@Composable
private fun IslandButton(
    icon: ImageVector,
    label: String,
    iconSize: Int = 24,
    active: Boolean = false,
    onClick: () -> Unit,
) {
    Box(
        Modifier.size(44.dp).clip(CircleShape).clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            icon,
            contentDescription = label,
            tint = if (active) MaterialTheme.colorScheme.primary else Color.White,
            modifier = Modifier.size(iconSize.dp),
        )
    }
}

/** Four bars that glide slowly; only this canvas redraws, and only while playing. */
@Composable
private fun EqualizerBars(isPlaying: Boolean) {
    var time by remember { androidx.compose.runtime.mutableFloatStateOf(0f) }
    val owner = LocalLifecycleOwner.current
    LaunchedEffect(isPlaying, owner) {
        if (!isPlaying) return@LaunchedEffect
        owner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                androidx.compose.runtime.withFrameNanos { time = (it % 100_000_000_000L) / 1_000_000_000f }
            }
        }
    }
    val color = MaterialTheme.colorScheme.primary
    Canvas(Modifier.size(18.dp, 14.dp).graphicsLayer {}) {
        val bar = size.width / 7f
        repeat(4) { i ->
            val level = if (isPlaying) 0.65f + 0.35f * kotlin.math.sin(time * 4.5f + i * 1.7f) else 0.3f
            val h = size.height * level
            drawRoundRect(
                color,
                topLeft = Offset(i * bar * 2f, (size.height - h) / 2f),
                size = Size(bar, h),
                cornerRadius = CornerRadius(bar / 2f),
            )
        }
    }
}

private fun clockText(totalSeconds: Long): String =
    "%d:%02d".format(totalSeconds / 60, totalSeconds % 60)

@Composable
private fun IslandSeekBar(progressState: StateFlow<PlaybackProgressState>, onSeek: (Long) -> Unit) {
    val state = progressState.collectAsStateWithLifecycle()
    var drag by remember { mutableFloatStateOf(-1f) }
    val position by remember { derivedStateOf { state.value.positionMs / 1000L } }
    val duration by remember { derivedStateOf { state.value.durationMs / 1000L } }
    val latestSeek by rememberUpdatedState(onSeek)

    fun seek(fraction: Float) {
        val total = state.value.durationMs
        if (total > 0L) latestSeek((fraction.coerceIn(0f, 1f) * total).toLong())
    }

    Row(verticalAlignment = Alignment.CenterVertically) {
        val timeColor = Color.White.copy(alpha = 0.55f)
        Text(clockText(position), color = timeColor, fontSize = 11.sp, modifier = Modifier.widthIn(min = 32.dp))
        Canvas(
            Modifier
                .weight(1f)
                .height(24.dp)
                .padding(horizontal = 8.dp)
                .pointerInput(Unit) { detectTapGestures { seek(it.x / size.width) } }
                .pointerInput(Unit) {
                    detectDragGestures(
                        onDragStart = { drag = (it.x / size.width).coerceIn(0f, 1f) },
                        onDrag = { change, _ ->
                            change.consume()
                            drag = (change.position.x / size.width).coerceIn(0f, 1f)
                        },
                        onDragEnd = {
                            if (drag >= 0f) seek(drag)
                            drag = -1f
                        },
                        onDragCancel = { drag = -1f },
                    )
                },
        ) {
            val current = state.value
            val fraction = if (drag >= 0f) {
                drag
            } else if (current.durationMs > 0L) {
                (current.positionMs.toFloat() / current.durationMs).coerceIn(0f, 1f)
            } else {
                0f
            }
            val h = 5.dp.toPx()
            val top = (size.height - h) / 2f
            val radius = CornerRadius(h / 2f)
            drawRoundRect(Color.White.copy(alpha = 0.2f), Offset(0f, top), Size(size.width, h), radius)
            drawRoundRect(Color.White, Offset(0f, top), Size(size.width * fraction, h), radius)
        }
        Text(clockText(duration), color = timeColor, fontSize = 11.sp)
    }
}
