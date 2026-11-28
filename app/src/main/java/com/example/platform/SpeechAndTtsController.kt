package com.example.platform

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale

data class SpeechState(
    val isListening: Boolean = false,
    val isSpeaking: Boolean = false,
    val spokenText: String = "",
    val partialTranscript: String = "",
    val rmsLevel: Float = 0f,
    val errorMessage: String? = null
)

class SpeechAndTtsController(private val context: Context) {
    private var speechRecognizer: SpeechRecognizer? = null
    private var tts: TextToSpeech? = null
    private var ttsReady = false

    private val _speechState = MutableStateFlow(SpeechState())
    val speechState: StateFlow<SpeechState> = _speechState.asStateFlow()

    init {
        tts = TextToSpeech(context.applicationContext) { status ->
            ttsReady = (status == TextToSpeech.SUCCESS)
            if (ttsReady) {
                tts?.language = Locale("en", "IN")
                tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) {
                        _speechState.value = _speechState.value.copy(isSpeaking = true)
                    }

                    override fun onDone(utteranceId: String?) {
                        _speechState.value = _speechState.value.copy(isSpeaking = false, spokenText = "")
                    }

                    @Deprecated("Deprecated in Java")
                    override fun onError(utteranceId: String?) {
                        _speechState.value = _speechState.value.copy(isSpeaking = false, spokenText = "")
                    }

                    override fun onError(utteranceId: String?, errorCode: Int) {
                        _speechState.value = _speechState.value.copy(isSpeaking = false, spokenText = "")
                    }
                })
            }
        }
    }

    fun startListening(onFinalResult: (String) -> Unit) {
        stopSpeaking() // Barge-in cancels any spoken TTS immediately
        if (!SpeechRecognizer.isRecognitionAvailable(context)) {
            _speechState.value = SpeechState(
                isListening = false,
                errorMessage = "Speech recognition service is unavailable on this device. You can type your command instead."
            )
            return
        }

        stopListening()
        val recognizer = SpeechRecognizer.createSpeechRecognizer(context)
        speechRecognizer = recognizer

        recognizer.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {
                _speechState.value = SpeechState(isListening = true)
            }

            override fun onBeginningOfSpeech() {}

            override fun onRmsChanged(rmsdB: Float) {
                val normalized = ((rmsdB + 2f) / 12f).coerceIn(0f, 1f)
                _speechState.value = _speechState.value.copy(rmsLevel = normalized)
            }

            override fun onBufferReceived(buffer: ByteArray?) {}

            override fun onEndOfSpeech() {
                _speechState.value = _speechState.value.copy(isListening = false, rmsLevel = 0f)
            }

            override fun onError(error: Int) {
                val msg = when (error) {
                    SpeechRecognizer.ERROR_NO_MATCH -> "Didn't catch that. Tap the mic and try again."
                    SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "No speech detected."
                    SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT ->
                        "Voice transcription requires speech service connectivity. You can type offline."
                    SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Microphone permission is needed."
                    else -> "Voice capture interrupted (code $error)."
                }
                _speechState.value = SpeechState(isListening = false, errorMessage = msg)
            }

            override fun onResults(results: Bundle?) {
                val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                val best = matches?.firstOrNull()?.trim().orEmpty()
                _speechState.value = SpeechState(isListening = false, partialTranscript = best)
                if (best.isNotBlank()) {
                    onFinalResult(best)
                }
            }

            override fun onPartialResults(partialResults: Bundle?) {
                val partial = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.firstOrNull().orEmpty()
                if (partial.isNotBlank()) {
                    _speechState.value = _speechState.value.copy(partialTranscript = partial)
                }
            }

            override fun onEvent(eventType: Int, params: Bundle?) {}
        })

        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "en-IN")
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
        }
        recognizer.startListening(intent)
    }

    fun stopListening() {
        runCatching {
            speechRecognizer?.stopListening()
            speechRecognizer?.cancel()
            speechRecognizer?.destroy()
        }
        speechRecognizer = null
        _speechState.value = _speechState.value.copy(isListening = false, rmsLevel = 0f)
    }

    fun speak(text: String) {
        val clean = text.trim()
        if (clean.isBlank()) return
        if (ttsReady) {
            _speechState.value = _speechState.value.copy(isSpeaking = true, spokenText = clean)
            val res = tts?.speak(clean, TextToSpeech.QUEUE_FLUSH, null, "max-tts-${System.currentTimeMillis()}")
            if (res != TextToSpeech.SUCCESS) {
                _speechState.value = _speechState.value.copy(isSpeaking = false, spokenText = "")
            }
        }
    }

    fun stopSpeaking() {
        tts?.stop()
        _speechState.value = _speechState.value.copy(isSpeaking = false, spokenText = "")
    }

    fun clearError() {
        _speechState.value = _speechState.value.copy(errorMessage = null)
    }

    fun release() {
        stopListening()
        stopSpeaking()
        tts?.shutdown()
        tts = null
    }
}
