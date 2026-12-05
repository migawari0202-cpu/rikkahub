package me.rerere.rikkahub.data.model

import me.rerere.ai.core.ReasoningLevel
import me.rerere.ai.provider.BuiltInTools
import me.rerere.ai.provider.Model
import me.rerere.ai.provider.ProviderSetting
import me.rerere.rikkahub.data.datastore.AssistantSetting
import me.rerere.rikkahub.data.datastore.DEFAULT_ASSISTANTS
import me.rerere.rikkahub.data.datastore.DEFAULT_DIGITAL_ASSISTANT
import me.rerere.rikkahub.data.datastore.Settings
import me.rerere.rikkahub.data.datastore.getAssistantModeAssistant
import me.rerere.rikkahub.data.datastore.getAssistantModeChatModel
import me.rerere.rikkahub.data.datastore.getAssistantModeTTSProvider
import me.rerere.rikkahub.data.datastore.getSystemTTSProvider
import me.rerere.rikkahub.data.datastore.normalized
import me.rerere.tts.provider.TTSProviderSetting
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.uuid.Uuid

class AssistantModeTest {
    private val defaultModel = Model(
        modelId = "default-model",
        displayName = "Default",
        tools = setOf(BuiltInTools.Search),
    )
    private val modeModel = Model(
        modelId = "mode-model",
        displayName = "Mode",
        tools = setOf(BuiltInTools.Search),
    )
    private val defaultAssistant = Assistant(
        name = "Default assistant",
        chatModelId = defaultModel.id,
        reasoningLevel = ReasoningLevel.LOW,
    )
    private val digitalAssistant = DEFAULT_DIGITAL_ASSISTANT

    private fun settings(
        assistantSetting: AssistantSetting = AssistantSetting(chatModelId = modeModel.id),
        digital: Assistant = digitalAssistant,
    ) = Settings(
        assistantId = defaultAssistant.id,
        assistants = listOf(defaultAssistant, digital),
        chatModelId = defaultModel.id,
        providers = listOf(
            ProviderSetting.OpenAI(models = listOf(defaultModel, modeModel))
        ),
        assistantSetting = assistantSetting,
    )

    @Test
    fun `new assistant conversation uses the digital assistant and its model`() {
        val id = Uuid.random()
        val conversation = newAssistantConversation(id, settings())

        assertEquals(id, conversation.id)
        // 通常チャットのアシスタントではなく専用のデジタルアシスタントを使う
        assertEquals(digitalAssistant.id, conversation.assistantId)
        assertEquals(modeModel.id, conversation.config?.chatModelId)
        assertEquals(digitalAssistant.reasoningLevel, conversation.config?.reasoningLevel)
        assertTrue(conversation.newConversation)
    }

    @Test
    fun `assistant mode model falls back to the digital assistant then the global default`() {
        // アシスタントモードで選んでいないときはデジタルアシスタントのモデル
        val withDigitalModel = settings(
            assistantSetting = AssistantSetting(),
            digital = digitalAssistant.copy(chatModelId = modeModel.id),
        )
        assertEquals(modeModel.id, withDigitalModel.getAssistantModeChatModel()?.id)

        // デジタルアシスタントにも無ければアプリ全体の既定モデル
        val globalOnly = settings(
            assistantSetting = AssistantSetting(),
            digital = digitalAssistant.copy(chatModelId = null),
        )
        assertEquals(defaultModel.id, globalOnly.getAssistantModeChatModel()?.id)
    }

    @Test
    fun `assistant mode tts falls back to the device speech instead of speech settings`() {
        val setting = settings()

        // 未選択のときは音声設定ではなく OS 標準の読み上げ
        val tts = setting.getAssistantModeTTSProvider()
        assertTrue(tts is TTSProviderSetting.SystemTTS)
        assertEquals(setting.getSystemTTSProvider().id, tts.id)

        // 選択済みならそのプロバイダ
        val picked = TTSProviderSetting.OpenAI()
        val withPicked = setting.copy(
            ttsProviders = listOf(picked),
            assistantSetting = setting.assistantSetting.copy(ttsProviderId = picked.id),
        )
        assertEquals(picked.id, withPicked.getAssistantModeTTSProvider().id)
    }

    @Test
    fun `assistant mode assistant ignores the deprecated assistant id field`() {
        // 廃止済みの assistantId が残っていても無視してデジタルアシスタントを返す
        val setting = settings(
            assistantSetting = AssistantSetting(chatModelId = modeModel.id).copy(
                assistantId = defaultAssistant.id,
            ),
        )

        assertSame(
            setting.assistants.single { it.isDigitalAssistant },
            setting.getAssistantModeAssistant(),
        )
    }

    @Test
    fun `normalization always keeps exactly one digital assistant`() {
        val normalized = settings().normalized()

        assertEquals(1, normalized.assistants.count { it.isDigitalAssistant })
        assertEquals(digitalAssistant.id, normalized.assistants.single { it.isDigitalAssistant }.id)

        // 通常のアシスタントが全て消えても既定と一緒にデジタルアシスタントを補う
        val restored = settings().copy(assistants = emptyList()).normalized()
        assertEquals(
            DEFAULT_ASSISTANTS.map { it.id } + digitalAssistant.id,
            restored.assistants.map { it.id },
        )

        // すでに存在するときは正規化で中身を変えない
        val withDigital = settings(digital = digitalAssistant.copy(name = "My assistant"))
        assertEquals(withDigital.assistants, withDigital.normalized().assistants)
    }

    @Test
    fun `speech plan uses assistant mode settings and gates streaming on auto speak`() {
        val plan = AssistantModeSpeechPlan(
            settings(
                AssistantSetting(
                    autoSpeak = true,
                    speakWhileGenerating = true,
                    onlyReadQuoted = true,
                    onlyReadOutsideBrackets = true,
                    playbackSpeed = 1.7f,
                )
            )
        )

        assertTrue(plan.autoSpeak)
        assertTrue(plan.speakWhileGenerating)
        assertTrue(plan.onlyReadQuoted)
        assertTrue(plan.onlyReadOutsideBrackets)
        assertEquals(1.7f, plan.playbackSpeed)

        val muted = AssistantModeSpeechPlan(
            settings(AssistantSetting(autoSpeak = false, speakWhileGenerating = true))
        )
        assertFalse(muted.autoSpeak)
        assertFalse(muted.speakWhileGenerating)
    }

    @Test
    fun `speech text extraction applies quote and bracket filters`() {
        val plan = AssistantSpeechPlan(
            autoSpeak = true,
            speakWhileGenerating = false,
            onlyReadQuoted = true,
            onlyReadOutsideBrackets = true,
            playbackSpeed = 1f,
        )
        assertEquals("hello", "prefix \"hello\" suffix".extractAssistantSpeechText(plan))
        assertEquals("outside", "（inside）outside".extractAssistantSpeechText(plan.copy(onlyReadQuoted = false)))
    }
}
