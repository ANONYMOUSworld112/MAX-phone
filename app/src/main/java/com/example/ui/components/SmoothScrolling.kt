package com.example.ui.components

import androidx.compose.animation.core.AnimationState
import androidx.compose.animation.core.DecayAnimationSpec
import androidx.compose.animation.core.animateDecay
import androidx.compose.animation.core.exponentialDecay
import androidx.compose.foundation.gestures.FlingBehavior
import androidx.compose.foundation.gestures.ScrollScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import kotlin.math.abs

/**
 * High-fluidity, low-friction fling behavior tuned for 120Hz/60Hz smooth scrolling
 * across MAX's "Obsidian Content Dark" lists and feeds.
 */
@Composable
fun rememberSmoothFlingBehavior(
    frictionMultiplier: Float = 0.78f
): FlingBehavior {
    val decaySpec: DecayAnimationSpec<Float> = remember(frictionMultiplier) {
        exponentialDecay(
            frictionMultiplier = frictionMultiplier,
            absVelocityThreshold = 0.35f
        )
    }
    return remember(decaySpec) {
        SmoothDecayFlingBehavior(decaySpec)
    }
}

private class SmoothDecayFlingBehavior(
    private val flingDecay: DecayAnimationSpec<Float>
) : FlingBehavior {
    override suspend fun ScrollScope.performFling(initialVelocity: Float): Float {
        if (abs(initialVelocity) <= 1f) return initialVelocity
        var velocityLeft = initialVelocity
        var lastValue = 0f
        AnimationState(
            initialValue = 0f,
            initialVelocity = initialVelocity
        ).animateDecay(flingDecay) {
            val delta = value - lastValue
            val consumed = scrollBy(delta)
            lastValue = value
            velocityLeft = this.velocity
            if (abs(delta - consumed) > 0.5f) {
                this.cancelAnimation()
            }
        }
        return velocityLeft
    }
}
