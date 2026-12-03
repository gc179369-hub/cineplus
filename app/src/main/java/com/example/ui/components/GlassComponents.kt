package com.example.ui.components

import android.os.Build
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.data.model.MediaItem
import com.example.data.model.WatchHistoryItem
import com.example.data.remote.CatalogRepository
import com.example.ui.theme.CrimsonDeep
import com.example.ui.theme.CrimsonGlow
import com.example.ui.theme.CrimsonPrimary
import com.example.ui.theme.GlassBorder
import com.example.ui.theme.GlassBorderHighlight
import com.example.ui.theme.GlassFillLight
import com.example.ui.theme.GlassFillSubtle
import com.example.ui.theme.GlassStrongBottom
import com.example.ui.theme.GlassStrongTop
import com.example.ui.theme.GoldStar
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.ObsidianCard
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextSecondary
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlin.math.abs

private val AppleFluidEasing = CubicBezierEasing(0.2f, 0.72f, 0.2f, 1f)

@Composable
fun CrimsonGlowBackground(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    val infiniteTransition = rememberInfiniteTransition(label = "crimsonAura")
    val glowAlpha by infiniteTransition.animateFloat(
        initialValue = 0.16f,
        targetValue = 0.26f,
        animationSpec = infiniteRepeatable(
            animation = tween(4600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "glowAlpha",
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(ObsidianBg)
            .drawBehind {
                // Primary crimson aura (top-left)
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            CrimsonPrimary.copy(alpha = glowAlpha),
                            CrimsonDeep.copy(alpha = 0.10f),
                            Color.Transparent,
                        ),
                        center = Offset(size.width * 0.16f, size.height * 0.04f),
                        radius = size.maxDimension * 0.66f,
                    )
                )
                // Secondary atmospheric indigo depth aura (top-right, matching site index.css)
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color(0xFF6366F1).copy(alpha = 0.12f),
                            Color(0xFF4338CA).copy(alpha = 0.05f),
                            Color.Transparent,
                        ),
                        center = Offset(size.width * 1.02f, size.height * 0.10f),
                        radius = size.maxDimension * 0.50f,
                    )
                )
                // Subtle bottom-right crimson vignette
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            CrimsonDeep.copy(alpha = 0.12f),
                            Color.Transparent,
                        ),
                        center = Offset(size.width * 0.88f, size.height * 0.88f),
                        radius = size.maxDimension * 0.48f,
                    )
                )
            },
        content = content,
    )
}

@Composable
fun GlassContainer(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(24.dp),
    strong: Boolean = false,
    redAccent: Boolean = false,
    content: @Composable BoxScope.() -> Unit,
) {
    val brush = when {
        redAccent -> Brush.linearGradient(
            listOf(
                CrimsonPrimary.copy(alpha = 0.36f),
                Color(0xFF280B10).copy(alpha = 0.78f),
                CrimsonDeep.copy(alpha = 0.18f),
            )
        )
        strong -> Brush.linearGradient(listOf(GlassStrongTop, GlassStrongBottom))
        else -> Brush.linearGradient(listOf(GlassFillLight, GlassFillSubtle))
    }
    val borderColor = if (redAccent) {
        CrimsonGlow.copy(alpha = 0.48f)
    } else if (strong) {
        GlassBorder
    } else {
        GlassBorderHighlight
    }
    Box(
        modifier = modifier
            .shadow(
                elevation = if (strong) 22.dp else 12.dp,
                shape = shape,
                ambientColor = if (redAccent) CrimsonPrimary.copy(alpha = 0.40f) else Color.Black,
                spotColor = if (redAccent) CrimsonPrimary.copy(alpha = 0.40f) else Color.Black,
            )
            .clip(shape)
            .background(brush)
            .drawWithContent {
                drawContent()
                // Specular top-edge inner glass gleam (inset 0 1px 0 rgba(255,255,255,0.22))
                drawLine(
                    brush = Brush.horizontalGradient(
                        colors = listOf(
                            Color.Transparent,
                            Color.White.copy(alpha = if (redAccent) 0.32f else 0.24f),
                            Color.Transparent,
                        )
                    ),
                    start = Offset(size.width * 0.08f, 1.dp.toPx()),
                    end = Offset(size.width * 0.92f, 1.dp.toPx()),
                    strokeWidth = 1.dp.toPx(),
                )
            }
            .border(1.dp, borderColor, shape),
        content = content,
    )
}

@Composable
fun GlassPillButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    contentPadding: PaddingValues = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
    content: @Composable () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.94f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium,
        ),
        label = "pillScale",
    )

    val bgBrush = if (selected) {
        Brush.linearGradient(listOf(CrimsonPrimary, Color(0xFFB91C1C)))
    } else {
        Brush.linearGradient(
            listOf(
                Color.White.copy(alpha = 0.20f),
                Color.White.copy(alpha = 0.065f),
            )
        )
    }
    val border = if (selected) CrimsonGlow.copy(alpha = 0.72f) else GlassBorderHighlight

    Box(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .shadow(
                elevation = if (selected) 14.dp else 6.dp,
                shape = CircleShape,
                ambientColor = if (selected) CrimsonPrimary.copy(alpha = 0.55f) else Color.Black,
                spotColor = if (selected) CrimsonPrimary.copy(alpha = 0.55f) else Color.Black,
            )
            .clip(CircleShape)
            .background(bgBrush)
            .drawWithContent {
                drawContent()
                drawLine(
                    brush = Brush.horizontalGradient(
                        colors = listOf(
                            Color.Transparent,
                            Color.White.copy(alpha = 0.34f),
                            Color.Transparent,
                        )
                    ),
                    start = Offset(size.width * 0.16f, 1.dp.toPx()),
                    end = Offset(size.width * 0.84f, 1.dp.toPx()),
                    strokeWidth = 1.dp.toPx(),
                )
            }
            .border(1.dp, border, CircleShape)
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(color = Color.White),
                onClick = onClick,
            )
            .padding(contentPadding),
        contentAlignment = Alignment.Center,
    ) {
        content()
    }
}

@Composable
fun PlayerGlassOrbButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 48.dp,
    isMain: Boolean = false,
    content: @Composable BoxScope.() -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.91f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium,
        ),
        label = "orbScale",
    )

    val bgBrush = if (isMain) {
        Brush.linearGradient(
            listOf(
                CrimsonPrimary.copy(alpha = 0.78f),
                CrimsonDeep.copy(alpha = 0.52f),
                Color.White.copy(alpha = 0.16f),
            )
        )
    } else {
        Brush.linearGradient(
            listOf(
                Color.White.copy(alpha = 0.24f),
                Color.White.copy(alpha = 0.08f),
            )
        )
    }

    val border = if (isMain) {
        CrimsonGlow.copy(alpha = 0.65f)
    } else {
        Color.White.copy(alpha = 0.28f)
    }

    Box(
        modifier = modifier
            .size(size)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .shadow(
                elevation = if (isMain) 20.dp else 10.dp,
                shape = CircleShape,
                ambientColor = if (isMain) CrimsonPrimary.copy(alpha = 0.65f) else Color.Black,
                spotColor = if (isMain) CrimsonPrimary.copy(alpha = 0.65f) else Color.Black,
            )
            .clip(CircleShape)
            .background(bgBrush)
            .drawWithContent {
                drawContent()
                drawLine(
                    brush = Brush.horizontalGradient(
                        colors = listOf(
                            Color.Transparent,
                            Color.White.copy(alpha = 0.42f),
                            Color.Transparent,
                        )
                    ),
                    start = Offset(this.size.width * 0.2f, 1.dp.toPx()),
                    end = Offset(this.size.width * 0.8f, 1.dp.toPx()),
                    strokeWidth = 1.dp.toPx(),
                )
            }
            .border(if (isMain) 1.5.dp else 1.dp, border, CircleShape)
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(color = Color.White),
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
        content = content,
    )
}

@Composable
fun CinePlusLogo(
    modifier: Modifier = Modifier,
    compact: Boolean = false,
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(if (compact) 30.dp else 36.dp)
                .shadow(
                    elevation = 10.dp,
                    shape = RoundedCornerShape(10.dp),
                    ambientColor = CrimsonPrimary.copy(alpha = 0.5f),
                    spotColor = CrimsonPrimary.copy(alpha = 0.5f),
                )
                .clip(RoundedCornerShape(10.dp))
                .background(
                    Brush.linearGradient(
                        listOf(CrimsonPrimary, CrimsonDeep)
                    )
                )
                .border(1.dp, Color.White.copy(alpha = 0.30f), RoundedCornerShape(10.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Filled.PlayArrow,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(if (compact) 20.dp else 24.dp),
            )
        }
        Spacer(Modifier.width(10.dp))
        Text(
            text = "CINE",
            style = MaterialTheme.typography.titleLarge.copy(
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 1.5.sp,
                fontSize = if (compact) 17.sp else 21.sp,
            ),
            color = Color.White,
        )
        Text(
            text = " PLUS+",
            style = MaterialTheme.typography.titleLarge.copy(
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 1.sp,
                fontSize = if (compact) 17.sp else 21.sp,
            ),
            color = CrimsonPrimary,
        )
    }
}

/**
 * Replicates the original website `.scroll-reveal` + `useScrollReveal` motion blur effect:
 * Triggers as each element scrolls into the viewport (from below or above), animating
 * opacity (0 -> 1), vertical slide (±24.dp -> 0), subtle scale (0.95 -> 1.0), and
 * optical motion blur (9.dp -> 0.dp) with Apple fluid easing (0.2, 0.72, 0.2, 1).
 * Automatically detaches RenderEffect blur once settled to keep scrolling 100% GPU-safe.
 */
@Composable
fun StaggeredReveal(
    delayMillis: Int = 0,
    modifier: Modifier = Modifier,
    retriggerOnExit: Boolean = true,
    blurAmount: Dp = 9.dp,
    content: @Composable () -> Unit,
) {
    val view = LocalView.current
    val density = LocalDensity.current

    var inViewport by remember { mutableStateOf(false) }
    var enterFromTop by remember { mutableStateOf(false) }

    val progress by animateFloatAsState(
        targetValue = if (inViewport) 1f else 0f,
        animationSpec = if (inViewport) {
            tween(
                durationMillis = 560,
                delayMillis = delayMillis.coerceIn(0, 180),
                easing = AppleFluidEasing,
            )
        } else {
            tween(durationMillis = 120)
        },
        label = "scrollRevealProgress",
    )

    val slidePx = with(density) { 24.dp.toPx() }
    val blurDp = ((1f - progress) * blurAmount.value).coerceAtLeast(0f).dp
    val activeBlur = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && blurDp > 0.45.dp && progress < 0.96f) {
        Modifier.blur(blurDp)
    } else {
        Modifier
    }

    Box(
        modifier = modifier
            .onGloballyPositioned { coords ->
                if (!coords.isAttached) return@onGloballyPositioned
                val viewportH = (view.height.takeIf { it > 0 } ?: view.rootView.height).toFloat()
                if (viewportH <= 0f) {
                    if (!inViewport) inViewport = true
                    return@onGloballyPositioned
                }
                val bounds = coords.boundsInWindow()
                val visibleNow = bounds.top < viewportH * 0.96f && bounds.bottom > viewportH * 0.04f
                val farAbove = bounds.bottom < -viewportH * 0.05f
                val farBelow = bounds.top > viewportH * 1.05f

                if (!inViewport && visibleNow) {
                    enterFromTop = bounds.top < viewportH * 0.22f
                    inViewport = true
                } else if (inViewport && retriggerOnExit && (farAbove || farBelow)) {
                    inViewport = false
                    enterFromTop = farAbove
                }
            }
            .graphicsLayer {
                alpha = progress.coerceIn(0f, 1f)
                val factor = (1f - progress).coerceIn(0f, 1f)
                translationY = factor * slidePx * (if (enterFromTop) -1f else 1f)
                val s = 0.95f + (0.05f * progress)
                scaleX = s
                scaleY = s
            }
            .then(activeBlur),
    ) {
        content()
    }
}

@Composable
fun rememberScrollMotionBlur(gridState: LazyGridState): State<Dp> {
    val targetBlur = remember { mutableFloatStateOf(0f) }
    var prevIndex by remember { mutableIntStateOf(gridState.firstVisibleItemIndex) }
    var prevOffset by remember { mutableIntStateOf(gridState.firstVisibleItemScrollOffset) }

    LaunchedEffect(gridState) {
        snapshotFlow {
            gridState.isScrollInProgress to (gridState.firstVisibleItemIndex to gridState.firstVisibleItemScrollOffset)
        }.collectLatest { (scrolling, pos) ->
            val (idx, off) = pos
            val deltaPx = if (idx == prevIndex) {
                abs(off - prevOffset)
            } else {
                120
            }
            prevIndex = idx
            prevOffset = off
            if (scrolling && deltaPx > 14) {
                targetBlur.floatValue = ((deltaPx - 14) / 65f).coerceIn(0.4f, 2.6f)
                delay(90L)
                targetBlur.floatValue = 0f
            } else {
                targetBlur.floatValue = 0f
            }
        }
    }

    return animateDpAsState(
        targetValue = targetBlur.floatValue.dp,
        animationSpec = tween(durationMillis = 150, easing = FastOutSlowInEasing),
        label = "gridMotionBlur",
    )
}

@Composable
fun rememberScrollMotionBlur(scrollState: ScrollState): State<Dp> {
    val targetBlur = remember { mutableFloatStateOf(0f) }
    var prevValue by remember { mutableIntStateOf(scrollState.value) }

    LaunchedEffect(scrollState) {
        snapshotFlow { scrollState.isScrollInProgress to scrollState.value }
            .collectLatest { (scrolling, value) ->
                val deltaPx = abs(value - prevValue)
                prevValue = value
                if (scrolling && deltaPx > 14) {
                    targetBlur.floatValue = ((deltaPx - 14) / 65f).coerceIn(0.4f, 2.4f)
                    delay(90L)
                    targetBlur.floatValue = 0f
                } else {
                    targetBlur.floatValue = 0f
                }
            }
    }

    return animateDpAsState(
        targetValue = targetBlur.floatValue.dp,
        animationSpec = tween(durationMillis = 150, easing = FastOutSlowInEasing),
        label = "columnMotionBlur",
    )
}

fun Modifier.scrollMotionBlur(blurRadius: Dp): Modifier =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && blurRadius > 0.35.dp) {
        this.blur(blurRadius)
    } else {
        this
    }

@Composable
fun MediaPosterCard(
    item: MediaItem,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    width: Dp? = 142.dp,
) {
    val staggerDelay = (abs(item.id) % 5) * 32
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.94f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow,
        ),
        label = "posterScale",
    )

    val baseModifier = if (width != null) modifier.width(width) else modifier.fillMaxWidth()

    StaggeredReveal(delayMillis = staggerDelay, modifier = baseModifier) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                }
                .testTag("media_card_${item.mediaType}_${item.id}")
                .clickable(
                    interactionSource = interactionSource,
                    indication = ripple(color = CrimsonPrimary),
                    onClick = onClick,
                ),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(2f / 3f)
                    .shadow(
                        elevation = 14.dp,
                        shape = RoundedCornerShape(14.dp),
                        ambientColor = CrimsonPrimary.copy(alpha = 0.28f),
                        spotColor = CrimsonPrimary.copy(alpha = 0.30f),
                    )
                    .clip(RoundedCornerShape(14.dp))
                    .background(ObsidianCard)
                    .border(1.dp, GlassBorder, RoundedCornerShape(14.dp)),
            ) {
                AsyncImage(
                    model = CatalogRepository.imageUrl(item.posterPath, "w500"),
                    contentDescription = item.displayTitle,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    Color.White.copy(alpha = 0.08f),
                                    Color.Transparent,
                                    Color.Transparent,
                                    Color.Black.copy(alpha = 0.78f),
                                )
                            )
                        )
                )
                // Rating glass pill
                Surface(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(8.dp),
                    shape = CircleShape,
                    color = Color.Black.copy(alpha = 0.65f),
                    border = BorderStroke(1.dp, GlassBorderHighlight),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Star,
                            contentDescription = null,
                            tint = GoldStar,
                            modifier = Modifier.size(11.dp),
                        )
                        Text(
                            text = String.format("%.1f", item.voteAverage),
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = GoldStar,
                        )
                    }
                }
                // Subtle bottom media badge
                Surface(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(8.dp),
                    shape = CircleShape,
                    color = Color.Black.copy(alpha = 0.58f),
                    border = BorderStroke(1.dp, GlassBorderHighlight),
                ) {
                    Icon(
                        imageVector = Icons.Filled.PlayCircle,
                        contentDescription = null,
                        tint = Color.White.copy(alpha = 0.92f),
                        modifier = Modifier
                            .padding(4.dp)
                            .size(18.dp),
                    )
                }
            }
            Spacer(Modifier.height(7.dp))
            Text(
                text = item.displayTitle,
                style = MaterialTheme.typography.labelLarge,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (item.releaseYear.isNotEmpty()) {
                Text(
                    text = item.releaseYear,
                    style = MaterialTheme.typography.labelSmall,
                    color = TextMuted,
                )
            }
        }
    }
}

@Composable
fun ContinueWatchingCard(
    item: WatchHistoryItem,
    onClick: () -> Unit,
    onRemove: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.96f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
        label = "continueScale",
    )
    val progressFraction = (item.percentage / 100.0).toFloat().coerceIn(0.02f, 1f)

    StaggeredReveal(delayMillis = 40, modifier = modifier.width(268.dp)) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                }
                .shadow(
                    elevation = 16.dp,
                    shape = RoundedCornerShape(16.dp),
                    ambientColor = CrimsonPrimary.copy(alpha = 0.28f),
                    spotColor = CrimsonPrimary.copy(alpha = 0.28f),
                )
                .clip(RoundedCornerShape(16.dp))
                .background(ObsidianCard)
                .border(1.dp, GlassBorderHighlight, RoundedCornerShape(16.dp))
                .testTag("continue_card_${item.id}")
                .clickable(
                    interactionSource = interactionSource,
                    indication = ripple(color = CrimsonPrimary),
                    onClick = onClick,
                ),
        ) {
            AsyncImage(
                model = CatalogRepository.imageUrl(item.backdropPath ?: item.posterPath, "w500"),
                contentDescription = item.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color.Black.copy(alpha = 0.2f),
                                Color.Black.copy(alpha = 0.35f),
                                Color.Black.copy(alpha = 0.94f),
                            )
                        )
                    )
            )
            // Remove button
            IconButton(
                onClick = onRemove,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(4.dp)
                    .size(48.dp)
                    .testTag("remove_history_${item.id}"),
            ) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.65f))
                        .border(1.dp, GlassBorderHighlight, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = "Remover do histórico",
                        tint = Color.White,
                        modifier = Modifier.size(14.dp),
                    )
                }
            }
            // Center Liquid Glass play ring
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(46.dp)
                    .shadow(14.dp, CircleShape, ambientColor = CrimsonPrimary, spotColor = CrimsonPrimary)
                    .clip(CircleShape)
                    .background(
                        Brush.linearGradient(
                            listOf(CrimsonPrimary.copy(alpha = 0.92f), CrimsonDeep.copy(alpha = 0.85f))
                        )
                    )
                    .border(1.5.dp, Color.White.copy(alpha = 0.4f), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Filled.PlayArrow,
                    contentDescription = "Continuar assistindo",
                    tint = Color.White,
                    modifier = Modifier.size(25.dp),
                )
            }
            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
            ) {
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.titleMedium.copy(fontSize = 14.sp),
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                val epTag = if (item.type == "tv" && item.seasonNumber != null && item.episodeNumber != null) {
                    "T${item.seasonNumber}:E${item.episodeNumber} · "
                } else {
                    ""
                }
                Text(
                    text = "$epTag${formatSeconds(item.progress)} de ${formatSeconds(item.duration)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary,
                    maxLines = 1,
                )
            }
            // Red progress bar at bottom
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(3.5.dp)
                    .background(Color.White.copy(alpha = 0.22f)),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(progressFraction)
                        .height(3.5.dp)
                        .background(CrimsonPrimary),
                )
            }
        }
    }
}

fun formatSeconds(seconds: Double): String {
    val total = seconds.toLong().coerceAtLeast(0L)
    val hrs = total / 3600
    val mins = (total % 3600) / 60
    val secs = total % 60
    return if (hrs > 0) {
        String.format("%d:%02d:%02d", hrs, mins, secs)
    } else {
        String.format("%02d:%02d", mins, secs)
    }
}
