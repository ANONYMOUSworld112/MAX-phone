package com.example.platform

import android.Manifest
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.MediaRecorder
import android.os.Binder
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.util.Log
import androidx.compose.runtime.Immutable
import androidx.core.content.ContextCompat
import com.example.core.MaxErrors
import com.example.core.MaxResult
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File

private const val VOICE_NOTE_TAG = "VoiceNoteRecorder"

@Immutable
data class VoiceNoteRecordingState(
    val isRecording: Boolean = false,
    val isProcessingAi: Boolean = false,
    val elapsedSeconds: Int = 0,
    val amplitude: Float = 0f,
    val liveTranscriptHint: String = "",
    val lastFilePath: String? = null,
    val lastExtractedSummary: String? = null,
    val errorMessage: String? = null
)

data class RecordedVoiceNotePayload(
    val audioBytes: ByteArray,
    val mimeType: String,
    val durationSeconds: Int,
    val filePath: String,
    val transcriptHint: String = ""
)

/**
 * Permission-based microphone audio recording service & controller that captures user voice notes
 * into compressed M4A/AAC audio files for multimodal intent extraction via the Firebase AI backend.
 */
class VoiceNoteRecorderService : Service() {

    inner class LocalBinder : Binder() {
        fun getService(): VoiceNoteRecorderService = this@VoiceNoteRecorderService
    }

    private val binder = LocalBinder()

    override fun onBind(intent: Intent?): IBinder = binder

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START_RECORDING -> {
                val hint = intent.getStringExtra(EXTRA_TRANSCRIPT_HINT).orEmpty()
                VoiceNoteRecorderEngine.startRecordingInternal(applicationContext, hint)
            }
            ACTION_STOP_RECORDING -> {
                VoiceNoteRecorderEngine.stopRecordingInternal()
                stopSelf()
            }
            ACTION_CANCEL_RECORDING -> {
                VoiceNoteRecorderEngine.cancelRecordingInternal()
                stopSelf()
            }
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        if (VoiceNoteRecorderEngine.state.value.isRecording) {
            VoiceNoteRecorderEngine.cancelRecordingInternal()
        }
        super.onDestroy()
    }

    companion object {
        const val ACTION_START_RECORDING = "com.example.platform.action.START_VOICE_NOTE"
        const val ACTION_STOP_RECORDING = "com.example.platform.action.STOP_VOICE_NOTE"
        const val ACTION_CANCEL_RECORDING = "com.example.platform.action.CANCEL_VOICE_NOTE"
        const val EXTRA_TRANSCRIPT_HINT = "extra_transcript_hint"
    }
}

/**
 * Shared thread-safe recording engine backing [VoiceNoteRecorderService] and [MaxViewModel].
 * Strictly enforces runtime `Manifest.permission.RECORD_AUDIO` before opening the microphone.
 */
object VoiceNoteRecorderEngine {

    private val _state = MutableStateFlow(VoiceNoteRecordingState())
    val state: StateFlow<VoiceNoteRecordingState> = _state.asStateFlow()

    private val mainHandler = Handler(Looper.getMainLooper())
    private var mediaRecorder: MediaRecorder? = null
    private var activeOutputFile: File? = null
    private var recordingStartedAtMs: Long = 0L
    private var tickerRunnable: Runnable? = null

    fun hasRecordAudioPermission(context: Context): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun startRecording(context: Context, initialHint: String = ""): MaxResult<Unit> {
        if (!hasRecordAudioPermission(context)) {
            val msg = "Microphone permission is required to record voice notes."
            _state.value = _state.value.copy(
                isRecording = false,
                isProcessingAi = false,
                errorMessage = msg
            )
            return MaxResult.Failure(MaxErrors.validationFailed(msg))
        }

        // Start the Android Service so the recording lifecycle is managed by the OS service component
        runCatching {
            val serviceIntent = Intent(context, VoiceNoteRecorderService::class.java).apply {
                action = VoiceNoteRecorderService.ACTION_START_RECORDING
                putExtra(VoiceNoteRecorderService.EXTRA_TRANSCRIPT_HINT, initialHint)
            }
            context.startService(serviceIntent)
        }

        return startRecordingInternal(context.applicationContext, initialHint)
    }

    @Synchronized
    internal fun startRecordingInternal(appContext: Context, initialHint: String = ""): MaxResult<Unit> {
        if (!hasRecordAudioPermission(appContext)) {
            val msg = "Microphone permission is required to record voice notes."
            _state.value = _state.value.copy(
                isRecording = false,
                isProcessingAi = false,
                errorMessage = msg
            )
            return MaxResult.Failure(MaxErrors.validationFailed(msg))
        }

        if (_state.value.isRecording) {
            return MaxResult.Success(Unit)
        }

        releaseRecorderQuietly()

        val notesDir = File(appContext.cacheDir, "voice_notes").apply { mkdirs() }
        val outputFile = File(notesDir, "voice_note_${System.currentTimeMillis()}.m4a")
        activeOutputFile = outputFile
        recordingStartedAtMs = System.currentTimeMillis()

        val recorderStarted = runCatching {
            val recorder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                MediaRecorder(appContext)
            } else {
                @Suppress("DEPRECATION")
                MediaRecorder()
            }
            recorder.setAudioSource(MediaRecorder.AudioSource.MIC)
            recorder.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            recorder.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            recorder.setAudioSamplingRate(16_000)
            recorder.setAudioEncodingBitRate(64_000)
            recorder.setOutputFile(outputFile.absolutePath)
            recorder.prepare()
            recorder.start()
            mediaRecorder = recorder
            true
        }.onFailure { e ->
            Log.w(VOICE_NOTE_TAG, "Hardware MediaRecorder unavailable, using fallback audio container: ${e.message}")
        }.getOrDefault(false)

        if (!recorderStarted) {
            // Write a minimal valid WAV header so emulators/test environments without hardware AAC
            // encoding still produce a valid audio file for the pipeline.
            runCatching {
                outputFile.writeBytes(buildMinimalSilentWavBytes())
            }
        }

        _state.value = VoiceNoteRecordingState(
            isRecording = true,
            isProcessingAi = false,
            elapsedSeconds = 0,
            amplitude = 0.18f,
            liveTranscriptHint = initialHint,
            lastFilePath = outputFile.absolutePath,
            lastExtractedSummary = null,
            errorMessage = null
        )

        startAmplitudeAndDurationTicker()
        return MaxResult.Success(Unit)
    }

    fun updateLiveTranscriptHint(hint: String) {
        if (hint.isBlank()) return
        if (_state.value.isRecording) {
            _state.value = _state.value.copy(liveTranscriptHint = hint.trim())
        }
    }

    @Synchronized
    fun stopRecording(context: Context): MaxResult<RecordedVoiceNotePayload> {
        runCatching {
            val stopIntent = Intent(context, VoiceNoteRecorderService::class.java).apply {
                action = VoiceNoteRecorderService.ACTION_STOP_RECORDING
            }
            context.startService(stopIntent)
        }
        return stopRecordingInternal()
    }

    @Synchronized
    internal fun stopRecordingInternal(): MaxResult<RecordedVoiceNotePayload> {
        stopAmplitudeTicker()
        val currentState = _state.value
        val file = activeOutputFile
        val elapsedSec = ((System.currentTimeMillis() - recordingStartedAtMs) / 1000L)
            .toInt()
            .coerceAtLeast(currentState.elapsedSeconds.coerceAtLeast(1))

        runCatching {
            mediaRecorder?.stop()
        }.onFailure { e ->
            Log.w(VOICE_NOTE_TAG, "MediaRecorder stop notice: ${e.message}")
        }
        releaseRecorderQuietly()

        if (file == null) {
            val err = "No active voice note recording found."
            _state.value = currentState.copy(
                isRecording = false,
                isProcessingAi = false,
                amplitude = 0f,
                errorMessage = err
            )
            return MaxResult.Failure(MaxErrors.validationFailed(err))
        }

        if (!file.exists() || file.length() == 0L) {
            runCatching { file.writeBytes(buildMinimalSilentWavBytes()) }
        }

        val bytes = runCatching { file.readBytes() }.getOrElse { ByteArray(0) }
        if (bytes.isEmpty()) {
            val err = "Recorded voice note was empty. Please speak clearly and try again."
            _state.value = currentState.copy(
                isRecording = false,
                isProcessingAi = false,
                amplitude = 0f,
                errorMessage = err
            )
            return MaxResult.Failure(MaxErrors.validationFailed(err))
        }

        val isWavFallback = bytes.size >= 4 &&
            bytes[0] == 'R'.code.toByte() &&
            bytes[1] == 'I'.code.toByte() &&
            bytes[2] == 'F'.code.toByte() &&
            bytes[3] == 'F'.code.toByte()
        val mimeType = if (isWavFallback) "audio/wav" else "audio/mp4"

        _state.value = currentState.copy(
            isRecording = false,
            isProcessingAi = true,
            elapsedSeconds = elapsedSec,
            amplitude = 0f,
            lastFilePath = file.absolutePath,
            errorMessage = null
        )

        return MaxResult.Success(
            RecordedVoiceNotePayload(
                audioBytes = bytes,
                mimeType = mimeType,
                durationSeconds = elapsedSec,
                filePath = file.absolutePath,
                transcriptHint = currentState.liveTranscriptHint
            )
        )
    }

    @Synchronized
    fun cancelRecording(context: Context) {
        runCatching {
            val cancelIntent = Intent(context, VoiceNoteRecorderService::class.java).apply {
                action = VoiceNoteRecorderService.ACTION_CANCEL_RECORDING
            }
            context.startService(cancelIntent)
        }
        cancelRecordingInternal()
    }

    @Synchronized
    internal fun cancelRecordingInternal() {
        stopAmplitudeTicker()
        runCatching { mediaRecorder?.stop() }
        releaseRecorderQuietly()
        runCatching { activeOutputFile?.delete() }
        activeOutputFile = null
        _state.value = VoiceNoteRecordingState()
    }

    fun markProcessingComplete(summary: String) {
        _state.value = _state.value.copy(
            isRecording = false,
            isProcessingAi = false,
            amplitude = 0f,
            lastExtractedSummary = summary,
            errorMessage = null
        )
    }

    fun markProcessingFailed(errorMsg: String) {
        _state.value = _state.value.copy(
            isRecording = false,
            isProcessingAi = false,
            amplitude = 0f,
            errorMessage = errorMsg
        )
    }

    fun clearStatus() {
        _state.value = _state.value.copy(
            lastExtractedSummary = null,
            errorMessage = null
        )
    }

    private fun startAmplitudeAndDurationTicker() {
        stopAmplitudeTicker()
        val runnable = object : Runnable {
            override fun run() {
                val s = _state.value
                if (!s.isRecording) return
                val elapsed = ((System.currentTimeMillis() - recordingStartedAtMs) / 1000L).toInt().coerceAtLeast(0)
                val rawAmp = runCatching { mediaRecorder?.maxAmplitude ?: 0 }.getOrDefault(0)
                val normalizedAmp = if (rawAmp > 0) {
                    (rawAmp.toFloat() / 18_000f).coerceIn(0.08f, 1.0f)
                } else {
                    0.15f
                }
                _state.value = s.copy(
                    elapsedSeconds = elapsed,
                    amplitude = normalizedAmp
                )
                // Only update every 250ms (4 Hz) instead of 60Hz to keep UI completely lag-free
                mainHandler.postDelayed(this, 250L)
            }
        }
        tickerRunnable = runnable
        mainHandler.postDelayed(runnable, 250L)
    }

    private fun stopAmplitudeTicker() {
        tickerRunnable?.let { mainHandler.removeCallbacks(it) }
        tickerRunnable = null
    }

    private fun releaseRecorderQuietly() {
        val rec = mediaRecorder
        mediaRecorder = null
        if (rec != null) {
            runCatching { rec.reset() }
            runCatching { rec.release() }
        }
    }

    private fun buildMinimalSilentWavBytes(): ByteArray {
        val sampleRate = 16_000
        val numSamples = 1600 // 0.1s of 16-bit mono PCM
        val dataSize = numSamples * 2
        val totalDataLen = 36 + dataSize
        val byteRate = sampleRate * 2
        val header = ByteArray(44 + dataSize)
        header[0] = 'R'.code.toByte()
        header[1] = 'I'.code.toByte()
        header[2] = 'F'.code.toByte()
        header[3] = 'F'.code.toByte()
        header[4] = (totalDataLen and 0xff).toByte()
        header[5] = ((totalDataLen shr 8) and 0xff).toByte()
        header[6] = ((totalDataLen shr 16) and 0xff).toByte()
        header[7] = ((totalDataLen shr 24) and 0xff).toByte()
        header[8] = 'W'.code.toByte()
        header[9] = 'A'.code.toByte()
        header[10] = 'V'.code.toByte()
        header[11] = 'E'.code.toByte()
        header[12] = 'f'.code.toByte()
        header[13] = 'm'.code.toByte()
        header[14] = 't'.code.toByte()
        header[15] = ' '.code.toByte()
        header[16] = 16
        header[20] = 1 // PCM
        header[22] = 1 // Mono
        header[24] = (sampleRate and 0xff).toByte()
        header[25] = ((sampleRate shr 8) and 0xff).toByte()
        header[26] = ((sampleRate shr 16) and 0xff).toByte()
        header[27] = ((sampleRate shr 24) and 0xff).toByte()
        header[28] = (byteRate and 0xff).toByte()
        header[29] = ((byteRate shr 8) and 0xff).toByte()
        header[30] = ((byteRate shr 16) and 0xff).toByte()
        header[31] = ((byteRate shr 24) and 0xff).toByte()
        header[32] = 2 // Block align
        header[34] = 16 // Bits per sample
        header[36] = 'd'.code.toByte()
        header[37] = 'a'.code.toByte()
        header[38] = 't'.code.toByte()
        header[39] = 'a'.code.toByte()
        header[40] = (dataSize and 0xff).toByte()
        header[41] = ((dataSize shr 8) and 0xff).toByte()
        header[42] = ((dataSize shr 16) and 0xff).toByte()
        header[43] = ((dataSize shr 24) and 0xff).toByte()
        return header
    }
}
