package me.rerere.tts.provider.providers

import android.content.Context
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import me.rerere.tts.model.AudioChunk
import me.rerere.tts.model.AudioFormat
import me.rerere.tts.model.TTSRequest
import me.rerere.tts.provider.TTSProvider
import me.rerere.tts.provider.TTSProviderException
import me.rerere.tts.provider.TTSProviderSetting
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.util.concurrent.TimeUnit

private const val TAG = "AniwaffleTTSProvider"
private const val DEFAULT_OUTPUT_FORMAT = "pcm_48000"
private val JSON_MEDIA_TYPE = "application/json".toMediaType()

/**
 * Aniwaffle 语音合成 (REST 整段合成)。
 *
 * [POST {baseUrl}/v1/tts], body 为 `{text, voice_id, output_format, model?}`。服务端一次性返回
 * 原始 PCM (16bit 小端) 或 AAC, 这里读完整个响应体再发出, 由 AudioPlayer 为 PCM 补 WAV 头。
 * 文本仍由 TextChunker 切分, 因此不会超过接口在早期访问阶段的 500 字符限制。
 *
 * 官方文档: https://aniwaffle.com/docs/api-tts
 */
class AniwaffleTTSProvider : TTSProvider<TTSProviderSetting.Aniwaffle> {
    private val httpClient = OkHttpClient.Builder()
        .readTimeout(120, TimeUnit.SECONDS)
        .build()

    override fun generateSpeech(
        context: Context,
        providerSetting: TTSProviderSetting.Aniwaffle,
        request: TTSRequest
    ): Flow<AudioChunk> = flow {
        val outputFormat = providerSetting.outputFormat.ifBlank { DEFAULT_OUTPUT_FORMAT }

        val requestBody = buildJsonObject {
            put("text", request.text)
            put("voice_id", providerSetting.voiceId)
            put("output_format", outputFormat)
            providerSetting.model.trim().takeIf { it.isNotEmpty() }?.let { put("model", it) }
        }

        Log.i(
            TAG,
            "generateSpeech: voice=${providerSetting.voiceId} format=$outputFormat length=${request.text.length}"
        )

        val httpRequest = Request.Builder()
            .url("${providerSetting.baseUrl.trimEnd('/')}/v1/tts")
            .addHeader("Authorization", "Bearer ${providerSetting.apiKey}")
            .post(requestBody.toString().toRequestBody(JSON_MEDIA_TYPE))
            .build()

        val (audioBytes, audioFormat) = httpClient.newCall(httpRequest).execute().use { response ->
            if (!response.isSuccessful) {
                val errorBody = runCatching { response.body.string() }.getOrNull().orEmpty()
                throw TTSProviderException(
                    message = "Aniwaffle TTS request failed: HTTP ${response.code} ${response.message}. body=$errorBody",
                    statusCode = response.code
                )
            }
            response.body.bytes() to if (outputFormat.startsWith("aac")) AudioFormat.AAC else AudioFormat.PCM
        }

        if (audioBytes.isEmpty()) {
            throw Exception("Aniwaffle TTS returned 0 bytes")
        }

        emit(
            AudioChunk(
                data = audioBytes,
                format = audioFormat,
                sampleRate = sampleRateOf(outputFormat),
                isLast = true,
                metadata = mapOf(
                    "provider" to "aniwaffle",
                    "voice" to providerSetting.voiceId,
                )
            )
        )
    }.flowOn(Dispatchers.IO)

    private fun sampleRateOf(outputFormat: String): Int? = when {
        outputFormat.startsWith("pcm_") -> outputFormat.removePrefix("pcm_").toIntOrNull()
        outputFormat.startsWith("aac_") -> outputFormat.removePrefix("aac_").substringBefore('_').toIntOrNull()
        else -> null
    }
}
