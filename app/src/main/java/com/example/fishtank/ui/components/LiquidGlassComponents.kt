package com.example.fishtank.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.EaseOut
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.fastCoerceIn
import androidx.compose.ui.util.fastRoundToInt
import androidx.compose.ui.util.lerp
import com.example.fishtank.R
import com.example.fishtank.ui.theme.LocalFishTankDarkTheme
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberCombinedBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.effects.vibrancy
import com.kyant.backdrop.highlight.Highlight
import com.kyant.backdrop.shadow.InnerShadow
import com.kyant.backdrop.shadow.Shadow
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sign
import kotlin.math.sin

internal val LocalLiquidBottomTabScale = staticCompositionLocalOf { { 1f } }

/**
 * Calm underwater ambient backdrop with optional animated light orbs.
 */
@Composable
fun AquaAmbientBackdrop(
    animateOrbs: Boolean = true,
    pauseAnimation: Boolean = false,
    modifier: Modifier = Modifier
) {
    val isDark = LocalFishTankDarkTheme.current
    val baseGradient = if (isDark) {
        listOf(Color(0xFF040914), Color(0xFF0A192F), Color(0xFF071222))
    } else {
        listOf(Color(0xFFCDE7FA), Color(0xFFEAF6FE), Color(0xFFD9F0FC))
    }

    val lastPhase = remember { floatArrayOf(0.65f) }
    val phase = if (animateOrbs && !pauseAnimation) {
        val infiniteTransition = rememberInfiniteTransition(label = "AquaAmbient")
        val animated by infiniteTransition.animateFloat(
            initialValue = lastPhase[0],
            targetValue = lastPhase[0] + (2.0 * PI).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 16000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "OrbPhase"
        )
        lastPhase[0] = animated % (2.0 * PI).toFloat()
        animated
    } else {
        lastPhase[0]
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(baseGradient))
    ) {
        if (animateOrbs) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height

                val orb1 = Offset(w * (0.18f + 0.10f * cos(phase)), h * (0.24f + 0.06f * sin(phase)))
                val orb2 = Offset(w * (0.84f + 0.08f * sin(phase * 0.9f)), h * (0.48f + 0.08f * cos(phase * 0.9f)))
                val orb3 = Offset(w * (0.28f + 0.14f * sin(phase + 1.4f)), h * (0.86f + 0.05f * cos(phase + 1.4f)))
                val orb4 = Offset(w * (0.74f + 0.10f * cos(phase + 2.3f)), h * (0.90f + 0.04f * sin(phase + 2.3f)))

                val colors = if (isDark) {
                    listOf(
                        Color(0xFF0099DB).copy(alpha = 0.44f),
                        Color(0xFF00D4C8).copy(alpha = 0.34f),
                        Color(0xFF3A5BFF).copy(alpha = 0.44f),
                        Color(0xFF00C2FF).copy(alpha = 0.36f)
                    )
                } else {
                    listOf(
                        Color(0xFF399CE2).copy(alpha = 0.40f),
                        Color(0xFF42D6E8).copy(alpha = 0.36f),
                        Color(0xFF5A8DEE).copy(alpha = 0.36f),
                        Color(0xFF38C9D6).copy(alpha = 0.34f)
                    )
                }

                drawCircle(
                    brush = Brush.radialGradient(listOf(colors[0], Color.Transparent), orb1, w * 0.62f),
                    radius = w * 0.62f,
                    center = orb1
                )
                drawCircle(
                    brush = Brush.radialGradient(listOf(colors[1], Color.Transparent), orb2, w * 0.56f),
                    radius = w * 0.56f,
                    center = orb2
                )
                drawCircle(
                    brush = Brush.radialGradient(listOf(colors[2], Color.Transparent), orb3, w * 0.54f),
                    radius = w * 0.54f,
                    center = orb3
                )
                drawCircle(
                    brush = Brush.radialGradient(listOf(colors[3], Color.Transparent), orb4, w * 0.50f),
                    radius = w * 0.50f,
                    center = orb4
                )
            }
        }
    }
}

/**
 * Crystal-clear Liquid Glass container for cards & pills matching the bottom bar's
 * zero/ultra-low blur optical clarity and delicate sheer veil.
 */
@Composable
fun LiquidGlassSurface(
    backdrop: Backdrop,
    shape: Shape,
    modifier: Modifier = Modifier,
    blurRadius: Dp = 0.dp,
    refractionHeight: Dp = 14.dp,
    refractionAmount: Dp = 24.dp,
    chromaticAberration: Boolean = true,
    tintOverride: Color? = null,
    content: @Composable BoxScope.() -> Unit
) {
    val isDark = LocalFishTankDarkTheme.current
    val surfaceTint = tintOverride ?: if (isDark) {
        Color(0xFF181E2A).copy(alpha = 0.34f)
    } else {
        Color.White.copy(alpha = 0.30f)
    }
    val shadowColor = if (isDark) {
        Color.Black.copy(alpha = 0.38f)
    } else {
        Color(0xFF102540).copy(alpha = 0.11f)
    }

    Box(
        modifier = modifier.drawBackdrop(
            backdrop = backdrop,
            shape = { shape },
            effects = {
                vibrancy()
                if (blurRadius > 0.dp) {
                    blur(blurRadius.toPx())
                }
                lens(
                    refractionHeight = refractionHeight.toPx(),
                    refractionAmount = refractionAmount.toPx(),
                    depthEffect = true,
                    chromaticAberration = chromaticAberration
                )
            },
            highlight = { Highlight.Default },
            shadow = {
                Shadow(
                    radius = 18.dp,
                    offset = DpOffset(0.dp, 7.dp),
                    color = shadowColor
                )
            },
            innerShadow = {
                InnerShadow(
                    radius = 5.dp,
                    alpha = if (isDark) 0.24f else 0.12f
                )
            },
            onDrawSurface = {
                drawRect(surfaceTint)
            }
        ),
        content = content
    )
}

/**
 * Tactile Liquid Glass button with spring press swell, optical lens intensification,
 * and optional translucent glass tint (matching FlClash's `LiquidGlassStyle.tinted` / clear glass).
 */
@Composable
fun LiquidGlassButton(
    backdrop: Backdrop,
    shape: Shape,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    accentTint: Color? = null,
    refractionHeight: Dp = 14.dp,
    refractionAmount: Dp = 24.dp,
    pressScale: Float = 1.06f,
    content: @Composable BoxScope.() -> Unit
) {
    val isDark = LocalFishTankDarkTheme.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    val pressProgress by animateFloatAsState(
        targetValue = if (isPressed) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.58f, stiffness = 420f),
        label = "GlassButtonPress"
    )

    val baseTint = accentTint ?: if (isDark) {
        Color(0xFF181E2A).copy(alpha = 0.34f)
    } else {
        Color.White.copy(alpha = 0.32f)
    }
    val shadowColor = if (isDark) {
        Color.Black.copy(alpha = 0.40f)
    } else {
        Color(0xFF102540).copy(alpha = 0.13f)
    }

    Box(
        modifier = modifier
            .drawBackdrop(
                backdrop = backdrop,
                shape = { shape },
                effects = {
                    vibrancy()
                    lens(
                        refractionHeight = (refractionHeight.value + 5f * pressProgress).dp.toPx(),
                        refractionAmount = (refractionAmount.value + 12f * pressProgress).dp.toPx(),
                        depthEffect = true,
                        chromaticAberration = true
                    )
                },
                highlight = {
                    Highlight.Default.copy(alpha = 0.78f + 0.22f * pressProgress)
                },
                shadow = {
                    Shadow(
                        radius = (16f + 8f * pressProgress).dp,
                        offset = DpOffset(0.dp, (6f + 3f * pressProgress).dp),
                        color = shadowColor
                    )
                },
                innerShadow = {
                    InnerShadow(
                        radius = (4f + 4f * pressProgress).dp,
                        alpha = (if (isDark) 0.22f else 0.12f) + 0.14f * pressProgress
                    )
                },
                layerBlock = {
                    val s = lerp(1f, pressScale, pressProgress)
                    scaleX = s
                    scaleY = s
                },
                onDrawSurface = {
                    drawRect(baseTint)
                    if (pressProgress > 0f) {
                        drawRect(Color.White.copy(alpha = 0.12f * pressProgress))
                    }
                }
            )
            .clip(shape)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center,
        content = content
    )
}

internal val UnifiedCardShape = RoundedCornerShape(26.dp)
internal val UnifiedPageHorizontalPadding = 24.dp

/**
 * Unified top page header shared across Monitor, Note, and Settings screens
 * so titles sit on the exact same left-aligned baseline when sliding between tabs.
 */
@Composable
fun PageHeader(
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Text(
            text = title,
            style = MaterialTheme.typography.headlineLarge.copy(
                fontSize = 30.sp,
                lineHeight = 36.sp,
                letterSpacing = (-0.5).sp
            ),
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.55f)
        )
    }
}

/**
 * Unified full-capsule (CircleShape, 54dp) Liquid Glass action button shared across all screens.
 */
@Composable
fun LiquidGlassActionButton(
    backdrop: Backdrop,
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: Painter? = null,
    isPrimary: Boolean = false,
    contentColor: Color? = null
) {
    val isDark = LocalFishTankDarkTheme.current
    val resolvedAccent = if (isPrimary) {
        MaterialTheme.colorScheme.primary.copy(alpha = if (isDark) 0.58f else 0.74f)
    } else {
        null
    }
    val resolvedContentColor = contentColor ?: if (isPrimary) {
        Color.White
    } else {
        MaterialTheme.colorScheme.primary
    }

    LiquidGlassButton(
        backdrop = backdrop,
        shape = CircleShape,
        onClick = onClick,
        accentTint = resolvedAccent,
        refractionHeight = 12.dp,
        refractionAmount = 22.dp,
        pressScale = 1.04f,
        modifier = modifier.height(54.dp)
    ) {
        Row(
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 16.dp)
        ) {
            if (icon != null) {
                Icon(
                    painter = icon,
                    contentDescription = null,
                    tint = resolvedContentColor,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
            }
            Text(
                text = text,
                style = MaterialTheme.typography.labelLarge.copy(fontSize = 15.sp),
                fontWeight = FontWeight.SemiBold,
                color = resolvedContentColor,
                maxLines = 1
            )
        }
    }
}

/**
 * 3-tab FlClash-faithful Liquid Glass floating bottom bar:
 * - Compact harmonious button widths (~81dp each, total 252dp x 62dp).
 * - True transparent glass material (low blur 3dp + sheer tint + edge lens refraction + specular rim),
 *   NOT an opaque acrylic slab.
 * - Unified bar-wide pointer handler so BOTH tapping any tab AND dragging from anywhere work reliably.
 */
@Composable
fun LiquidGlassBottomBar(
    backdrop: Backdrop,
    currentTab: Int,
    onTabSelected: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    LiquidBottomTabs(
        selectedTabIndex = currentTab,
        onTabSelected = onTabSelected,
        backdrop = backdrop,
        tabsCount = 3,
        modifier = modifier.width(252.dp)
    ) {
        LiquidBottomTabItem(
            icon = painterResource(id = R.drawable.ic_headset),
            label = "监控"
        )
        LiquidBottomTabItem(
            icon = rememberVectorPainter(Icons.Default.Edit),
            label = "便签"
        )
        LiquidBottomTabItem(
            icon = rememberVectorPainter(Icons.Default.Settings),
            label = "设置"
        )
    }
}

@Composable
fun LiquidBottomTabs(
    selectedTabIndex: Int,
    onTabSelected: (index: Int) -> Unit,
    backdrop: Backdrop,
    tabsCount: Int,
    modifier: Modifier = Modifier,
    content: @Composable RowScope.() -> Unit
) {
    val isLightTheme = !LocalFishTankDarkTheme.current
    val accentColor = if (isLightTheme) Color(0xFF007AFF) else Color(0xFF38A8FF)
    val inactiveColor = if (isLightTheme) Color(0xFF20242A) else Color(0xFFE6EAF2)

    // Crystal clear zero-blur glass with a delicate sheer white veil
    val containerColor = if (isLightTheme) {
        Color.White.copy(alpha = 0.30f)
    } else {
        Color(0xFF181E2A).copy(alpha = 0.34f)
    }
    val dockShadowColor = if (isLightTheme) {
        Color(0xFF102540).copy(alpha = 0.14f)
    } else {
        Color.Black.copy(alpha = 0.42f)
    }
    val restingPillColor = if (isLightTheme) {
        Color.White.copy(alpha = 0.36f)
    } else {
        Color.White.copy(alpha = 0.16f)
    }

    val tabsBackdrop = rememberLayerBackdrop()
    val latestSelectedTab by rememberUpdatedState(selectedTabIndex)
    val latestOnTabSelected by rememberUpdatedState(onTabSelected)

    BoxWithConstraints(
        modifier = modifier,
        contentAlignment = Alignment.CenterStart
    ) {
        val density = LocalDensity.current
        val horizontalInsetPx = with(density) { 4f.dp.toPx() }
        val tabWidth = with(density) {
            (constraints.maxWidth.toFloat() - horizontalInsetPx * 2f) / tabsCount
        }
        val dragSlopPx = with(density) { 8f.dp.toPx() }

        val offsetAnimation = remember { Animatable(0f) }
        val panelOffset by remember(density, constraints.maxWidth) {
            derivedStateOf {
                val maxW = constraints.maxWidth.coerceAtLeast(1)
                val fraction = (offsetAnimation.value / maxW).fastCoerceIn(-1f, 1f)
                with(density) {
                    4f.dp.toPx() * fraction.sign * EaseOut.transform(abs(fraction))
                }
            }
        }

        val isLtr = LocalLayoutDirection.current == LayoutDirection.Ltr
        val animationScope = rememberCoroutineScope()

        val dampedDragAnimation = remember(animationScope, tabsCount) {
            DampedDragAnimation(
                animationScope = animationScope,
                initialValue = selectedTabIndex.toFloat(),
                valueRange = 0f..(tabsCount - 1).toFloat(),
                visibilityThreshold = 0.001f,
                initialScale = 1f,
                pressedScale = 74f / 54f
            )
        }

        // Sync droplet cleanly whenever selectedTabIndex changes externally
        LaunchedEffect(selectedTabIndex) {
            val target = selectedTabIndex.toFloat()
            if (abs(dampedDragAnimation.targetValue - target) > 0.01f) {
                dampedDragAnimation.animateToValue(target)
            }
        }

        val interactiveHighlight = remember(animationScope, tabWidth, isLtr) {
            InteractiveHighlight(
                animationScope = animationScope,
                position = { size, _ ->
                    Offset(
                        x = if (isLtr) {
                            horizontalInsetPx + (dampedDragAnimation.value + 0.5f) * tabWidth + panelOffset
                        } else {
                            size.width - horizontalInsetPx - (dampedDragAnimation.value + 0.5f) * tabWidth + panelOffset
                        },
                        y = size.height / 2f
                    )
                }
            )
        }

        // Unified bar-wide gesture handler: handles BOTH tap on any tab AND drag from anywhere
        val barGestureModifier = Modifier.pointerInput(tabWidth, tabsCount, isLtr) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                val rawX = if (isLtr) down.position.x - horizontalInsetPx else size.width - down.position.x - horizontalInsetPx
                val downIndex = if (tabWidth > 0f) {
                    (rawX / tabWidth).toInt().fastCoerceIn(0, tabsCount - 1)
                } else {
                    0
                }

                interactiveHighlight.onPressStart(down.position)
                dampedDragAnimation.press()

                var totalDragX = 0f
                var hasDragged = false

                while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Main)
                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                    if (!change.pressed) break

                    val dx = change.positionChange().x
                    if (dx != 0f && tabWidth > 0f) {
                        totalDragX += abs(dx)
                        if (totalDragX > dragSlopPx) {
                            if (!hasDragged) {
                                hasDragged = true
                                if (downIndex != latestSelectedTab) {
                                    dampedDragAnimation.updateValue(downIndex.toFloat())
                                }
                            }
                            change.consume()
                            val dir = if (isLtr) 1f else -1f
                            val nextValue = (dampedDragAnimation.targetValue + dx / tabWidth * dir)
                                .fastCoerceIn(0f, (tabsCount - 1).toFloat())
                            dampedDragAnimation.updateValue(nextValue)
                            interactiveHighlight.onMove(change.position)
                            animationScope.launch {
                                offsetAnimation.snapTo(offsetAnimation.value + dx)
                            }
                        }
                    }
                }

                interactiveHighlight.onPressEnd()
                animationScope.launch {
                    offsetAnimation.animateTo(0f, spring(1f, 300f, 0.5f))
                }

                val targetIndex = if (hasDragged) {
                    dampedDragAnimation.targetValue.fastRoundToInt().fastCoerceIn(0, tabsCount - 1)
                } else {
                    downIndex
                }

                // Trigger page switch & droplet glide on the exact same frame with matching gentle curve
                val pageDistance = abs(targetIndex - latestSelectedTab).coerceAtLeast(1)
                if (targetIndex != latestSelectedTab) {
                    latestOnTabSelected(targetIndex)
                }
                dampedDragAnimation.settleToValue(targetIndex.toFloat(), pageDistance)
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .then(barGestureModifier),
            contentAlignment = Alignment.CenterStart
        ) {
        // Layer 1: Visible transparent glass capsule with inactive dark/light icons & labels
        CompositionLocalProvider(
            LocalContentColor provides inactiveColor,
            LocalLiquidBottomTabScale provides { 1f }
        ) {
            Row(
                Modifier
                    .graphicsLayer {
                        translationX = panelOffset
                    }
                    .drawBackdrop(
                        backdrop = backdrop,
                        shape = { CircleShape },
                        effects = {
                            vibrancy()
                            lens(
                                refractionHeight = 14f.dp.toPx(),
                                refractionAmount = 24f.dp.toPx(),
                                depthEffect = true,
                                chromaticAberration = true
                            )
                        },
                        highlight = { Highlight.Default },
                        shadow = {
                            Shadow(
                                radius = 22.dp,
                                offset = DpOffset(0.dp, 8.dp),
                                color = dockShadowColor
                            )
                        },
                        innerShadow = {
                            InnerShadow(
                                radius = 5.dp,
                                alpha = if (isLightTheme) 0.14f else 0.28f
                            )
                        },
                        layerBlock = {
                            val progress = dampedDragAnimation.pressProgress
                            val scale = lerp(1f, 1f + 14f.dp.toPx() / size.width, progress)
                            scaleX = scale
                            scaleY = scale
                        },
                        onDrawSurface = { drawRect(containerColor) }
                    )
                    .then(interactiveHighlight.modifier)
                    .height(62f.dp)
                    .fillMaxWidth()
                    .padding(4f.dp),
                verticalAlignment = Alignment.CenterVertically,
                content = content
            )
        }

        // Layer 2: Hidden vivid-blue active layer recorded into `tabsBackdrop` (magnified 1.16x on lift)
        CompositionLocalProvider(
            LocalContentColor provides accentColor,
            LocalLiquidBottomTabScale provides {
                lerp(1f, 1.16f, dampedDragAnimation.pressProgress)
            }
        ) {
            Row(
                Modifier
                    .clearAndSetSemantics {}
                    .alpha(0f)
                    .layerBackdrop(tabsBackdrop)
                    .graphicsLayer {
                        translationX = panelOffset
                    }
                    .drawBackdrop(
                        backdrop = backdrop,
                        shape = { CircleShape },
                        effects = {
                            val progress = dampedDragAnimation.pressProgress
                            vibrancy()
                            lens(
                                refractionHeight = 14f.dp.toPx() * progress,
                                refractionAmount = 24f.dp.toPx() * progress,
                                depthEffect = true,
                                chromaticAberration = false
                            )
                        },
                        highlight = {
                            val progress = dampedDragAnimation.pressProgress
                            Highlight.Default.copy(alpha = progress)
                        },
                        onDrawSurface = { drawRect(containerColor) }
                    )
                    .then(interactiveHighlight.modifier)
                    .height(54f.dp)
                    .fillMaxWidth()
                    .padding(horizontal = 4f.dp),
                verticalAlignment = Alignment.CenterVertically,
                content = content
            )
        }

        // Layer 3: Unclipped floating crystal Liquid Glass droplet sibling
        Box(
            Modifier
                .padding(horizontal = 4f.dp)
                .graphicsLayer {
                    translationX =
                        if (isLtr) dampedDragAnimation.value * tabWidth + panelOffset
                        else size.width - (dampedDragAnimation.value + 1f) * tabWidth + panelOffset
                }
                .drawBackdrop(
                    backdrop = rememberCombinedBackdrop(backdrop, tabsBackdrop),
                    shape = { CircleShape },
                    effects = {
                        val progress = dampedDragAnimation.pressProgress
                        lens(
                            refractionHeight = 10f.dp.toPx() * progress,
                            refractionAmount = 16f.dp.toPx() * progress,
                            depthEffect = true,
                            chromaticAberration = true
                        )
                    },
                    highlight = {
                        val progress = dampedDragAnimation.pressProgress
                        Highlight.Default.copy(alpha = 0.55f + 0.45f * progress)
                    },
                    shadow = {
                        val progress = dampedDragAnimation.pressProgress
                        Shadow(
                            radius = (4f + 10f * progress).dp,
                            offset = DpOffset(0.dp, (1f + 5f * progress).dp),
                            color = Color.Black.copy(
                                alpha = (if (isLightTheme) 0.05f + 0.09f * progress else 0.14f + 0.22f * progress)
                            )
                        )
                    },
                    innerShadow = {
                        val progress = dampedDragAnimation.pressProgress
                        InnerShadow(
                            radius = (2f + 6f * progress).dp,
                            alpha = 0.08f + 0.26f * progress
                        )
                    },
                    layerBlock = {
                        scaleX = dampedDragAnimation.scaleX
                        scaleY = dampedDragAnimation.scaleY
                        val velocity = dampedDragAnimation.velocity / 10f
                        scaleX /= 1f - (velocity * 0.75f).fastCoerceIn(-0.2f, 0.2f)
                        scaleY *= 1f - (velocity * 0.25f).fastCoerceIn(-0.2f, 0.2f)
                    },
                    onDrawSurface = {
                        val progress = dampedDragAnimation.pressProgress
                        // At rest: sheer luminous glass pill. While pressed/dragged: 100% crystal water droplet.
                        drawRect(restingPillColor, alpha = 1f - progress)
                        drawRect(Color.White.copy(alpha = 0.03f * progress))
                    }
                )
                .height(54f.dp)
                .fillMaxWidth(1f / tabsCount)
        )
        }
    }
}

@Composable
fun RowScope.LiquidBottomTabItem(
    icon: Painter,
    label: String,
    modifier: Modifier = Modifier
) {
    val contentColor = LocalContentColor.current
    LiquidBottomTab(modifier = modifier) {
        Icon(
            painter = icon,
            contentDescription = label,
            tint = contentColor,
            modifier = Modifier.size(24.dp)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 10.5.sp,
                lineHeight = 12.sp,
                fontWeight = FontWeight.Medium
            ),
            color = contentColor,
            maxLines = 1
        )
    }
}

@Composable
fun RowScope.LiquidBottomTab(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    val scale = LocalLiquidBottomTabScale.current
    Column(
        modifier
            .fillMaxHeight()
            .weight(1f)
            .graphicsLayer {
                val s = scale()
                scaleX = s
                scaleY = s
            },
        verticalArrangement = Arrangement.spacedBy(2f.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
        content = content
    )
}
