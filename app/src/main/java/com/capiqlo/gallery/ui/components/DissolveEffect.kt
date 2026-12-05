package com.capiqlo.gallery.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin
import kotlin.random.Random

/** How long a deleted item takes to dust away. */
const val DissolveDurationMs = 450

private const val DissolveParticleCount = 60

private val DissolvePalette = listOf(
    Color(0xFFFFC08A), // warm dust
    Color(0xFFD9D9D9), // neutral grey
    Color(0xFFF2F2F2), // light speck
    Color(0xFF9A9A9E), // dark speck
)

private fun easeOutCubic(t: Float): Float {
    val x = t.coerceIn(0f, 1f)
    val u = 1f - x
    return 1f - u * u * u
}

/** Pre-allocated particle seeds: start x/y, angle, speed, stagger phase, tone. Generated once. */
private fun dissolveParticles(seed: Long): FloatArray {
    val rnd = Random(seed * -7046029254386353131L or 2862933555777941757L)
    return FloatArray(DissolveParticleCount * 6) { i ->
        when (i % 6) {
            0, 1 -> rnd.nextFloat()
            2 -> rnd.nextFloat() * (2f * PI.toFloat())
            3 -> 0.35f + rnd.nextFloat() * 0.85f
            4 -> rnd.nextFloat()
            else -> rnd.nextInt(DissolvePalette.size).toFloat()
        }
    }
}

private fun DrawScope.drawDissolveParticles(particles: FloatArray, eased: Float) {
    if (eased <= 0f) return
    val w = size.width
    val h = size.height
    if (w <= 0f || h <= 0f) return
    val maxDim = max(w, h)
    for (i in 0 until DissolveParticleCount) {
        val b = i * 6
        val delay = particles[b + 4] * 0.25f
        val local = ((eased - delay) / 0.75f).coerceIn(0f, 1f)
        if (local <= 0f) continue
        val travel = easeOutCubic(local)
        val angle = particles[b + 2]
        val speed = particles[b + 3]
        val phase = particles[b + 4] * 40f
        val turbX = sin(local * 9f + phase) * 0.03f * maxDim * local
        val turbY = cos(local * 7f + phase * 0.77f) * 0.02f * maxDim * local
        val x = particles[b] * w + cos(angle) * travel * speed * maxDim * 0.5f + turbX
        val y = particles[b + 1] * h + sin(angle) * travel * speed * maxDim * 0.28f -
            travel * maxDim * 0.22f + turbY
        val fadeIn = (local / 0.12f).coerceIn(0f, 1f)
        val alpha = (1f - local) * (1f - local) * fadeIn
        if (alpha <= 0.01f) continue
        val tone = particles[b + 5].toInt().coerceIn(0, DissolvePalette.lastIndex)
        val radius = (maxDim * 0.004f * (0.7f + (i % 3) * 0.35f) * (1f - local * 0.6f)).coerceAtLeast(0.8f)
        drawCircle(
            color = DissolvePalette[tone].copy(alpha = (0.85f * alpha).coerceIn(0f, 1f)),
            radius = radius,
            center = Offset(x, y),
        )
    }
}

/**
 * Thanos-snap style deletion: the content scales a touch (1.0 → 1.08), sheds up to 60
 * pre-allocated dust particles that drift up/out on pseudo-noise, then dissolves
 * (alpha → 0 with a slight dispersion shift) over [durationMs].
 *
 * Deliberately shader-free: pure `graphicsLayer` transforms plus one lightweight `Canvas`
 * burst, with progress read only in draw blocks — no bitmap copies, no per-pixel work and
 * no runtime-shader compilation, so it stays smooth and crash-proof on 2 GB devices.
 */
fun Modifier.particleDissolve(
    active: Boolean,
    seed: Long,
    durationMs: Int = DissolveDurationMs,
    onFinished: () -> Unit = {},
): Modifier = composed {
    val progress = remember(seed) { Animatable(0f) }
    val particles = remember(seed) { dissolveParticles(seed) }
    LaunchedEffect(active, seed) {
        if (active) {
            try {
                progress.snapTo(0f)
                progress.animateTo(1f, tween(durationMs, easing = LinearEasing))
            } finally {
                // Runs on completion and on cancellation alike: cleanup is unconditional.
                onFinished()
            }
        }
    }
    this
        .graphicsLayer {
            if (active) {
                val eased = easeOutCubic(progress.value)
                val grow = (eased / 0.5f).coerceIn(0f, 1f)
                val fade = ((eased - 0.45f) / 0.55f).coerceIn(0f, 1f)
                val scale = 1f + 0.08f * grow
                scaleX = scale
                scaleY = scale
                alpha = 1f - fade
                translationX = fade * size.width * 0.015f
                translationY = -fade * size.height * 0.03f
            }
        }
        .drawWithContent {
            drawContent()
            if (active) drawDissolveParticles(particles, easeOutCubic(progress.value))
        }
}

/** A box whose content plays the particle-dissolve deletion when [active]. */
@Composable
fun DissolveDeleteBox(
    active: Boolean,
    seed: Long,
    modifier: Modifier = Modifier,
    durationMs: Int = DissolveDurationMs,
    onFinished: () -> Unit = {},
    content: @Composable () -> Unit,
) {
    Box(modifier.particleDissolve(active, seed, durationMs, onFinished)) { content() }
}
