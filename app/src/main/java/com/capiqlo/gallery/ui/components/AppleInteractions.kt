package com.capiqlo.gallery.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.capiqlo.gallery.ui.theme.LocalDarkTheme
import com.capiqlo.gallery.ui.theme.LocalMotion

/**
 * iPhone-style tactile feedback: the surface shrinks to 0.92 and dims slightly while held, then
 * springs back with Apple's soft bounce. A tiny text-handle haptic fires when the press starts.
 */
fun Modifier.applePress(
    onClick: () -> Unit,
    enabled: Boolean = true,
    pressedScale: Float = 0.92f,
    shape: Shape? = null,
): Modifier = composed {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val haptics = LocalHapticFeedback.current
    LaunchedEffect(pressed) {
        if (pressed && enabled) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
    }
    val reduce = LocalMotion.current.reduce
    val spring = spring<Float>(dampingRatio = 0.72f, stiffness = 520f)
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled && !reduce) pressedScale else 1f,
        animationSpec = spring,
        label = "applePressScale",
    )
    val alpha by animateFloatAsState(
        targetValue = if (pressed && enabled && !reduce) 0.85f else 1f,
        animationSpec = spring,
        label = "applePressAlpha",
    )
    this
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
            this.alpha = alpha
        }
        .then(if (shape != null) clip(shape) else Modifier)
        .clickable(interactionSource = interaction, indication = null, enabled = enabled, onClick = onClick)
}

/**
 * A cheap frosted-glass look: layered translucent colour and a top-lit specular edge, with no
 * backdrop blur or RenderEffect. Safe for low-memory phones and gestures stay at 60 fps.
 */
@Composable
fun Modifier.liquidGlass(
    shape: Shape = RoundedCornerShape(20.dp),
    borderWidth: Dp = 0.8.dp,
    dark: Boolean = LocalDarkTheme.current,
): Modifier {
    val base = if (dark) Color(0xCC1C1C1E) else Color(0xD9FFFFFF)
    val sheen = if (dark) {
        Brush.verticalGradient(
            listOf(
                Color(0x33FFFFFF),
                base,
                Color(0x0AFFFFFF),
            ),
        )
    } else {
        Brush.verticalGradient(
            listOf(
                Color(0xB3FFFFFF),
                base,
                Color(0x66F2F2F7),
            ),
        )
    }
    val edge = if (dark) {
        Brush.verticalGradient(
            listOf(Color.White.copy(alpha = 0.32f), Color.White.copy(alpha = 0.06f)),
        )
    } else {
        Brush.verticalGradient(
            listOf(Color.White.copy(alpha = 0.9f), Color.White.copy(alpha = 0.25f)),
        )
    }
    return this
        .clip(shape)
        .background(sheen)
        .border(borderWidth, edge, shape)
}
