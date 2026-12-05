package me.rerere.tts.provider

import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TTSProviderSettingAniwaffleTest {
    @Test
    fun aniwaffle_defaults_are_expected() {
        val setting = TTSProviderSetting.Aniwaffle()

        assertEquals("Aniwaffle TTS", setting.name)
        assertEquals("https://aniwaffle.com", setting.baseUrl)
        assertEquals("builtin_voice_051", setting.voiceId)
        assertEquals("", setting.model)
        assertEquals("pcm_48000", setting.outputFormat)
        assertEquals("", setting.apiKey)
    }

    @Test
    fun aniwaffle_is_registered_and_round_trips() {
        assertTrue(TTSProviderSetting.Types.contains(TTSProviderSetting.Aniwaffle::class))

        val original: TTSProviderSetting = TTSProviderSetting.Aniwaffle(
            apiKey = "awp_test",
            voiceId = "builtin_voice_056",
            outputFormat = "aac_44100_128",
        )
        val json = Json.encodeToString(TTSProviderSetting.serializer(), original)
        assertTrue(json.contains("\"type\":\"aniwaffle\""))
        assertEquals(original, Json.decodeFromString(TTSProviderSetting.serializer(), json))
    }
}
