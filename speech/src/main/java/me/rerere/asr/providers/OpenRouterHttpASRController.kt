package me.rerere.asr.providers

import android.annotation.SuppressLint
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import me.rerere.asr.ASRController
import me.rerere.asr.ASRProviderSetting
import me.rerere.asr.ASRState
import me.rerere.asr.ASRStatus
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

/**
 * HTTP-based audio transcription controller for OpenRouter.
 * Records audio and sends it to the transcription API via HTTP POST.
 */
class OpenRouterHttpASRController(
    private val provider: ASRProviderSetting.OpenRouter,
    private val httpClient: OkHttpClient,
    private val scope: CoroutineScope,
) : ASRController {
    private var recorderJob: Job? = null
    private var audioRecord: AudioRecord? = null
    private var isRecording = false

    private val _state = MutableStateFlow(ASRState(isAvailable = true))
    override val state: StateFlow<ASRState> = _state.asStateFlow()

    private val TAG = "OpenRouterHttpASR"

    private var onTranscriptChange: ((String) -> Unit)? = null

    override fun start(onTranscriptChange: (String) -> Unit) {
        this.onTranscriptChange = onTranscriptChange
        _state.value = ASRState(status = ASRStatus.Listening)
        startRecorder()
    }

    override fun stop() {
        stopRecorder()
        _state.value = ASRState(status = ASRStatus.Idle)
    }

    override fun dispose() {
        stopRecorder()
        _state.value = ASRState()
    }

    override fun pauseCapture() {
        // HTTP-based ASR doesn't support pause; do nothing
    }

    @SuppressLint("MissingPermission")
    private fun startRecorder() {
        val sampleRate = provider.sampleRate
        val minBufferSize = AudioRecord.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        )
        val bufferSize = minBufferSize.coerceAtLeast(sampleRate / 10 * 2).coerceAtLeast(4096)

        audioRecord = AudioRecord(
            MediaRecorder.AudioSource.VOICE_COMMUNICATION,
            sampleRate,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
            bufferSize * 2
        )

        if (audioRecord?.state != AudioRecord.STATE_INITIALIZED) {
            Log.e(TAG, "AudioRecord initialization failed")
            return
        }

        audioRecord?.startRecording()
        isRecording = true

        recorderJob = scope.launch(Dispatchers.IO) {
            val tempFile = File.createTempFile("asr_recording_", ".pcm")
            tempFile.deleteOnExit()

            try {
                val buffer = ByteArray(bufferSize)
                val outputStream = FileOutputStream(tempFile)
                var totalBytes = 0L

                while (isActive && isRecording) {
                    val read = audioRecord?.read(buffer, 0, buffer.size) ?: 0
                    if (read > 0) {
                        outputStream.write(buffer, 0, read)
                        totalBytes += read
                    } else if (read < 0) {
                        throw IllegalStateException("AudioRecord read error: $read")
                    }
                    delay(10)
                }

                outputStream.close()

                if (totalBytes > 0) {
                    sendTranscription(tempFile)
                }
            } catch (e: Exception) {
                Log.e(TAG, "Recording failed", e)
                tempFile.delete()
            }
        }
    }

    private fun stopRecorder() {
        isRecording = false
        recorderJob?.cancel()
        recorderJob = null
        try {
            audioRecord?.stop()
        } catch (e: Exception) {
            Log.w(TAG, "Error stopping AudioRecord", e)
        }
        audioRecord?.release()
        audioRecord = null
    }

    private fun sendTranscription(audioFile: File) {
        scope.launch(Dispatchers.IO) {
            try {
                val fileName = "recording_${UUID.randomUUID()}.wav"

                val requestBody = MultipartBody.Builder()
                    .setType(MultipartBody.FORM)
                    .addFormDataPart(
                        "file",
                        fileName,
                        audioFile.readBytes().toRequestBody("audio/wav".toMediaType())
                    )
                    .addFormDataPart("model", provider.model)
                    .let { body ->
                        if (provider.language.isNotBlank()) {
                            body.addFormDataPart("language", provider.language)
                        }
                        body
                    }
                    .build()

                val request = Request.Builder()
                    .url("${provider.baseUrl}/v1/audio/transcriptions")
                    .addHeader("Authorization", "Bearer ${provider.apiKey}")
                    .post(requestBody)
                    .build()

                val response = httpClient.newCall(request).execute()

                if (!response.isSuccessful) {
                    Log.e(TAG, "Transcription API error: ${response.code} ${response.message}")
                    onTranscriptChange?.invoke("")
                    return@launch
                }

                val responseBody = response.body?.string()
                if (responseBody != null) {
                    val result = JSONObject(responseBody)
                    val text = result.optString("text", "")
                    onTranscriptChange?.invoke(text)
                }
            } catch (e: Exception) {
                Log.e(TAG, "Transcription request failed", e)
                onTranscriptChange?.invoke("")
            }
        }
    }
}