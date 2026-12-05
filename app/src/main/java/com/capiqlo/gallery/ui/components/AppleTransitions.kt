package com.capiqlo.gallery.ui.components

import androidx.compose.animation.ContentTransform
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.ui.unit.IntOffset

/**
 * Shared iOS-style motion specs. Everything here is a `graphicsLayer`-friendly transform
 * (slide/fade/scale) — no blur and no offscreen buffers — so transitions stay at 60 fps on
 * low-memory phones.
 */

/** Page/screen spring used for sub-page push and back navigation. */
val applePageSpring = spring<IntOffset>(dampingRatio = 0.86f, stiffness = 360f)

/** Forward navigation: enter from the right while the page beneath drifts left and dims. */
fun appleForwardTransform(): ContentTransform =
    (slideInHorizontally(applePageSpring) { it } + fadeIn(tween(160)))
        .togetherWith(slideOutHorizontally(applePageSpring) { -it / 5 } + fadeOut(tween(140)))

/** Back navigation: the top page slides out to the right, the page beneath returns from the left. */
fun appleBackwardTransform(): ContentTransform =
    (slideInHorizontally(applePageSpring) { -it / 5 } + fadeIn(tween(160)))
        .togetherWith(slideOutHorizontally(applePageSpring) { it } + fadeOut(tween(140)))

/** Bottom-tab switching: a quick fade with a small springy scale-in. */
val appleTabTransform: ContentTransform =
    (fadeIn(tween(180)) + scaleIn(initialScale = 0.97f, animationSpec = spring(dampingRatio = 0.85f, stiffness = 400f)))
        .togetherWith(fadeOut(tween(140)))

/** No transition (used where an existing shared-element/cover transition owns the motion). */
val appleNoneTransform: ContentTransform = fadeIn(tween(0)) togetherWith fadeOut(tween(0))

/** Item appearance in grids/lists (insertions and moves). */
val appleItemFadeInSpec = spring<Float>(dampingRatio = 0.85f, stiffness = 400f)

/** Item placement spring, so neighbours glide into a deleted/moved item's place. */
val appleItemPlacementSpec = spring<IntOffset>(dampingRatio = 0.82f, stiffness = 380f)

/** Item removal fade. */
val appleItemFadeOutSpec = tween<Float>(220)
