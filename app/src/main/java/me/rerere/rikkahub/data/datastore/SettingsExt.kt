package me.rerere.rikkahub.data.datastore

import me.rerere.ai.provider.Model
import me.rerere.ai.provider.ProviderSetting
import me.rerere.asr.ASRProviderSetting
import me.rerere.rikkahub.data.model.Assistant
import me.rerere.tts.provider.TTSProviderSetting
import kotlin.uuid.Uuid

/** 所有提供商都还没有添加模型，视为尚未完成配置。 */
fun Settings.isNotConfigured() = providers.all { it.models.isEmpty() }

/**
 * 按 ID 查找模型。
 *
 * @param fallback [uuid] 为空或已找不到对应模型时改用的模型 ID
 */
fun Settings.findModelById(uuid: Uuid?, fallback: Uuid? = null): Model? {
    if (uuid == null && fallback == null) return null
    return uuid?.let { this.providers.findModelById(it) }
        ?: fallback?.let { this.providers.findModelById(it) }
}

/** 在所有提供商的模型里按 ID 查找。 */
fun List<ProviderSetting>.findModelById(uuid: Uuid): Model? {
    this.forEach { setting ->
        setting.models.forEach { model ->
            if (model.id == uuid) {
                return model
            }
        }
    }
    return null
}

/**
 * 当前助手的聊天模型，助手没有单独指定时用全局聊天模型。
 *
 * 已持久化的会话有自己的配置快照，应改用 [me.rerere.rikkahub.data.model.getChatModelOf]。
 */
fun Settings.getCurrentChatModel(): Model? {
    return findModelById(this.getCurrentAssistant().chatModelId ?: this.chatModelId)
}

/**
 * 当前选中的助手，选中的 ID 已不存在时回退到第一个助手。
 *
 * デジタルアシスタントは通常チャットでは選べないので候補から外す。
 * 已持久化的会话应改用 [me.rerere.rikkahub.data.model.getAssistantOf]。
 */
fun Settings.getCurrentAssistant(): Assistant {
    val normalAssistants = this.assistants.filter { !it.isDigitalAssistant }
    return normalAssistants.find { it.id == assistantId }
        ?: normalAssistants.firstOrNull()
        ?: this.assistants.first()
}

/** 按 ID 查找助手，不存在时返回 null，不做回退。 */
fun Settings.getAssistantById(id: Uuid): Assistant? {
    return this.assistants.find { it.id == id }
}

/** 该助手绑定的快捷消息，顺序跟随全局快捷消息列表。 */
fun Settings.getQuickMessagesOfAssistant(assistant: Assistant) =
    quickMessages.filter { it.id in assistant.quickMessageIds }

/** 当前选中的 TTS 提供商，选中的 ID 已不存在时回退到第一个。 */
fun Settings.getSelectedTTSProvider(): TTSProviderSetting? {
    return selectedTTSProviderId?.let { id ->
        ttsProviders.find { it.id == id }
    } ?: ttsProviders.firstOrNull()
}

/** 当前选中的 ASR 提供商，未选择或选中的 ID 已不存在时回退到第一个。 */
fun Settings.getSelectedASRProvider(): ASRProviderSetting? {
    return selectedASRProviderId?.let { id ->
        asrProviders.find { it.id == id }
    } ?: asrProviders.firstOrNull()
}

/**
 * アシスタントモードで使うデジタルアシスタント。
 *
 * 通常チャットのアシスタントとは完全に分離した専用の本体（isDigitalAssistant = true）。
 * 正規化で必ず 1 つ存在するが、未ロードなどで見つからないときは既定のものをそのまま返す。
 */
fun Settings.getAssistantModeAssistant(): Assistant {
    return this.assistants.find { it.isDigitalAssistant } ?: DEFAULT_DIGITAL_ASSISTANT
}

/** アシスタントモードで使うチャットモデル（アシスタントモード→デジタルアシスタント→全体の既定の順にフォールバック）。 */
fun Settings.getAssistantModeChatModel(): Model? {
    val digital = getAssistantModeAssistant()
    return findModelById(
        assistantSetting.chatModelId ?: digital.chatModelId ?: chatModelId,
        fallback = chatModelId,
    )
}

/** 端末標準の読み上げ（SystemTTS）。リストに設定が無ければ既定 ID で作る。 */
fun Settings.getSystemTTSProvider(): TTSProviderSetting {
    return ttsProviders.filterIsInstance<TTSProviderSetting.SystemTTS>().firstOrNull()
        ?: TTSProviderSetting.SystemTTS(id = DEFAULT_SYSTEM_TTS_ID)
}

/**
 * アシスタントモードで使う TTS プロバイダ。
 *
 * 未指定のときは音声設定の選択にフォールバックせず、OS 標準の読み上げを使う。
 */
fun Settings.getAssistantModeTTSProvider(): TTSProviderSetting {
    return assistantSetting.ttsProviderId?.let { id ->
        ttsProviders.find { it.id == id }
    } ?: getSystemTTSProvider()
}

/** アシスタントモードで使う ASR プロバイダ（未指定なら「音声設定」の選択に従う）。 */
fun Settings.getAssistantModeASRProvider(): ASRProviderSetting? {
    return assistantSetting.asrProviderId?.let { id ->
        asrProviders.find { it.id == id }
    } ?: getSelectedASRProvider()
}

/**
 * 查找模型实际使用的提供商配置。
 *
 * 模型设置了 [Model.providerOverwrite] 时返回这份覆盖配置（不带模型列表），它不在 [providers] 里。
 *
 * @param checkOverwrite 为 false 时忽略覆盖配置，始终返回模型所属的提供商
 * @return 模型不属于 [providers] 里任何提供商时返回 null，即使它带有覆盖配置
 */
fun Model.findProvider(providers: List<ProviderSetting>, checkOverwrite: Boolean = true): ProviderSetting? {
    val provider = findModelProviderFromList(providers) ?: return null
    val providerOverwrite = this.providerOverwrite
    if (checkOverwrite && providerOverwrite != null) {
        return providerOverwrite.copyProvider(models = emptyList())
    }
    return provider
}

/** 模型所属的提供商，即模型列表里包含它的那个。 */
private fun Model.findModelProviderFromList(providers: List<ProviderSetting>): ProviderSetting? {
    providers.forEach { setting ->
        setting.models.forEach { model ->
            if (model.id == this.id) {
                return setting
            }
        }
    }
    return null
}
