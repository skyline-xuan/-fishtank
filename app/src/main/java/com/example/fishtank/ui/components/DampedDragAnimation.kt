package com.example.fishtank.ui.components

import android.graphics.RuntimeShader
import android.os.Build
import android.os.SystemClock
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.MutatorMutex
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.util.fastCoerceIn
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlin.math.abs

internal val PageSlideEasing = CubicBezierEasing(0.34f, 0.04f, 0.18f, 1f)

internal fun pageSlideDurationMs(pageDistance: Int): Int =
    if (pageDistance > 1) 540 else 450

/**
 * Underdamped spring physics controller for the Liquid Glass floating bottom bar.
 * Uses lightweight smoothed scalar velocity instead of launching per-frame coroutines.
 */
internal class DampedDragAnimation(
    private val animationScope: CoroutineScope,
    val initialValue: Float,
    val valueRange: ClosedRange<Float>,
    val visibilityThreshold: Float,
    val initialScale: Float,
    val pressedScale: Float
) {
    private val dragFollowSpec = spring(1f, 950f, visibilityThreshold)
    private val velocitySettleSpec = spring(0.65f, 240f, visibilityThreshold * 10f)
    private val pressProgressAnimationSpec = spring(0.88f, 420f, 0.001f)
    private val scaleXAnimationSpec = spring(0.72f, 200f, 0.001f)
    private val scaleYAnimationSpec = spring(0.78f, 200f, 0.001f)

    private val valueAnimation = Animatable(initialValue, visibilityThreshold)
    private val velocityAnimation = Animatable(0f, 5f)
    private val pressProgressAnimation = Animatable(0f, 0.001f)
    private val scaleXAnimation = Animatable(initialScale, 0.001f)
    private val scaleYAnimation = Animatable(initialScale, 0.001f)

    private var smoothedVelocity by mutableFloatStateOf(0f)
    private var isTrackingVelocity = false

    private val mutatorMutex = MutatorMutex()
    private val velocityTracker = VelocityTracker()

    val value: Float get() = valueAnimation.value
    val targetValue: Float get() = valueAnimation.targetValue
    val pressProgress: Float get() = pressProgressAnimation.value
    val scaleX: Float get() = scaleXAnimation.value
    val scaleY: Float get() = scaleYAnimation.value
    val velocity: Float get() = if (isTrackingVelocity) smoothedVelocity else velocityAnimation.value

    fun press() {
        velocityTracker.resetTracking()
        smoothedVelocity = 0f
        isTrackingVelocity = true
        animationScope.launch {
            launch { pressProgressAnimation.animateTo(1f, pressProgressAnimationSpec) }
            launch { scaleXAnimation.animateTo(pressedScale, scaleXAnimationSpec) }
            launch { scaleYAnimation.animateTo(pressedScale, scaleYAnimationSpec) }
        }
    }

    fun release() {
        animationScope.launch {
            withFrameNanos {}
            if (value != targetValue) {
                val span = (valueRange.endInclusive - valueRange.start).coerceAtLeast(0.001f)
                val threshold = span * 0.03f
                snapshotFlow { valueAnimation.value }
                    .filter { abs(it - valueAnimation.targetValue) < threshold }
                    .first()
            }
            isTrackingVelocity = false
            launch { pressProgressAnimation.animateTo(0f, pressProgressAnimationSpec) }
            launch { scaleXAnimation.animateTo(initialScale, scaleXAnimationSpec) }
            launch { scaleYAnimation.animateTo(initialScale, scaleYAnimationSpec) }
            val currentVel = smoothedVelocity
            smoothedVelocity = 0f
            if (abs(currentVel) > 0.01f) {
                launch {
                    velocityAnimation.snapTo(currentVel)
                    velocityAnimation.animateTo(0f, velocitySettleSpec)
                }
            }
        }
    }

    fun updateValue(value: Float) {
        val target = value.coerceIn(valueRange)
        animationScope.launch {
            valueAnimation.animateTo(target, dragFollowSpec) {
                sampleVelocity()
            }
        }
    }

    fun animateToValue(value: Float) {
        val target = value.coerceIn(valueRange)
        val distance = abs(target - this.value).toInt().coerceAtLeast(1)
        val spec = tween<Float>(durationMillis = pageSlideDurationMs(distance), easing = PageSlideEasing)
        animationScope.launch {
            mutatorMutex.mutate {
                press()
                launch {
                    valueAnimation.animateTo(target, spec) {
                        sampleVelocity()
                    }
                }
                release()
            }
        }
    }

    fun settleToValue(value: Float, pageDistance: Int = 1) {
        val target = value.coerceIn(valueRange)
        val spec = tween<Float>(durationMillis = pageSlideDurationMs(pageDistance), easing = PageSlideEasing)
        animationScope.launch {
            launch {
                valueAnimation.animateTo(target, spec) {
                    sampleVelocity()
                }
            }
            release()
        }
    }

    private fun sampleVelocity() {
        val span = (valueRange.endInclusive - valueRange.start).coerceAtLeast(0.001f)
        velocityTracker.addPosition(
            SystemClock.uptimeMillis(),
            Offset(value, 0f)
        )
        val rawVelocity = (velocityTracker.calculateVelocity().x / span).fastCoerceIn(-12f, 12f)
        // Low-pass filter in-place (zero coroutine allocations per frame)
        smoothedVelocity += (rawVelocity - smoothedVelocity) * 0.28f
    }
}

/**
 * Interactive pointer-following specular glow over the glass bar (AGSL RuntimeShader on API 33+).
 * Caches the ShaderBrush instance to avoid per-frame allocations.
 */
internal class InteractiveHighlight(
    val animationScope: CoroutineScope,
    val position: (size: Size, offset: Offset) -> Offset = { _, offset -> offset }
) {
    private val pressProgressAnimationSpec = spring(0.5f, 300f, 0.001f)
    private val positionAnimationSpec = spring(0.5f, 300f, Offset.VisibilityThreshold)

    private val pressProgressAnimation = Animatable(0f, 0.001f)
    private val positionAnimation = Animatable(Offset.Zero, Offset.VectorConverter, Offset.VisibilityThreshold)

    private var startPosition = Offset.Zero

    private val shader: RuntimeShader? =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            RuntimeShader(
                """
uniform float2 size;
layout(color) uniform half4 color;
uniform float radius;
uniform float2 position;

half4 main(float2 coord) {
    float dist = distance(coord, position);
    float intensity = smoothstep(radius, radius * 0.5, dist);
    return color * intensity;
}
""".trimIndent()
            )
        } else {
            null
        }

    private val cachedShaderBrush: ShaderBrush? = shader?.let { ShaderBrush(it) }

    fun onPressStart(downPosition: Offset) {
        startPosition = downPosition
        animationScope.launch {
            launch { pressProgressAnimation.animateTo(1f, pressProgressAnimationSpec) }
            launch { positionAnimation.snapTo(startPosition) }
        }
    }

    fun onMove(currentPosition: Offset) {
        animationScope.launch {
            positionAnimation.snapTo(currentPosition)
        }
    }

    fun onPressEnd() {
        animationScope.launch {
            launch { pressProgressAnimation.animateTo(0f, pressProgressAnimationSpec) }
            launch { positionAnimation.animateTo(startPosition, positionAnimationSpec) }
        }
    }

    val modifier: Modifier = Modifier.drawWithContent {
        val progress = pressProgressAnimation.value
        if (progress > 0.002f) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                shader != null &&
                cachedShaderBrush != null
            ) {
                drawRect(
                    Color.White.copy(alpha = 0.07f * progress),
                    blendMode = BlendMode.Plus
                )
                val pos = position(size, positionAnimation.value)
                shader.setFloatUniform("size", size.width, size.height)
                shader.setColorUniform("color", Color.White.copy(alpha = 0.16f * progress).toArgb())
                shader.setFloatUniform("radius", size.minDimension * 1.5f)
                shader.setFloatUniform(
                    "position",
                    pos.x.fastCoerceIn(0f, size.width),
                    pos.y.fastCoerceIn(0f, size.height)
                )
                drawRect(
                    cachedShaderBrush,
                    blendMode = BlendMode.Plus
                )
            } else {
                drawRect(
                    Color.White.copy(alpha = 0.18f * progress),
                    blendMode = BlendMode.Plus
                )
            }
        }
        drawContent()
    }
}
