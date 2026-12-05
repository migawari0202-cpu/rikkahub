package me.rerere.rikkahub.ui.pages.setting.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import me.rerere.asr.ASRProviderSetting
import me.rerere.rikkahub.R
import me.rerere.rikkahub.ui.components.ui.CardGroup
import me.rerere.rikkahub.ui.components.ui.CardGroupScope
import me.rerere.rikkahub.ui.components.ui.CardGroupValue
import me.rerere.rikkahub.ui.components.ui.switchItem
import me.rerere.ui.components.OutlinedNumberInput
import me.rerere.ui.components.SelectTextField

val ASRProviderSetting.typeName: String
    get() = when (this) {
        is ASRProviderSetting.OpenAIRealtime -> "OpenAI Realtime"
        is ASRProviderSetting.OpenRouter -> "OpenRouter"
        is ASRProviderSetting.DashScope -> "DashScope"
        is ASRProviderSetting.Volcengine -> "Volcengine"
        is ASRProviderSetting.MiMo -> "MiMo"
        is ASRProviderSetting.Step -> "Step"
        is ASRProviderSetting.DeepSeek -> "DeepSeek"
    }

@Composable
fun ASRProviderConfigure(
    setting: ASRProviderSetting,
    modifier: Modifier = Modifier,
    onValueChange: (ASRProviderSetting) -> Unit
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(16.dp),
        modifier = modifier.verticalScroll(rememberScrollState())
    ) {
        CardGroup {
            // 邀ｻ蝙句惠譁ｰ蟒ｺ譌ｶ騾牙ｮ夲ｼ御ｹ句錘荳崎・謾ｹ
            item(
                headlineContent = { Text(stringResource(R.string.setting_asr_configure_provider_type)) },
                supportingContent = { Text(stringResource(R.string.setting_asr_configure_provider_type_desc)) },
                trailingContent = { CardGroupValue(setting.typeName) },
            )

            formItem(
                headlineContent = { Text(stringResource(R.string.setting_asr_configure_name)) },
                supportingContent = { Text(stringResource(R.string.setting_asr_configure_name_desc)) }
            ) {
                OutlinedTextField(
                    value = setting.name,
                    onValueChange = { onValueChange(setting.copyProvider(name = it)) },
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = { Text("OpenAI Realtime") }
                )
            }
        }

        CardGroup {
            when (setting) {
                is ASRProviderSetting.OpenAIRealtime -> openAIRealtimeASRItems(setting, onValueChange)
                is ASRProviderSetting.OpenRouter -> openRouterASRItems(setting, onValueChange)
                is ASRProviderSetting.DashScope -> dashScopeASRItems(setting, onValueChange)
                is ASRProviderSetting.Volcengine -> volcengineASRItems(setting, onValueChange)
                is ASRProviderSetting.MiMo -> miMoASRItems(setting, onValueChange)
                is ASRProviderSetting.Step -> stepASRItems(setting, onValueChange)
                is ASRProviderSetting.DeepSeek -> deepSeekASRItems(setting, onValueChange)
            }
        }
    }
}

private fun CardGroupScope.openAIRealtimeASRItems(
    setting: ASRProviderSetting,
    onValueChange: (ASRProviderSetting) -> Unit
) {
    // Helper to extract OpenAIRealtime-like properties
    val apiKey = when (setting) {
        is ASRProviderSetting.OpenAIRealtime -> setting.apiKey
        else -> throw IllegalArgumentException("Unsupported provider type")
    }
    val websocketUrl = when (setting) {
        is ASRProviderSetting.OpenAIRealtime -> setting.websocketUrl
        else -> throw IllegalArgumentException("Unsupported provider type")
    }
    val model = when (setting) {
        is ASRProviderSetting.OpenAIRealtime -> setting.model
        else -> throw IllegalArgumentException("Unsupported provider type")
    }
    val language = when (setting) {
        is ASRProviderSetting.OpenAIRealtime -> setting.language
        else -> throw IllegalArgumentException("Unsupported provider type")
    }
    val prompt = when (setting) {
        is ASRProviderSetting.OpenAIRealtime -> setting.prompt
        else -> throw IllegalArgumentException("Unsupported provider type")
    }
    val sampleRate = when (setting) {
        is ASRProviderSetting.OpenAIRealtime -> setting.sampleRate
        else -> throw IllegalArgumentException("Unsupported provider type")
    }
    val vadThreshold = when (setting) {
        is ASRProviderSetting.OpenAIRealtime -> setting.vadThreshold
        else -> throw IllegalArgumentException("Unsupported provider type")
    }
    val prefixPaddingMs = when (setting) {
        is ASRProviderSetting.OpenAIRealtime -> setting.prefixPaddingMs
        else -> throw IllegalArgumentException("Unsupported provider type")
    }
    val silenceDurationMs = when (setting) {
        is ASRProviderSetting.OpenAIRealtime -> setting.silenceDurationMs
        else -> throw IllegalArgumentException("Unsupported provider type")
    }

    formItem(
        headlineContent = { Text(stringResource(R.string.setting_asr_configure_api_key)) },
        supportingContent = { Text(stringResource(R.string.setting_asr_configure_openai_api_key_desc)) }
    ) {
        OutlinedTextField(
            value = apiKey,
            onValueChange = { onValueChange(when (setting) {
                is ASRProviderSetting.OpenAIRealtime -> setting.copy(apiKey = it)
                else -> setting
            }) },
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text("sk-...") }
        )
    }

    formItem(
        headlineContent = { Text(stringResource(R.string.setting_asr_configure_websocket_url)) },
        supportingContent = { Text(stringResource(R.string.setting_asr_configure_openai_websocket_desc)) }
    ) {
        OutlinedTextField(
            value = websocketUrl,
            onValueChange = { onValueChange(when (setting) {
                is ASRProviderSetting.OpenAIRealtime -> setting.copy(websocketUrl = it)
                else -> setting
            }) },
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text("wss://your-router.example.com/v1/realtime") }
        )
    }

    formItem(
        headlineContent = { Text(stringResource(R.string.setting_asr_configure_model)) },
        supportingContent = { Text(stringResource(R.string.setting_asr_configure_model_desc)) }
    ) {
        OutlinedTextField(
            value = model,
            onValueChange = { onValueChange(when (setting) {
                is ASRProviderSetting.OpenAIRealtime -> setting.copy(model = it)
                else -> setting
            }) },
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text("gpt-4o-transcribe") }
        )
    }

    formItem(
        headlineContent = { Text(stringResource(R.string.setting_asr_configure_language)) },
        supportingContent = { Text(stringResource(R.string.setting_asr_configure_language_iso_desc)) }
    ) {
        OutlinedTextField(
            value = language,
            onValueChange = { onValueChange(when (setting) {
                is ASRProviderSetting.OpenAIRealtime -> setting.copy(language = it)
                else -> setting
            }) },
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text("auto") }
        )
    }

    formItem(
        headlineContent = { Text(stringResource(R.string.setting_asr_configure_prompt)) },
        supportingContent = { Text(stringResource(R.string.setting_asr_configure_prompt_desc)) }
    ) {
        OutlinedTextField(
            value = prompt,
            onValueChange = { onValueChange(when (setting) {
                is ASRProviderSetting.OpenAIRealtime -> setting.copy(prompt = it)
                else -> setting
            }) },
            modifier = Modifier.fillMaxWidth(),
            minLines = 2,
            placeholder = { Text("Optional") }
        )
    }

    formItem(
        headlineContent = { Text(stringResource(R.string.setting_asr_configure_vad_threshold)) },
        supportingContent = { Text(stringResource(R.string.setting_asr_configure_vad_desc)) }
    ) {
        OutlinedNumberInput(
            value = vadThreshold,
            onValueChange = { value ->
                if (value in 0.0f..1.0f) {
                    onValueChange(when (setting) {
                        is ASRProviderSetting.OpenAIRealtime -> setting.copy(vadThreshold = value)
                        else -> setting
                    })
                }
            },
            modifier = Modifier.fillMaxWidth(),
            label = "VAD Threshold"
        )
    }

    formItem(
        headlineContent = { Text(stringResource(R.string.setting_asr_configure_prefix_padding)) },
        supportingContent = { Text(stringResource(R.string.setting_asr_configure_prefix_padding_desc)) }
    ) {
        OutlinedNumberInput(
            value = prefixPaddingMs,
            onValueChange = { value ->
                if (value in 0..2000) {
                    onValueChange(when (setting) {
                        is ASRProviderSetting.OpenAIRealtime -> setting.copy(prefixPaddingMs = value)
                        else -> setting
                    })
                }
            },
            modifier = Modifier.fillMaxWidth(),
            label = "Prefix Padding"
        )
    }

    formItem(
        headlineContent = { Text(stringResource(R.string.setting_asr_configure_silence_duration)) },
        supportingContent = { Text(stringResource(R.string.setting_asr_configure_silence_duration_desc)) }
    ) {
        OutlinedNumberInput(
            value = silenceDurationMs,
            onValueChange = { value ->
                if (value in 100..5000) {
                    onValueChange(when (setting) {
                        is ASRProviderSetting.OpenAIRealtime -> setting.copy(silenceDurationMs = value)
                        else -> setting
                    })
                }
            },
            modifier = Modifier.fillMaxWidth(),
            label = "Silence Duration"
        )
    }
}

private fun CardGroupScope.openRouterASRItems(
    setting: ASRProviderSetting.OpenRouter,
    onValueChange: (ASRProviderSetting) -> Unit
) {
    formItem(
        headlineContent = { Text(stringResource(R.string.setting_asr_configure_api_key)) },
        supportingContent = { Text(stringResource(R.string.setting_asr_configure_openai_api_key_desc)) }
    ) {
        OutlinedTextField(
            value = setting.apiKey,
            onValueChange = { onValueChange(setting.copy(apiKey = it)) },
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text("sk-...") }
        )
    }

    formItem(
        headlineContent = { Text(stringResource(R.string.setting_asr_configure_base_url)) },
        supportingContent = { Text("HTTP API 蝨ｰ蝮荳ｺ {Base URL}/v1/audio/transcriptions") }
    ) {
        OutlinedTextField(
            value = setting.baseUrl,
            onValueChange = { onValueChange(setting.copy(baseUrl = it)) },
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text("https://api.openrouter.ai") }
        )
    }

    formItem(
        headlineContent = { Text(stringResource(R.string.setting_asr_configure_model)) },
        supportingContent = { Text(stringResource(R.string.setting_asr_configure_model_desc)) }
    ) {
        OutlinedTextField(
            value = setting.model,
            onValueChange = { onValueChange(setting.copy(model = it)) },
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text("openai/gpt-4o-transcribe") }
        )
    }

    formItem(
        headlineContent = { Text(stringResource(R.string.setting_asr_configure_language)) },
        supportingContent = { Text(stringResource(R.string.setting_asr_configure_language_iso_desc)) }
    ) {
        OutlinedTextField(
            value = setting.language,
            onValueChange = { onValueChange(setting.copy(language = it)) },
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text("auto") }
        )
    }

    formItem(
        headlineContent = { Text(stringResource(R.string.setting_asr_configure_sample_rate)) },
        supportingContent = { Text("蠖暮浹驥・ｷ邇・ｼ・6000 Hz 蜊ｳ蜿ｯ貊｡雜ｳ隸・悪") }
    ) {
        SelectTextField(
            value = "${setting.sampleRate} Hz",
            options = OPENROUTER_ASR_SAMPLE_RATES,
            onOptionSelected = { onValueChange(setting.copy(sampleRate = it)) },
            readOnly = true,
            optionToString = { "$it Hz" },
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

private val OPENROUTER_ASR_SAMPLE_RATES = listOf(8000, 16000, 22050, 24000, 32000, 44100, 48000)

private fun CardGroupScope.dashScopeASRItems(
    setting: ASRProviderSetting.DashScope,
    onValueChange: (ASRProviderSetting) -> Unit
) {
    formItem(
        headlineContent = { Text(stringResource(R.string.setting_asr_configure_api_key)) },
        supportingContent = { Text(stringResource(R.string.setting_asr_configure_dashscope_api_key_desc)) }
    ) {
        OutlinedTextField(
            value = setting.apiKey,
            onValueChange = { onValueChange(setting.copy(apiKey = it)) },
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text("sk-...") }
        )
    }

    formItem(
        headlineContent = { Text(stringResource(R.string.setting_asr_configure_websocket_url)) },
        supportingContent = { Text(stringResource(R.string.setting_asr_configure_dashscope_websocket_desc)) }
    ) {
        OutlinedTextField(
            value = setting.websocketUrl,
            onValueChange = { onValueChange(setting.copy(websocketUrl = it)) },
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text("wss://dashscope.aliyuncs.com/api-ws/v1/realtime") }
        )
    }

    formItem(
        headlineContent = { Text(stringResource(R.string.setting_asr_configure_model)) },
        supportingContent = { Text(stringResource(R.string.setting_asr_configure_model_desc)) }
    ) {
        OutlinedTextField(
            value = setting.model,
            onValueChange = { onValueChange(setting.copy(model = it)) },
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text("qwen3-asr-flash-realtime-2026-02-10") }
        )
    }

    formItem(
        headlineContent = { Text(stringResource(R.string.setting_asr_configure_language)) },
        supportingContent = { Text(stringResource(R.string.setting_asr_configure_language_iso_desc)) }
    ) {
        OutlinedTextField(
            value = setting.language,
            onValueChange = { onValueChange(setting.copy(language = it)) },
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text("zh") }
        )
    }

    formItem(
        headlineContent = { Text(stringResource(R.string.setting_asr_configure_vad_threshold)) },
        supportingContent = { Text(stringResource(R.string.setting_asr_configure_dashscope_vad_desc)) }
    ) {
        OutlinedNumberInput(
            value = setting.vadThreshold,
            onValueChange = { value ->
                if (value in -1.0f..1.0f) {
                    onValueChange(setting.copy(vadThreshold = value))
                }
            },
            modifier = Modifier.fillMaxWidth(),
            label = "VAD Threshold"
        )
    }

    formItem(
        headlineContent = { Text(stringResource(R.string.setting_asr_configure_silence_duration)) },
        supportingContent = { Text(stringResource(R.string.setting_asr_configure_silence_duration_desc)) }
    ) {
        OutlinedNumberInput(
            value = setting.silenceDurationMs,
            onValueChange = { value ->
                if (value in 200..6000) {
                    onValueChange(setting.copy(silenceDurationMs = value))
                }
            },
            modifier = Modifier.fillMaxWidth(),
            label = "Silence Duration"
        )
    }
}

private fun CardGroupScope.volcengineASRItems(
    setting: ASRProviderSetting.Volcengine,
    onValueChange: (ASRProviderSetting) -> Unit
) {
    formItem(
        headlineContent = { Text(stringResource(R.string.setting_asr_configure_api_key)) },
        supportingContent = { Text(stringResource(R.string.setting_asr_configure_volcengine_api_key_desc)) }
    ) {
        OutlinedTextField(
            value = setting.apiKey,
            onValueChange = { onValueChange(setting.copy(apiKey = it)) },
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text("your-api-key") }
        )
    }

    formItem(
        headlineContent = { Text(stringResource(R.string.setting_asr_configure_websocket_url)) },
        supportingContent = { Text(stringResource(R.string.setting_asr_configure_volcengine_websocket_desc)) }
    ) {
        OutlinedTextField(
            value = setting.websocketUrl,
            onValueChange = { onValueChange(setting.copy(websocketUrl = it)) },
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text("wss://openspeech.bytedance.com/api/v3/sauc/bigmodel_async") }
        )
    }

    formItem(
        headlineContent = { Text(stringResource(R.string.setting_asr_configure_resource_id)) },
        supportingContent = { Text(stringResource(R.string.setting_asr_configure_resource_id_desc)) }
    ) {
        OutlinedTextField(
            value = setting.resourceId,
            onValueChange = { onValueChange(setting.copy(resourceId = it)) },
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text("volc.seedasr.sauc.duration") }
        )
    }

    formItem(
        headlineContent = { Text(stringResource(R.string.setting_asr_configure_language)) },
        supportingContent = { Text(stringResource(R.string.setting_asr_configure_language_code_desc)) }
    ) {
        OutlinedTextField(
            value = setting.language,
            onValueChange = { onValueChange(setting.copy(language = it)) },
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text("auto") }
        )
    }
    formItem(
        headlineContent = { Text(stringResource(R.string.setting_page_asr_silence_duration)) },
        supportingContent = { Text(stringResource(R.string.setting_page_asr_silence_duration_desc)) },
    ) {
        OutlinedNumberInput(
            value = setting.silenceDurationMs,
            onValueChange = { value ->
                if (value in 300..5000) onValueChange(setting.copy(silenceDurationMs = value))
            },
            modifier = Modifier.fillMaxWidth(),
            label = stringResource(R.string.setting_page_asr_milliseconds),
        )
    }

}

private fun CardGroupScope.miMoASRItems(
    setting: ASRProviderSetting.MiMo,
    onValueChange: (ASRProviderSetting) -> Unit
) {
    formItem(
        headlineContent = { Text(stringResource(R.string.setting_asr_configure_api_key)) },
        supportingContent = { Text(stringResource(R.string.setting_asr_configure_mimo_api_key_desc)) }
    ) {
        OutlinedTextField(
            value = setting.apiKey,
            onValueChange = { onValueChange(setting.copy(apiKey = it)) },
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text("sk-... or tp-...") }
        )
    }

    formItem(
        headlineContent = { Text(stringResource(R.string.setting_asr_configure_base_url)) },
        supportingContent = { Text(stringResource(R.string.setting_asr_configure_mimo_base_url_desc)) }
    ) {
        OutlinedTextField(
            value = setting.baseUrl,
            onValueChange = { onValueChange(setting.copy(baseUrl = it)) },
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text("https://api.xiaomimimo.com/v1") }
        )
    }

    formItem(
        headlineContent = { Text(stringResource(R.string.setting_asr_configure_model)) },
        supportingContent = { Text(stringResource(R.string.setting_asr_configure_mimo_model_desc)) }
    ) {
        OutlinedTextField(
            value = setting.model,
            onValueChange = { onValueChange(setting.copy(model = it)) },
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text("mimo-v2.5-asr") }
        )
    }

    formItem(
        headlineContent = { Text(stringResource(R.string.setting_asr_configure_language)) },
        supportingContent = { Text(stringResource(R.string.setting_asr_configure_mimo_language_desc)) }
    ) {
        OutlinedTextField(
            value = setting.language,
            onValueChange = { onValueChange(setting.copy(language = it)) },
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text("auto") }
        )
    }

    formItem(
        headlineContent = { Text(stringResource(R.string.setting_asr_configure_sample_rate)) },
        supportingContent = { Text(stringResource(R.string.setting_asr_configure_mimo_sample_rate_desc)) }
    ) {
        OutlinedNumberInput(
            value = setting.sampleRate,
            onValueChange = { value ->
                if (value in 8000..48000) {
                    onValueChange(setting.copy(sampleRate = value))
                }
            },
            modifier = Modifier.fillMaxWidth(),
            label = "Sample Rate"
        )
    }

    formItem(
        headlineContent = { Text(stringResource(R.string.setting_asr_configure_segment_duration)) },
        supportingContent = { Text(stringResource(R.string.setting_asr_configure_mimo_segment_desc)) }
    ) {
        OutlinedNumberInput(
            value = setting.segmentDurationSec,
            onValueChange = { value ->
                if (value in 0..300) {
                    onValueChange(setting.copy(segmentDurationSec = value))
                }
            },
            modifier = Modifier.fillMaxWidth(),
            label = "Segment Duration (s)"
        )
    }
}

private fun CardGroupScope.stepASRItems(
    setting: ASRProviderSetting.Step,
    onValueChange: (ASRProviderSetting) -> Unit
) {
    formItem(
        headlineContent = { Text(stringResource(R.string.setting_asr_configure_api_key)) },
        supportingContent = { Text(stringResource(R.string.setting_asr_configure_step_api_key_desc)) }
    ) {
        OutlinedTextField(
            value = setting.apiKey,
            onValueChange = { onValueChange(setting.copy(apiKey = it)) },
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text("your-stepfun-api-key") }
        )
    }

    formItem(
        headlineContent = { Text(stringResource(R.string.setting_asr_configure_base_url)) },
        supportingContent = { Text(stringResource(R.string.setting_asr_configure_step_base_url_desc)) }
    ) {
        OutlinedTextField(
            value = setting.baseUrl,
            onValueChange = { onValueChange(setting.copy(baseUrl = it)) },
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text("https://api.stepfun.com") }
        )
    }

    formItem(
        headlineContent = { Text(stringResource(R.string.setting_asr_configure_model)) },
        supportingContent = { Text(stringResource(R.string.setting_asr_configure_step_model_desc)) }
    ) {
        OutlinedTextField(
            value = setting.model,
            onValueChange = { onValueChange(setting.copy(model = it)) },
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text("stepaudio-2.5-asr") }
        )
    }

    formItem(
        headlineContent = { Text(stringResource(R.string.setting_asr_configure_language)) },
        supportingContent = { Text(stringResource(R.string.setting_asr_configure_step_language_desc)) }
    ) {
        OutlinedTextField(
            value = setting.language,
            onValueChange = { onValueChange(setting.copy(language = it)) },
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text("auto") }
        )
    }

    formItem(
        headlineContent = { Text(stringResource(R.string.setting_asr_configure_sample_rate)) },
        supportingContent = { Text(stringResource(R.string.setting_asr_configure_step_sample_rate_desc)) }
    ) {
        OutlinedNumberInput(
            value = setting.sampleRate,
            onValueChange = { value ->
                if (value in 8000..48000) {
                    onValueChange(setting.copy(sampleRate = value))
                }
            },
            modifier = Modifier.fillMaxWidth(),
            label = "Sample Rate"
        )
    }

    formItem(
        headlineContent = { Text(stringResource(R.string.setting_asr_configure_segment_duration)) },
        supportingContent = { Text(stringResource(R.string.setting_asr_configure_step_segment_desc)) }
    ) {
        OutlinedNumberInput(
            value = setting.segmentDurationSec,
            onValueChange = { value ->
                if (value in 0..300) {
                    onValueChange(setting.copy(segmentDurationSec = value))
                }
            },
            modifier = Modifier.fillMaxWidth(),
            label = "Segment Duration (s)"
        )
    }

    switchItem(
        checked = setting.enableItn,
        onCheckedChange = { onValueChange(setting.copy(enableItn = it)) },
        headlineContent = { Text(stringResource(R.string.setting_asr_configure_step_itn)) },
        supportingContent = { Text(stringResource(R.string.setting_asr_configure_step_itn_desc)) },
    )

    switchItem(
        checked = setting.enableTimestamp,
        onCheckedChange = { onValueChange(setting.copy(enableTimestamp = it)) },
        headlineContent = { Text(stringResource(R.string.setting_asr_configure_step_timestamp)) },
        supportingContent = { Text(stringResource(R.string.setting_asr_configure_step_timestamp_desc)) },
    )

    formItem(
        headlineContent = { Text(stringResource(R.string.setting_asr_configure_step_hotwords)) },
        supportingContent = { Text(stringResource(R.string.setting_asr_configure_step_hotwords_desc)) }
    ) {
        OutlinedTextField(
            // 逕ｨ騾怜捷蛻・囈螻慕､ｺ, 霎灘・譌ｶ謖蛾怜捷 split 蝗・List
            value = setting.hotwords.joinToString(","),
            onValueChange = { text ->
                val list = text.split(",")
                    .map { it.trim() }
                    .filter { it.isNotEmpty() }
                onValueChange(setting.copy(hotwords = list))
            },
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text("辜ｭ隸・, 辜ｭ隸・, 辜ｭ隸・") }
        )
    }
}

private fun CardGroupScope.deepSeekASRItems(
    setting: ASRProviderSetting.DeepSeek,
    onValueChange: (ASRProviderSetting) -> Unit
) {
    formItem(
        headlineContent = { Text(stringResource(R.string.setting_asr_configure_api_key)) },
        supportingContent = { Text("DeepSeek 蠑謾ｾ蟷ｳ蜿ｰ逧・API Key") }
    ) {
        OutlinedTextField(
            value = setting.apiKey,
            onValueChange = { onValueChange(setting.copy(apiKey = it)) },
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text("sk-...") }
        )
    }

    formItem(
        headlineContent = { Text(stringResource(R.string.setting_asr_configure_base_url)) },
        supportingContent = { Text("隸ｷ豎ょ慍蝮荳ｺ {Base URL}/v1/tools/asr") }
    ) {
        OutlinedTextField(
            value = setting.baseUrl,
            onValueChange = { onValueChange(setting.copy(baseUrl = it)) },
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text("https://api.deepseek.com") }
        )
    }

    formItem(
        headlineContent = { Text(stringResource(R.string.setting_asr_configure_sample_rate)) },
        supportingContent = { Text("蠖暮浹驥・ｷ邇・ｼ・6000 Hz 蜊ｳ蜿ｯ貊｡雜ｳ隸・悪") }
    ) {
        SelectTextField(
            value = "${setting.sampleRate} Hz",
            options = DEEPSEEK_ASR_SAMPLE_RATES,
            onOptionSelected = { onValueChange(setting.copy(sampleRate = it)) },
            readOnly = true,
            optionToString = { "$it Hz" },
            modifier = Modifier.fillMaxWidth(),
        )
    }

    formItem(
        headlineContent = { Text(stringResource(R.string.setting_asr_configure_segment_duration)) },
        supportingContent = { Text("蠖暮浹豈乗ｻ｡螟壼ｰ醍ｧ剃ｸ贋ｼ隸・悪荳谿ｵ・・ 陦ｨ遉ｺ蛛懈ｭ｢蠖暮浹譌ｶ謇堺ｸ贋ｼ縲ょ黒谿ｵ譛髟ｿ郤ｦ 110 遘抵ｼ瑚ｶ・・莨夊・蜉ｨ蛻・ｮｵ") }
    ) {
        OutlinedNumberInput(
            value = setting.segmentDurationSec,
            onValueChange = { value ->
                if (value in 0..110) {
                    onValueChange(setting.copy(segmentDurationSec = value))
                }
            },
            modifier = Modifier.fillMaxWidth(),
            label = "Segment Duration (s)"
        )
    }
}

private val DEEPSEEK_ASR_SAMPLE_RATES = listOf(8000, 16000, 22050, 24000, 32000, 44100, 48000)


