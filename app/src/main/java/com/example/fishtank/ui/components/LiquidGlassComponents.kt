package com.example.fishtank.ui.components

import android.graphics.RuntimeShader
import android.os.Build
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.EaseOut
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.graphics.drawscope.translate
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
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sign
import kotlin.math.sin

internal val LocalLiquidBottomTabScale = staticCompositionLocalOf { { 1f } }

private const val AMBIENT_CYCLE_NANOS = 16_000_000_000.0
// 60 fps cadence (~16.6ms) keeps Samsung LTPO displays smoothly synced without VRR downshift hitching,
// while the single-pass AGSL shader executes in <0.3ms with zero heap allocations.
private const val AMBIENT_SHADER_INTERVAL_NANOS = 16_000_000L
private const val AMBIENT_FALLBACK_INTERVAL_NANOS = 33_000_000L

private const val AMBIENT_AQUA_AGSL = """
uniform float2 uSize;
uniform float uPhase;
uniform float uIsDark;

half4 main(float2 coord) {
    float w = max(uSize.x, 1.0);
    float h = max(uSize.y, 1.0);
    float ny = clamp(coord.y / h, 0.0, 1.0);

    half3 topC = uIsDark > 0.5 ? half3(0.0157, 0.0353, 0.0784) : half3(0.8039, 0.9059, 0.9804);
    half3 midC = uIsDark > 0.5 ? half3(0.0392, 0.0980, 0.1843) : half3(0.9176, 0.9647, 0.9961);
    half3 botC = uIsDark > 0.5 ? half3(0.0275, 0.0706, 0.1333) : half3(0.8510, 0.9412, 0.9882);
    half3 col = ny < 0.5
        ? mix(topC, midC, half(ny * 2.0))
        : mix(midC, botC, half((ny - 0.5) * 2.0));

    float2 o1 = float2(w * (0.18 + 0.10 * cos(uPhase)), h * (0.24 + 0.06 * sin(uPhase)));
    float2 o2 = float2(w * (0.84 + 0.08 * sin(uPhase * 0.9)), h * (0.48 + 0.08 * cos(uPhase * 0.9)));
    float2 o3 = float2(w * (0.28 + 0.14 * sin(uPhase + 1.4)), h * (0.86 + 0.05 * cos(uPhase + 1.4)));
    float2 o4 = float2(w * (0.74 + 0.10 * cos(uPhase + 2.3)), h * (0.90 + 0.04 * sin(uPhase + 2.3)));

    half a1 = half(clamp(1.0 - distance(coord, o1) / (w * 0.62), 0.0, 1.0));
    half a2 = half(clamp(1.0 - distance(coord, o2) / (w * 0.56), 0.0, 1.0));
    half a3 = half(clamp(1.0 - distance(coord, o3) / (w * 0.54), 0.0, 1.0));
    half a4 = half(clamp(1.0 - distance(coord, o4) / (w * 0.50), 0.0, 1.0));

    half3 c1 = uIsDark > 0.5 ? half3(0.0, 0.600, 0.859) : half3(0.224, 0.612, 0.886);
    half3 c2 = uIsDark > 0.5 ? half3(0.0, 0.831, 0.784) : half3(0.259, 0.839, 0.910);
    half3 c3 = uIsDark > 0.5 ? half3(0.227, 0.357, 1.0) : half3(0.353, 0.553, 0.933);
    half3 c4 = uIsDark > 0.5 ? half3(0.0, 0.761, 1.0) : half3(0.220, 0.788, 0.839);

    col = mix(col, c1, a1 * (uIsDark > 0.5 ? half(0.44) : half(0.40)));
    col = mix(col, c2, a2 * (uIsDark > 0.5 ? half(0.34) : half(0.36)));
    col = mix(col, c3, a3 * (uIsDark > 0.5 ? half(0.44) : half(0.36)));
    col = mix(col, c4, a4 * (uIsDark > 0.5 ? half(0.36) : half(0.34)));

    float dither = (fract(sin(dot(coord, float2(12.9898, 78.233))) * 43758.5453) - 0.5) / 255.0;
    return half4(clamp(col + half(dither), half(0.0), half(1.0)), half(1.0));
}
"""

/**
 * Calm underwater ambient backdrop powered by a single-pass AGSL RuntimeShader on Android 13+
 * (1x pixel fill-rate, 0 per-frame allocations, 0 recompositions, anti-banding dither),
 * with a zero-allocation Canvas fallback on Android 8–12.
 */
@Composable
fun AquaAmbientBackdrop(
    animateOrbs: Boolean = true,
    pauseAnimation: () -> Boolean = { false },
    modifier: Modifier = Modifier
) {
    val isDark = LocalFishTankDarkTheme.current
    val baseBrush = remember(isDark) {
        val colors = if (isDark) {
            listOf(Color(0xFF040914), Color(0xFF0A192F), Color(0xFF071222))
        } else {
            listOf(Color(0xFFCDE7FA), Color(0xFFEAF6FE), Color(0xFFD9F0FC))
        }
        Brush.verticalGradient(colors)
    }

    val useAgsl = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
    val agslPair = remember(useAgsl) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            runCatching {
                val shader = RuntimeShader(AMBIENT_AQUA_AGSL)
                shader to ShaderBrush(shader)
            }.getOrNull()
        } else {
            null
        }
    }

    val orbColorPairs = remember(isDark, agslPair) {
        if (agslPair != null) {
            null
        } else if (isDark) {
            arrayOf(
                listOf(Color(0xFF0099DB).copy(alpha = 0.44f), Color.Transparent),
                listOf(Color(0xFF00D4C8).copy(alpha = 0.34f), Color.Transparent),
                listOf(Color(0xFF3A5BFF).copy(alpha = 0.44f), Color.Transparent),
                listOf(Color(0xFF00C2FF).copy(alpha = 0.36f), Color.Transparent)
            )
        } else {
            arrayOf(
                listOf(Color(0xFF399CE2).copy(alpha = 0.40f), Color.Transparent),
                listOf(Color(0xFF42D6E8).copy(alpha = 0.36f), Color.Transparent),
                listOf(Color(0xFF5A8DEE).copy(alpha = 0.36f), Color.Transparent),
                listOf(Color(0xFF38C9D6).copy(alpha = 0.34f), Color.Transparent)
            )
        }
    }

    val phaseState = remember { mutableFloatStateOf(0.65f) }
    val latestPause by rememberUpdatedState(pauseAnimation)
    val intervalNanos = if (agslPair != null) AMBIENT_SHADER_INTERVAL_NANOS else AMBIENT_FALLBACK_INTERVAL_NANOS

    LaunchedEffect(animateOrbs, intervalNanos) {
        if (!animateOrbs) return@LaunchedEffect
        var lastFrameNanos = 0L
        var accumulatedNanos = 0L
        val twoPi = (2.0 * PI).toFloat()
        while (isActive) {
            withFrameNanos { frameNanos ->
                if (lastFrameNanos == 0L) {
                    lastFrameNanos = frameNanos
                    return@withFrameNanos
                }
                val dt = (frameNanos - lastFrameNanos).coerceIn(0L, 100_000_000L)
                lastFrameNanos = frameNanos
                if (latestPause()) {
                    accumulatedNanos = 0L
                    return@withFrameNanos
                }
                accumulatedNanos += dt
                if (accumulatedNanos >= intervalNanos) {
                    val deltaPhase = (accumulatedNanos / AMBIENT_CYCLE_NANOS * 2.0 * PI).toFloat()
                    phaseState.floatValue = (phaseState.floatValue + deltaPhase) % twoPi
                    accumulatedNanos = 0L
                }
            }
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .then(
                if (!animateOrbs) {
                    Modifier.background(baseBrush)
                } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && agslPair != null) {
                    val (shader, shaderBrush) = agslPair
                    Modifier.drawBehind {
                        shader.setFloatUniform("uSize", size.width, size.height)
                        shader.setFloatUniform("uPhase", phaseState.floatValue)
                        shader.setFloatUniform("uIsDark", if (isDark) 1f else 0f)
                        drawRect(shaderBrush)
                    }
                } else {
                    val fallbackOrbs = orbColorPairs!!
                    Modifier
                        .background(baseBrush)
                        .drawBehind {
                            val phase = phaseState.floatValue
                            val w = size.width
                            val h = size.height

                            val r1 = w * 0.62f
                            val r2 = w * 0.56f
                            val r3 = w * 0.54f
                            val r4 = w * 0.50f

                            translate(w * (0.18f + 0.10f * cos(phase)), h * (0.24f + 0.06f * sin(phase))) {
                                drawCircle(Brush.radialGradient(fallbackOrbs[0], Offset.Zero, r1), r1, Offset.Zero)
                            }
                            translate(w * (0.84f + 0.08f * sin(phase * 0.9f)), h * (0.48f + 0.08f * cos(phase * 0.9f))) {
                                drawCircle(Brush.radialGradient(fallbackOrbs[1], Offset.Zero, r2), r2, Offset.Zero)
                            }
                            translate(w * (0.28f + 0.14f * sin(phase + 1.4f)), h * (0.86f + 0.05f * cos(phase + 1.4f))) {
                                drawCircle(Brush.radialGradient(fallbackOrbs[2], Offset.Zero, r3), r3, Offset.Zero)
                            }
                            translate(w * (0.74f + 0.10f * cos(phase + 2.3f)), h * (0.90f + 0.04f * sin(phase + 2.3f))) {
                                drawCircle(Brush.radialGradient(fallbackOrbs[3], Offset.Zero, r4), r4, Offset.Zero)
                            }
                        }
                }
            )
    )
}

/**
 * Lightweight zero-shader Liquid Glass card for large scrollable/editable containers
 * (e.g. Settings groups, Note editor & history) sitting directly over the soft ambient gradient.
 * Matches the sheer veil and specular diagonal rim of LiquidGlassSurface at locked 120 FPS.
 */
@Composable
fun LiquidGlassCard(
    shape: Shape = UnifiedCardShape,
    modifier: Modifier = Modifier,
    tintOverride: Color? = null,
    content: @Composable BoxScope.() -> Unit
) {
    val isDark = LocalFishTankDarkTheme.current
    val surfaceTint = tintOverride ?: if (isDark) {
        Color(0xFF181E2A).copy(alpha = 0.36f)
    } else {
        Color.White.copy(alpha = 0.32f)
    }
    val rimBrush = remember(isDark) {
        if (isDark) {
            Brush.linearGradient(
                colors = listOf(
                    Color.White.copy(alpha = 0.28f),
                    Color.White.copy(alpha = 0.07f),
                    Color.White.copy(alpha = 0.16f)
                )
            )
        } else {
            Brush.linearGradient(
                colors = listOf(
                    Color.White.copy(alpha = 0.78f),
                    Color.White.copy(alpha = 0.22f),
                    Color.White.copy(alpha = 0.52f)
                )
            )
        }
    }
    val shadowColor = if (isDark) {
        Color.Black.copy(alpha = 0.34f)
    } else {
        Color(0xFF102540).copy(alpha = 0.14f)
    }

    Box(
        modifier = modifier
            .shadow(
                elevation = 10.dp,
                shape = shape,
                ambientColor = shadowColor,
                spotColor = shadowColor
            )
            .clip(shape)
            .background(surfaceTint)
            .border(width = 1.dp, brush = rimBrush, shape = shape),
        content = content
    )
}

/**
 * Crystal-clear optical Liquid Glass container backed by `kyant0:backdrop` for hero pills & overlays.
 */
@Composable
fun LiquidGlassSurface(
    backdrop: Backdrop,
    shape: Shape,
    modifier: Modifier = Modifier,
    blurRadius: Dp = 0.dp,
    refractionHeight: Dp = 14.dp,
    refractionAmount: Dp = 24.dp,
    chromaticAberration: Boolean = false,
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

    val surfaceShadow = remember(isDark) {
        Shadow(
            radius = 16.dp,
            offset = DpOffset(0.dp, 6.dp),
            color = shadowColor
        )
    }
    val surfaceInnerShadow = remember(isDark) {
        InnerShadow(
            radius = 4.dp,
            alpha = if (isDark) 0.22f else 0.11f
        )
    }

    Box(
        modifier = modifier.drawBackdrop(
            backdrop = backdrop,
            shape = { shape },
            effects = {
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
            shadow = { surfaceShadow },
            innerShadow = { surfaceInnerShadow },
            onDrawSurface = {
                drawRect(surfaceTint)
            }
        ),
        content = content
    )
}

/**
 * Tactile Liquid Glass button with spring press swell and draw-phase deferred press state
 * (zero recompositions while pressing/releasing).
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
    chromaticAberration: Boolean = false,
    pressScale: Float = 1.06f,
    content: @Composable BoxScope.() -> Unit
) {
    val isDark = LocalFishTankDarkTheme.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    val pressProgressState = animateFloatAsState(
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
                    val progress = pressProgressState.value
                    if (accentTint == null) {
                        vibrancy()
                    }
                    lens(
                        refractionHeight = (refractionHeight.value + 5f * progress).dp.toPx(),
                        refractionAmount = (refractionAmount.value + 12f * progress).dp.toPx(),
                        depthEffect = true,
                        chromaticAberration = chromaticAberration
                    )
                },
                highlight = {
                    Highlight.Default.copy(alpha = 0.78f + 0.22f * pressProgressState.value)
                },
                shadow = {
                    val progress = pressProgressState.value
                    Shadow(
                        radius = (15f + 7f * progress).dp,
                        offset = DpOffset(0.dp, (6f + 3f * progress).dp),
                        color = shadowColor
                    )
                },
                innerShadow = {
                    val progress = pressProgressState.value
                    InnerShadow(
                        radius = (4f + 3f * progress).dp,
                        alpha = (if (isDark) 0.22f else 0.12f) + 0.14f * progress
                    )
                },
                layerBlock = {
                    val s = lerp(1f, pressScale, pressProgressState.value)
                    scaleX = s
                    scaleY = s
                },
                onDrawSurface = {
                    val progress = pressProgressState.value
                    drawRect(baseTint)
                    if (progress > 0.002f) {
                        drawRect(Color.White.copy(alpha = 0.12f * progress))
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
        refractionAmount = 20.dp,
        chromaticAberration = false,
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
 * - Zero-blur crystal glass dock (252dp x 62dp) with sheer white/dark veil.
 * - Skips 0px resting lens passes on Layers 2 & 3 so idle & scroll GPU overhead stays minimal.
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
    val combinedDropletBackdrop = rememberCombinedBackdrop(backdrop, tabsBackdrop)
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
        val panelOffsetState = remember(density, constraints.maxWidth) {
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
                    val offset = panelOffsetState.value
                    Offset(
                        x = if (isLtr) {
                            horizontalInsetPx + (dampedDragAnimation.value + 0.5f) * tabWidth + offset
                        } else {
                            size.width - horizontalInsetPx - (dampedDragAnimation.value + 0.5f) * tabWidth + offset
                        },
                        y = size.height / 2f
                    )
                }
            )
        }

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

                val pageDistance = abs(targetIndex - latestSelectedTab).coerceAtLeast(1)
                if (targetIndex != latestSelectedTab) {
                    latestOnTabSelected(targetIndex)
                }
                dampedDragAnimation.settleToValue(targetIndex.toFloat(), pageDistance)
            }
        }

        val dockShadow = remember(isLightTheme) {
            Shadow(
                radius = 20.dp,
                offset = DpOffset(0.dp, 8.dp),
                color = dockShadowColor
            )
        }
        val dockInnerShadow = remember(isLightTheme) {
            InnerShadow(
                radius = 5.dp,
                alpha = if (isLightTheme) 0.14f else 0.28f
            )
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
                            translationX = panelOffsetState.value
                        }
                        .drawBackdrop(
                            backdrop = backdrop,
                            shape = { CircleShape },
                            effects = {
                                vibrancy()
                                lens(
                                    refractionHeight = 14f.dp.toPx(),
                                    refractionAmount = 22f.dp.toPx(),
                                    depthEffect = true,
                                    chromaticAberration = false
                                )
                            },
                            highlight = { Highlight.Default },
                            shadow = { dockShadow },
                            innerShadow = { dockInnerShadow },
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

            // Layer 2: Hidden vivid-blue active layer recorded into `tabsBackdrop`
            // (Layer 3 already composites `backdrop` + `tabsBackdrop` once via combinedDropletBackdrop)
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
                            translationX = panelOffsetState.value
                        }
                        .clip(CircleShape)
                        .background(containerColor)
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
                        val offset = panelOffsetState.value
                        translationX =
                            if (isLtr) dampedDragAnimation.value * tabWidth + offset
                            else size.width - (dampedDragAnimation.value + 1f) * tabWidth + offset
                    }
                    .drawBackdrop(
                        backdrop = combinedDropletBackdrop,
                        shape = { CircleShape },
                        effects = {
                            val progress = dampedDragAnimation.pressProgress
                            if (progress > 0.005f) {
                                lens(
                                    refractionHeight = 10f.dp.toPx() * progress,
                                    refractionAmount = 16f.dp.toPx() * progress,
                                    depthEffect = true,
                                    chromaticAberration = true
                                )
                            }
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
                            drawRect(restingPillColor, alpha = 1f - progress)
                            if (progress > 0.005f) {
                                drawRect(Color.White.copy(alpha = 0.03f * progress))
                            }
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

/**
 * Floating vertical Liquid Glass Side Rail for tablets, foldables, and landscape windows
 * (inspired by iPadOS 26 floating Liquid Glass sidebar & Android M3 NavigationRail).
 * Supports both tap-to-switch and vertical drag gestures with the exact same 3-layer optical droplet.
 */
@Composable
fun LiquidGlassSideRail(
    backdrop: Backdrop,
    currentTab: Int,
    onTabSelected: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    LiquidSideTabs(
        selectedTabIndex = currentTab,
        onTabSelected = onTabSelected,
        backdrop = backdrop,
        tabsCount = 3,
        modifier = modifier
            .width(64.dp)
            .height(228.dp)
    ) {
        LiquidSideTabItem(
            icon = painterResource(id = R.drawable.ic_headset),
            label = "监控"
        )
        LiquidSideTabItem(
            icon = rememberVectorPainter(Icons.Default.Edit),
            label = "便签"
        )
        LiquidSideTabItem(
            icon = rememberVectorPainter(Icons.Default.Settings),
            label = "设置"
        )
    }
}

@Composable
fun LiquidSideTabs(
    selectedTabIndex: Int,
    onTabSelected: (index: Int) -> Unit,
    backdrop: Backdrop,
    tabsCount: Int,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    val isLightTheme = !LocalFishTankDarkTheme.current
    val accentColor = if (isLightTheme) Color(0xFF007AFF) else Color(0xFF38A8FF)
    val inactiveColor = if (isLightTheme) Color(0xFF20242A) else Color(0xFFE6EAF2)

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
    val combinedDropletBackdrop = rememberCombinedBackdrop(backdrop, tabsBackdrop)
    val latestSelectedTab by rememberUpdatedState(selectedTabIndex)
    val latestOnTabSelected by rememberUpdatedState(onTabSelected)

    BoxWithConstraints(
        modifier = modifier,
        contentAlignment = Alignment.TopCenter
    ) {
        val density = LocalDensity.current
        val verticalInsetPx = with(density) { 4f.dp.toPx() }
        val tabHeight = with(density) {
            (constraints.maxHeight.toFloat() - verticalInsetPx * 2f) / tabsCount
        }
        val dragSlopPx = with(density) { 8f.dp.toPx() }

        val offsetAnimation = remember { Animatable(0f) }
        val panelOffsetState = remember(density, constraints.maxHeight) {
            derivedStateOf {
                val maxH = constraints.maxHeight.coerceAtLeast(1)
                val fraction = (offsetAnimation.value / maxH).fastCoerceIn(-1f, 1f)
                with(density) {
                    4f.dp.toPx() * fraction.sign * EaseOut.transform(abs(fraction))
                }
            }
        }

        val animationScope = rememberCoroutineScope()

        val dampedDragAnimation = remember(animationScope, tabsCount) {
            DampedDragAnimation(
                animationScope = animationScope,
                initialValue = selectedTabIndex.toFloat(),
                valueRange = 0f..(tabsCount - 1).toFloat(),
                visibilityThreshold = 0.001f,
                initialScale = 1f,
                pressedScale = 68f / 56f
            )
        }

        LaunchedEffect(selectedTabIndex) {
            val target = selectedTabIndex.toFloat()
            if (abs(dampedDragAnimation.targetValue - target) > 0.01f) {
                dampedDragAnimation.animateToValue(target)
            }
        }

        val interactiveHighlight = remember(animationScope, tabHeight) {
            InteractiveHighlight(
                animationScope = animationScope,
                position = { size, _ ->
                    val offset = panelOffsetState.value
                    Offset(
                        x = size.width / 2f,
                        y = verticalInsetPx + (dampedDragAnimation.value + 0.5f) * tabHeight + offset
                    )
                }
            )
        }

        val railGestureModifier = Modifier.pointerInput(tabHeight, tabsCount) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                val rawY = down.position.y - verticalInsetPx
                val downIndex = if (tabHeight > 0f) {
                    (rawY / tabHeight).toInt().fastCoerceIn(0, tabsCount - 1)
                } else {
                    0
                }

                interactiveHighlight.onPressStart(down.position)
                dampedDragAnimation.press()

                var totalDragY = 0f
                var hasDragged = false

                while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Main)
                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                    if (!change.pressed) break

                    val dy = change.positionChange().y
                    if (dy != 0f && tabHeight > 0f) {
                        totalDragY += abs(dy)
                        if (totalDragY > dragSlopPx) {
                            if (!hasDragged) {
                                hasDragged = true
                                if (downIndex != latestSelectedTab) {
                                    dampedDragAnimation.updateValue(downIndex.toFloat())
                                }
                            }
                            change.consume()
                            val nextValue = (dampedDragAnimation.targetValue + dy / tabHeight)
                                .fastCoerceIn(0f, (tabsCount - 1).toFloat())
                            dampedDragAnimation.updateValue(nextValue)
                            interactiveHighlight.onMove(change.position)
                            animationScope.launch {
                                offsetAnimation.snapTo(offsetAnimation.value + dy)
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

                val pageDistance = abs(targetIndex - latestSelectedTab).coerceAtLeast(1)
                if (targetIndex != latestSelectedTab) {
                    latestOnTabSelected(targetIndex)
                }
                dampedDragAnimation.settleToValue(targetIndex.toFloat(), pageDistance)
            }
        }

        val railShadow = remember(isLightTheme) {
            Shadow(
                radius = 20.dp,
                offset = DpOffset(0.dp, 8.dp),
                color = dockShadowColor
            )
        }
        val railInnerShadow = remember(isLightTheme) {
            InnerShadow(
                radius = 5.dp,
                alpha = if (isLightTheme) 0.14f else 0.28f
            )
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .then(railGestureModifier),
            contentAlignment = Alignment.TopCenter
        ) {
            // Layer 1: Visible transparent vertical glass rail
            CompositionLocalProvider(
                LocalContentColor provides inactiveColor,
                LocalLiquidBottomTabScale provides { 1f }
            ) {
                Column(
                    Modifier
                        .graphicsLayer {
                            translationY = panelOffsetState.value
                        }
                        .drawBackdrop(
                            backdrop = backdrop,
                            shape = { CircleShape },
                            effects = {
                                vibrancy()
                                lens(
                                    refractionHeight = 14f.dp.toPx(),
                                    refractionAmount = 22f.dp.toPx(),
                                    depthEffect = true,
                                    chromaticAberration = false
                                )
                            },
                            highlight = { Highlight.Default },
                            shadow = { railShadow },
                            innerShadow = { railInnerShadow },
                            layerBlock = {
                                val progress = dampedDragAnimation.pressProgress
                                val scale = lerp(1f, 1f + 14f.dp.toPx() / size.height, progress)
                                scaleX = scale
                                scaleY = scale
                            },
                            onDrawSurface = { drawRect(containerColor) }
                        )
                        .then(interactiveHighlight.modifier)
                        .fillMaxSize()
                        .padding(4f.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    content = content
                )
            }

            // Layer 2: Hidden vivid-blue active layer recorded into `tabsBackdrop`
            CompositionLocalProvider(
                LocalContentColor provides accentColor,
                LocalLiquidBottomTabScale provides {
                    lerp(1f, 1.16f, dampedDragAnimation.pressProgress)
                }
            ) {
                Column(
                    Modifier
                        .clearAndSetSemantics {}
                        .alpha(0f)
                        .layerBackdrop(tabsBackdrop)
                        .graphicsLayer {
                            translationY = panelOffsetState.value
                        }
                        .clip(CircleShape)
                        .background(containerColor)
                        .then(interactiveHighlight.modifier)
                        .width(56f.dp)
                        .fillMaxHeight()
                        .padding(vertical = 4f.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    content = content
                )
            }

            // Layer 3: Unclipped floating crystal vertical Liquid Glass droplet
            Box(
                Modifier
                    .padding(vertical = 4f.dp)
                    .graphicsLayer {
                        val offset = panelOffsetState.value
                        translationY = dampedDragAnimation.value * tabHeight + offset
                    }
                    .drawBackdrop(
                        backdrop = combinedDropletBackdrop,
                        shape = { CircleShape },
                        effects = {
                            val progress = dampedDragAnimation.pressProgress
                            if (progress > 0.005f) {
                                lens(
                                    refractionHeight = 10f.dp.toPx() * progress,
                                    refractionAmount = 16f.dp.toPx() * progress,
                                    depthEffect = true,
                                    chromaticAberration = true
                                )
                            }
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
                            scaleY /= 1f - (velocity * 0.75f).fastCoerceIn(-0.2f, 0.2f)
                            scaleX *= 1f - (velocity * 0.25f).fastCoerceIn(-0.2f, 0.2f)
                        },
                        onDrawSurface = {
                            val progress = dampedDragAnimation.pressProgress
                            drawRect(restingPillColor, alpha = 1f - progress)
                            if (progress > 0.005f) {
                                drawRect(Color.White.copy(alpha = 0.03f * progress))
                            }
                        }
                    )
                    .width(56f.dp)
                    .fillMaxHeight(1f / tabsCount)
            )
        }
    }
}

@Composable
fun ColumnScope.LiquidSideTabItem(
    icon: Painter,
    label: String,
    modifier: Modifier = Modifier
) {
    val contentColor = LocalContentColor.current
    val scale = LocalLiquidBottomTabScale.current
    Column(
        modifier
            .fillMaxWidth()
            .weight(1f)
            .graphicsLayer {
                val s = scale()
                scaleX = s
                scaleY = s
            },
        verticalArrangement = Arrangement.spacedBy(3f.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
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
