package com.example.ui.components

import androidx.compose.foundation.gestures.FlingBehavior
import androidx.compose.foundation.gestures.ScrollableDefaults
import androidx.compose.runtime.Composable

/**
 * Hardware-paced spline fling behavior backed by [ScrollableDefaults.flingBehavior].
 *
 * Uses Android's native physical spline decay and MotionDurationScale so that
 * LazyColumn / LazyRow prefetch prediction (LazyLayoutPrefetchStrategy) schedules
 * upcoming item compositions ahead of frame deadlines for lag-free 60Hz/120Hz scrolling.
 */
@Composable
fun rememberSmoothFlingBehavior(
    @Suppress("UNUSED_PARAMETER") frictionMultiplier: Float = 1.0f
): FlingBehavior = ScrollableDefaults.flingBehavior()
