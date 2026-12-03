package com.example.platform

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.media.AudioDeviceInfo
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioRecord
import android.media.MediaRecorder
import android.media.audiofx.AcousticEchoCanceler
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong
import kotlin.math.sqrt

private const val SPEECH_TAG = "SpeechAndTts"

data class SpeechState(
    val isListening: Boolean = false,
    val isSpeaking: Boolean = false,
    val spokenText: String = "",
    val partialTranscript: String = "",
    val rmsLevel: Float = 0f,
    val errorMessage: String? = null
)

/**
 * Thread-safe main-looper wrapper around Android SpeechRecognizer, TextToSpeech (with completion
 * watchdogs so speaking state can never get stuck), and an optional AudioRecord voice-activity
 * monitor for hands-free barge-in interruption during Live mode.
 */
class SpeechAndTtsController(private val context: Context) {
    private val mainHandler = Handler(Looper.getMainLooper())
    private var speechRecognizer: SpeechRecognizer? = null
    private var tts: TextToSpeech? = null
    @Volatile
    private var ttsReady = false
    @Volatile
    private var ttsInitializing = false
    private var pendingSpeakRequest: Pair<String, String>? = null

    private val listenGeneration = AtomicLong(0L)
    private var activeUtteranceId: String? = null
    private var activeUtteranceCallback: (() -> Unit)? = null
    private var activeUtteranceFired = AtomicBoolean(false)
    private var ttsWatchdogRunnable: Runnable? = null

    private val bargeInRunning = AtomicBoolean(false)
    private var bargeInThread: Thread? = null

    @Volatile
    private var lastTtsFinishedAtUtc: Long = 0L
    private var lastRmsEmitUtc: Long = 0L
    private var lastEmittedRms: Float = 0f

    private val _speechState = MutableStateFlow(SpeechState())
    val speechState: StateFlow<SpeechState> = _speechState.asStateFlow()

    fun isTtsAudioStillActive(): Boolean {
        val speakingFlag = _speechState.value.isSpeaking
        val engineSpeaking = runCatching { tts?.isSpeaking == true }.getOrDefault(false)
        return speakingFlag || engineSpeaking
    }

    fun millisSinceLastTtsEnded(): Long {
        if (isTtsAudioStillActive()) return 0L
        val endedAt = lastTtsFinishedAtUtc
        if (endedAt <= 0L) return Long.MAX_VALUE
        return (System.currentTimeMillis() - endedAt).coerceAtLeast(0L)
    }

    /**
     * Lazily initializes TextToSpeech only when spoken feedback or Live voice output is actually needed,
     * keeping application startup and initial Compose frame rendering completely free of TTS binding overhead.
     */
    fun ensureTtsInitialized() {
        if (tts != null || ttsInitializing) return
        ttsInitializing = true
        runOnMain {
            if (tts != null) {
                ttsInitializing = false
                return@runOnMain
            }
            val created = runCatching {
                TextToSpeech(context.applicationContext) { status ->
                    ttsInitializing = false
                    ttsReady = (status == TextToSpeech.SUCCESS)
                    if (ttsReady) {
                        runCatching {
                            // Use USAGE_MEDIA so MAX speaks loudly through the main loudspeaker
                            // instead of routing to the quiet top earpiece receiver used for calls.
                            tts?.setAudioAttributes(
                                android.media.AudioAttributes.Builder()
                                    .setUsage(android.media.AudioAttributes.USAGE_MEDIA)
                                    .setContentType(android.media.AudioAttributes.CONTENT_TYPE_SPEECH)
                                    .build()
                            )
                        }
                        ensureLoudSpeakerRoute()
                        runCatching {
                            val res = tts?.setLanguage(Locale.forLanguageTag("en-IN"))
                            if (res == TextToSpeech.LANG_MISSING_DATA || res == TextToSpeech.LANG_NOT_SUPPORTED) {
                                tts?.language = Locale.US
                            }
                        }
                        tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                            override fun onStart(utteranceId: String?) {
                                _speechState.value = _speechState.value.copy(isSpeaking = true)
                            }

                            override fun onDone(utteranceId: String?) {
                                completeUtterance(utteranceId)
                            }

                            @Deprecated("Deprecated in Java")
                            override fun onError(utteranceId: String?) {
                                completeUtterance(utteranceId)
                            }

                            override fun onError(utteranceId: String?, errorCode: Int) {
                                completeUtterance(utteranceId)
                            }
                        })
                        val pending = pendingSpeakRequest
                        pendingSpeakRequest = null
                        if (pending != null && activeUtteranceId == pending.second && !activeUtteranceFired.get()) {
                            ensureLoudSpeakerRoute()
                            val res = runCatching {
                                tts?.speak(pending.first, TextToSpeech.QUEUE_FLUSH, createLoudSpeakerTtsBundle(), pending.second)
                            }.getOrDefault(TextToSpeech.ERROR)
                            if (res != TextToSpeech.SUCCESS) {
                                completeUtterance(pending.second)
                            }
                        }
                    } else {
                        pendingSpeakRequest = null
                    }
                }
            }.getOrNull()
            if (created == null) {
                ttsInitializing = false
            } else {
                tts = created
            }
        }
    }

    private fun runOnMain(block: () -> Unit) {
        if (Looper.myLooper() == Looper.getMainLooper()) {
            block()
        } else {
            mainHandler.post(block)
        }
    }

    fun startListening(
        onFinalResult: (String) -> Unit,
        onPartialResult: (String) -> Unit = {},
        onError: (errorCode: Int, message: String) -> Unit = { _, _ -> },
        onEnded: () -> Unit = {}
    ) {
        val wasSpeaking = isTtsAudioStillActive()
        stopSpeaking() // Barge-in cancels any spoken TTS immediately
        stopBargeInMonitor()

        val sessionToken = listenGeneration.incrementAndGet()
        val launchRecognizer = Runnable {
            if (sessionToken != listenGeneration.get()) return@Runnable
            if (isTtsAudioStillActive()) {
                // Double safety: never open recognizer while TTS engine still holds speaker output
                runCatching { tts?.stop() }
                lastTtsFinishedAtUtc = System.currentTimeMillis()
            }

            if (!SpeechRecognizer.isRecognitionAvailable(context)) {
                val msg = "Speech recognition service is unavailable on this device. You can type your command instead."
                _speechState.value = SpeechState(isListening = false, errorMessage = msg)
                onError(SpeechRecognizer.ERROR_CLIENT, msg)
                onEnded()
                return@Runnable
            }

            destroyRecognizerOnMain()

            val recognizer = runCatching {
                SpeechRecognizer.createSpeechRecognizer(context.applicationContext)
            }.getOrNull()

            if (recognizer == null) {
                val msg = "Could not start the microphone recognizer. Please try again."
                _speechState.value = SpeechState(isListening = false, errorMessage = msg)
                onError(SpeechRecognizer.ERROR_CLIENT, msg)
                onEnded()
                return@Runnable
            }

            speechRecognizer = recognizer
            var latestPartial = ""
            var callbackCompleted = false

            fun finishOnce() {
                if (!callbackCompleted) {
                    callbackCompleted = true
                    onEnded()
                }
            }

            recognizer.setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {
                    if (sessionToken != listenGeneration.get()) return
                    _speechState.value = SpeechState(isListening = true)
                }

                override fun onBeginningOfSpeech() {}

                override fun onRmsChanged(rmsdB: Float) {
                    if (sessionToken != listenGeneration.get()) return
                    val now = System.currentTimeMillis()
                    val normalized = ((rmsdB + 2f) / 12f).coerceIn(0f, 1f)
                    if (now - lastRmsEmitUtc >= 100L && kotlin.math.abs(normalized - lastEmittedRms) >= 0.08f) {
                        lastRmsEmitUtc = now
                        lastEmittedRms = normalized
                        _speechState.value = _speechState.value.copy(rmsLevel = normalized)
                    }
                }

                override fun onBufferReceived(buffer: ByteArray?) {}

                override fun onEndOfSpeech() {
                    if (sessionToken != listenGeneration.get()) return
                    _speechState.value = _speechState.value.copy(isListening = false, rmsLevel = 0f)
                }

                override fun onError(error: Int) {
                    if (sessionToken != listenGeneration.get()) return
                    if ((error == SpeechRecognizer.ERROR_NO_MATCH || error == SpeechRecognizer.ERROR_SPEECH_TIMEOUT) &&
                        latestPartial.length >= 2 &&
                        !isTtsAudioStillActive()
                    ) {
                        val salvaged = latestPartial.trim()
                        _speechState.value = SpeechState(isListening = false, partialTranscript = salvaged)
                        destroyRecognizerOnMain()
                        onFinalResult(salvaged)
                        finishOnce()
                        return
                    }

                    val msg = when (error) {
                        SpeechRecognizer.ERROR_NO_MATCH -> "Didn't catch that. Speak clearly and try again."
                        SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "No speech detected."
                        SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT ->
                            "Voice transcription requires speech service connectivity. You can type offline."
                        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Microphone permission is needed."
                        SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "Microphone was busy — retrying."
                        else -> "Voice capture interrupted (code $error)."
                    }
                    _speechState.value = SpeechState(isListening = false, errorMessage = msg)
                    destroyRecognizerOnMain()
                    onError(error, msg)
                    finishOnce()
                }

                override fun onResults(results: Bundle?) {
                    if (sessionToken != listenGeneration.get()) return
                    if (isTtsAudioStillActive()) {
                        destroyRecognizerOnMain()
                        finishOnce()
                        return
                    }
                    val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    val best = matches?.firstOrNull()?.trim().orEmpty().ifBlank { latestPartial.trim() }
                    _speechState.value = SpeechState(isListening = false, partialTranscript = best)
                    destroyRecognizerOnMain()
                    if (best.isNotBlank()) {
                        onFinalResult(best)
                    } else {
                        onError(SpeechRecognizer.ERROR_NO_MATCH, "Didn't catch that.")
                    }
                    finishOnce()
                }

                override fun onPartialResults(partialResults: Bundle?) {
                    if (sessionToken != listenGeneration.get()) return
                    if (isTtsAudioStillActive()) return
                    val partial = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.firstOrNull()?.trim().orEmpty()
                    if (partial.isNotBlank()) {
                        latestPartial = partial
                        _speechState.value = _speechState.value.copy(partialTranscript = partial)
                        onPartialResult(partial)
                    }
                }

                override fun onEvent(eventType: Int, params: Bundle?) {}
            })

            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault().toLanguageTag().ifBlank { "en-IN" })
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
                putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 1600L)
                putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 1300L)
            }

            runCatching {
                _speechState.value = SpeechState(isListening = true)
                recognizer.startListening(intent)
            }.onFailure { err ->
                Log.e(SPEECH_TAG, "startListening failed", err)
                val msg = err.localizedMessage ?: "Unable to open speech recognizer."
                _speechState.value = SpeechState(isListening = false, errorMessage = msg)
                destroyRecognizerOnMain()
                onError(SpeechRecognizer.ERROR_CLIENT, msg)
                finishOnce()
            }
        }

        if (wasSpeaking) {
            // Wait for hardware speaker buffer to drain after stopping TTS
            mainHandler.postDelayed(launchRecognizer, 380L)
        } else {
            runOnMain { launchRecognizer.run() }
        }
    }

    fun stopListening() {
        listenGeneration.incrementAndGet()
        runOnMain {
            destroyRecognizerOnMain()
            _speechState.value = _speechState.value.copy(isListening = false, rmsLevel = 0f)
        }
    }

    private fun destroyRecognizerOnMain() {
        val rec = speechRecognizer
        speechRecognizer = null
        if (rec != null) {
            runCatching { rec.stopListening() }
            runCatching { rec.cancel() }
            runCatching { rec.destroy() }
        }
    }

    fun speak(text: String, onDone: (() -> Unit)? = null) {
        val clean = text.trim()
        if (clean.isBlank()) {
            onDone?.invoke()
            return
        }
        // CRITICAL: Never keep SpeechRecognizer active while TTS is outputting audio,
        // otherwise the mic can capture MAX's own spoken output and loop back as user input.
        stopListening()
        cancelTtsWatchdog()
        val utteranceId = "max-tts-${System.currentTimeMillis()}"
        activeUtteranceId = utteranceId
        activeUtteranceCallback = onDone
        activeUtteranceFired.set(false)

        val wordCount = clean.split(Regex("\\s+")).size
        val startedAt = System.currentTimeMillis()
        val initialWatchdogMs = (wordCount * 620L + 4_500L).coerceIn(5_000L, 45_000L)
        val hardCapMs = 65_000L

        if (!ttsReady || tts == null) {
            ensureTtsInitialized()
        }

        if (ttsReady && tts != null) {
            pendingSpeakRequest = null
            ensureLoudSpeakerRoute()
            _speechState.value = _speechState.value.copy(isSpeaking = true, spokenText = clean)
            val res = runCatching {
                tts?.speak(clean, TextToSpeech.QUEUE_FLUSH, createLoudSpeakerTtsBundle(), utteranceId)
            }.getOrDefault(TextToSpeech.ERROR)

            if (res != TextToSpeech.SUCCESS) {
                completeUtterance(utteranceId)
            } else {
                lateinit var watchdog: Runnable
                watchdog = Runnable {
                    if (activeUtteranceId != utteranceId || activeUtteranceFired.get()) return@Runnable
                    val stillSpeaking = runCatching { tts?.isSpeaking == true }.getOrDefault(false)
                    val elapsed = System.currentTimeMillis() - startedAt
                    if (stillSpeaking && elapsed < hardCapMs) {
                        // Never cut off TTS early and open the mic while audio is still playing!
                        mainHandler.postDelayed(watchdog, 1_500L)
                    } else {
                        completeUtterance(utteranceId)
                    }
                }
                ttsWatchdogRunnable = watchdog
                mainHandler.postDelayed(watchdog, initialWatchdogMs)
            }
        } else {
            // Queue the utterance for immediate playback if TTS finishes binding, while keeping a fallback watchdog
            // so Live mode never hangs even on devices/emulators without a TTS engine.
            pendingSpeakRequest = clean to utteranceId
            _speechState.value = _speechState.value.copy(isSpeaking = true, spokenText = clean)
            val fallbackDelay = if (ttsInitializing) initialWatchdogMs else (wordCount * 160L + 1_000L).coerceIn(1_200L, 4_500L)
            lateinit var watchdog: Runnable
            watchdog = Runnable {
                if (activeUtteranceId != utteranceId || activeUtteranceFired.get()) return@Runnable
                val stillSpeaking = runCatching { tts?.isSpeaking == true }.getOrDefault(false)
                val elapsed = System.currentTimeMillis() - startedAt
                if (stillSpeaking && elapsed < hardCapMs) {
                    mainHandler.postDelayed(watchdog, 1_500L)
                } else {
                    completeUtterance(utteranceId)
                }
            }
            ttsWatchdogRunnable = watchdog
            mainHandler.postDelayed(watchdog, fallbackDelay)
        }
    }

    private fun completeUtterance(utteranceId: String?) {
        if (utteranceId != null && activeUtteranceId != null && utteranceId != activeUtteranceId) {
            return
        }
        if (!activeUtteranceFired.compareAndSet(false, true)) return
        cancelTtsWatchdog()
        pendingSpeakRequest = null
        lastTtsFinishedAtUtc = System.currentTimeMillis()
        val callback = activeUtteranceCallback
        activeUtteranceCallback = null
        activeUtteranceId = null
        _speechState.value = _speechState.value.copy(isSpeaking = false, spokenText = "")
        callback?.let { runOnMain { it() } }
    }

    private fun cancelTtsWatchdog() {
        ttsWatchdogRunnable?.let { mainHandler.removeCallbacks(it) }
        ttsWatchdogRunnable = null
    }

    fun stopSpeaking() {
        val wasSpeaking = isTtsAudioStillActive()
        cancelTtsWatchdog()
        pendingSpeakRequest = null
        activeUtteranceId = null
        activeUtteranceCallback = null
        activeUtteranceFired.set(true)
        runCatching { tts?.stop() }
        if (wasSpeaking) {
            lastTtsFinishedAtUtc = System.currentTimeMillis()
        }
        _speechState.value = _speechState.value.copy(isSpeaking = false, spokenText = "")
    }

    /**
     * Forces MAX voice output onto the loud main speakerphone (rather than the top earpiece used for phone calls)
     * whenever external headphones/Bluetooth audio are not connected.
     */
    @Suppress("DEPRECATION")
    fun ensureLoudSpeakerRoute() {
        runCatching {
            val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
            if (!isHeadsetOrExternalAudioConnected()) {
                if (audioManager.mode == AudioManager.MODE_IN_COMMUNICATION ||
                    audioManager.mode == AudioManager.MODE_IN_CALL
                ) {
                    audioManager.mode = AudioManager.MODE_NORMAL
                }
                if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
                    val commDevice = audioManager.communicationDevice
                    if (commDevice != null && commDevice.type == AudioDeviceInfo.TYPE_BUILTIN_EARPIECE) {
                        val speakerDevice = audioManager.availableCommunicationDevices.firstOrNull {
                            it.type == AudioDeviceInfo.TYPE_BUILTIN_SPEAKER
                        }
                        if (speakerDevice != null) {
                            audioManager.setCommunicationDevice(speakerDevice)
                        } else {
                            audioManager.clearCommunicationDevice()
                        }
                    }
                }
                if (!audioManager.isSpeakerphoneOn) {
                    audioManager.isSpeakerphoneOn = true
                }
            }
        }
    }

    private fun createLoudSpeakerTtsBundle(): Bundle = Bundle().apply {
        putInt(TextToSpeech.Engine.KEY_PARAM_STREAM, AudioManager.STREAM_MUSIC)
        putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, 1.0f)
    }

    /**
     * Returns true when audio output is routed to wired headphones, USB headset, or Bluetooth
     * earpiece rather than the built-in phone loudspeaker. When on loudspeaker, acoustic bleed
     * from TTS output into the microphone would falsely trigger hands-free barge-in.
     */
    fun isHeadsetOrExternalAudioConnected(): Boolean {
        return runCatching {
            val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
                ?: return false
            val outputs = audioManager.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
            outputs.any { device ->
                when (device.type) {
                    AudioDeviceInfo.TYPE_WIRED_HEADSET,
                    AudioDeviceInfo.TYPE_WIRED_HEADPHONES,
                    AudioDeviceInfo.TYPE_BLUETOOTH_SCO,
                    AudioDeviceInfo.TYPE_BLUETOOTH_A2DP,
                    AudioDeviceInfo.TYPE_USB_HEADSET,
                    AudioDeviceInfo.TYPE_BLE_HEADSET -> true
                    else -> false
                }
            }
        }.getOrDefault(false)
    }

    /**
     * Lightweight concurrent Voice Activity Detector (VAD) while MAX is processing or speaking.
     * When [requireHeadsetForTtsEchoSafety] is true (during active TTS playback), the monitor
     * only opens if headphones/Bluetooth audio are connected so loudspeaker TTS playback NEVER
     * leaks into the mic and causes MAX to listen to its own voice.
     */
    @SuppressLint("MissingPermission")
    fun startBargeInMonitor(
        graceDelayMs: Long = 550L,
        rmsThreshold: Double = 2800.0,
        requireHeadsetForTtsEchoSafety: Boolean = false,
        onSpeechDetected: () -> Unit
    ) {
        stopBargeInMonitor()
        if (requireHeadsetForTtsEchoSafety && !isHeadsetOrExternalAudioConnected()) {
            return
        }
        if (!bargeInRunning.compareAndSet(false, true)) return

        val thread = Thread({
            var recorder: AudioRecord? = null
            var echoCanceler: AcousticEchoCanceler? = null
            try {
                Thread.sleep(graceDelayMs)
                if (!bargeInRunning.get()) return@Thread

                val sampleRate = 16_000
                val minBuf = AudioRecord.getMinBufferSize(
                    sampleRate,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT
                )
                if (minBuf <= 0) return@Thread

                recorder = runCatching {
                    AudioRecord(
                        MediaRecorder.AudioSource.VOICE_RECOGNITION,
                        sampleRate,
                        AudioFormat.CHANNEL_IN_MONO,
                        AudioFormat.ENCODING_PCM_16BIT,
                        minBuf * 2
                    )
                }.getOrNull()?.takeIf { it.state == AudioRecord.STATE_INITIALIZED }
                    ?: runCatching {
                        AudioRecord(
                            MediaRecorder.AudioSource.MIC,
                            sampleRate,
                            AudioFormat.CHANNEL_IN_MONO,
                            AudioFormat.ENCODING_PCM_16BIT,
                            minBuf * 2
                        )
                    }.getOrNull()?.takeIf { it.state == AudioRecord.STATE_INITIALIZED }

                if (recorder == null) return@Thread

                if (AcousticEchoCanceler.isAvailable()) {
                    echoCanceler = runCatching {
                        AcousticEchoCanceler.create(recorder.audioSessionId)?.apply {
                            enabled = true
                        }
                    }.getOrNull()
                }

                val buffer = ShortArray(1024)
                recorder.startRecording()
                var consecutiveLoudFrames = 0

                while (bargeInRunning.get() && !Thread.currentThread().isInterrupted) {
                    val read = recorder.read(buffer, 0, buffer.size)
                    if (read > 0) {
                        var sumSquares = 0.0
                        for (i in 0 until read) {
                            val s = buffer[i].toDouble()
                            sumSquares += s * s
                        }
                        val rms = sqrt(sumSquares / read.toDouble())
                        if (rms >= rmsThreshold) {
                            consecutiveLoudFrames++
                            if (consecutiveLoudFrames >= 4) {
                                bargeInRunning.set(false)
                                runOnMain { onSpeechDetected() }
                                break
                            }
                        } else {
                            consecutiveLoudFrames = 0
                        }
                    } else {
                        Thread.sleep(40L)
                    }
                }
            } catch (_: InterruptedException) {
                // Clean cancellation
            } catch (e: Exception) {
                Log.d(SPEECH_TAG, "Barge-in monitor unavailable on this audio hardware: ${e.localizedMessage}")
            } finally {
                bargeInRunning.set(false)
                runCatching { echoCanceler?.release() }
                runCatching { recorder?.stop() }
                runCatching { recorder?.release() }
            }
        }, "max-barge-in-vad").apply {
            isDaemon = true
        }
        bargeInThread = thread
        thread.start()
    }

    fun stopBargeInMonitor() {
        bargeInRunning.set(false)
        bargeInThread?.interrupt()
        bargeInThread = null
    }

    fun clearError() {
        _speechState.value = _speechState.value.copy(errorMessage = null)
    }

    fun release() {
        stopBargeInMonitor()
        stopListening()
        stopSpeaking()
        runCatching { tts?.shutdown() }
        tts = null
    }
}
