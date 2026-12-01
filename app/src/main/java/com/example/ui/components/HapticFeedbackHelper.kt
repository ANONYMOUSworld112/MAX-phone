package com.example.ui.components

import android.os.Build
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView

/**
 * Provides subtle tactile haptic feedback triggers for voice input button presses
 * and AI command processing transitions.
 */
class VoiceHapticController(
    private val view: View,
    private val hapticFeedback: HapticFeedback
) {
    /**
     * Crisp, subtle tactile tap when the user presses a voice input button or orb.
     */
    fun onVoiceInputPressed() {
        runCatching {
            val performed = view.performHapticFeedback(
                HapticFeedbackConstants.KEYBOARD_TAP,
                HapticFeedbackConstants.FLAG_IGNORE_VIEW_SETTING
            )
            if (!performed) {
                hapticFeedback.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            }
        }.onFailure {
            runCatching {
                hapticFeedback.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            }
        }
    }

    /**
     * Subtle confirmation pulse when MAX transitions into processing a voice or text command.
     */
    fun onAiProcessingStarted() {
        runCatching {
            val constant = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                HapticFeedbackConstants.CONTEXT_CLICK
            } else {
                HapticFeedbackConstants.CLOCK_TICK
            }
            val performed = view.performHapticFeedback(
                constant,
                HapticFeedbackConstants.FLAG_IGNORE_VIEW_SETTING
            )
            if (!performed) {
                hapticFeedback.performHapticFeedback(HapticFeedbackType.LongPress)
            }
        }.onFailure {
            runCatching {
                hapticFeedback.performHapticFeedback(HapticFeedbackType.LongPress)
            }
        }
    }
}

@Composable
fun rememberVoiceHapticController(): VoiceHapticController {
    val view = LocalView.current
    val hapticFeedback = LocalHapticFeedback.current
    return remember(view, hapticFeedback) {
        VoiceHapticController(view = view, hapticFeedback = hapticFeedback)
    }
}

/**
 * Observes whether the AI is currently processing a command and triggers a subtle
 * haptic pulse once per transition from non-processing -> processing.
 */
@Composable
fun ObserveAiProcessingHapticEffect(isProcessing: Boolean) {
    val haptics = rememberVoiceHapticController()
    var wasProcessing by remember { mutableStateOf(isProcessing) }

    LaunchedEffect(isProcessing) {
        if (isProcessing && !wasProcessing) {
            haptics.onAiProcessingStarted()
        }
        wasProcessing = isProcessing
    }
}
