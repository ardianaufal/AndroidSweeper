package com.androidsweeper.app.ui.theme

import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.ui.unit.IntOffset

object SweeperMotion {

    // Snappy critically damped springs: fluid and responsive, never sluggish or bouncy
    val SnappyFloatSpring = spring<Float>(
        dampingRatio = Spring.DampingRatioNoBouncy,
        stiffness = 750f
    )

    val ListPlacementSpring = spring<IntOffset>(
        dampingRatio = Spring.DampingRatioNoBouncy,
        stiffness = 680f
    )

    val ListFadeInSpec = tween<Float>(
        durationMillis = 140,
        easing = FastOutSlowInEasing
    )

    val ListFadeOutSpec = tween<Float>(
        durationMillis = 100,
        easing = FastOutSlowInEasing
    )

    val SliderExpand: EnterTransition = fadeIn(
        animationSpec = tween(150, easing = FastOutSlowInEasing)
    ) + expandVertically(
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = 780f
        )
    )

    val SliderCollapse: ExitTransition = fadeOut(
        animationSpec = tween(110, easing = FastOutSlowInEasing)
    ) + shrinkVertically(
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = 860f
        )
    )

    val BarEnter: EnterTransition = fadeIn(
        animationSpec = tween(140, easing = FastOutSlowInEasing)
    ) + slideInVertically(
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = 760f
        ),
        initialOffsetY = { it / 2 }
    )

    val BarExit: ExitTransition = fadeOut(
        animationSpec = tween(100, easing = FastOutSlowInEasing)
    ) + slideOutVertically(
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = 880f
        ),
        targetOffsetY = { it / 2 }
    )

    fun fastStageTransform(): ContentTransform {
        return (fadeIn(tween(150, easing = FastOutSlowInEasing)) +
            slideInVertically(tween(160, easing = FastOutSlowInEasing)) { it / 16 }) togetherWith
            (fadeOut(tween(100, easing = FastOutSlowInEasing)))
    }

    fun digitTickTransform(): ContentTransform {
        return (fadeIn(tween(120, easing = FastOutSlowInEasing)) +
            slideInVertically(tween(140, easing = FastOutSlowInEasing)) { it / 4 }) togetherWith
            (fadeOut(tween(90, easing = FastOutSlowInEasing)) +
                slideOutVertically(tween(120, easing = FastOutSlowInEasing)) { -it / 4 })
    }
}
