package me.rerere.rikkahub.data.model

import android.content.Context
import android.content.Intent
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import me.rerere.rikkahub.RouteActivity
import me.rerere.rikkahub.data.datastore.Settings
import me.rerere.rikkahub.data.datastore.getAssistantModeAssistant
import me.rerere.rikkahub.data.datastore.getAssistantModeChatModel
import me.rerere.rikkahub.utils.extractQuotedContentAsText
import me.rerere.rikkahub.utils.removeBracketedContent
import kotlin.uuid.Uuid

/** Whether invoking the system assistant starts a fresh conversation or continues the last one. */
@Serializable
enum class AssistantConversationMode {
    @SerialName("new")
    NEW_CONVERSATION,

    @SerialName("continue")
    CONTINUE_LAST,
}

const val ACTION_ASSISTANT_CHAT = "me.rerere.rikkahub.action.ASSISTANT_CHAT"
const val ACTION_ASSISTANT_SETTINGS = "me.rerere.rikkahub.action.ASSISTANT_SETTINGS"
const val EXTRA_CONVERSATION_ID = "conversationId"
const val EXTRA_ASSISTANT_MODE = "assistant_mode"
const val EXTRA_ASSISTANT_VOICE_PROMPT = "assistant_voice_prompt"
const val EXTRA_ASSISTANT_AUTO_SPEAK = "assistant_auto_speak"

/**
 * Builds the destination used for every assistant entry point.
 *
 * Keeping this as one contract prevents the voice overlay, ACTION_ASSIST and notifications
 * from drifting into subtly different conversation/assistant behavior.
 */
fun assistantConversationIntent(
    context: Context,
    conversationId: String? = null,
    voicePrompt: String? = null,
    autoSpeak: Boolean = false,
): Intent = Intent(context, RouteActivity::class.java).apply {
    action = ACTION_ASSISTANT_CHAT
    flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
    conversationId?.let { putExtra(EXTRA_CONVERSATION_ID, it) }
    putExtra(EXTRA_ASSISTANT_MODE, true)
    voicePrompt?.takeIf { it.isNotBlank() }?.let { putExtra(EXTRA_ASSISTANT_VOICE_PROMPT, it) }
    putExtra(EXTRA_ASSISTANT_AUTO_SPEAK, autoSpeak)
}

/** Settings/notification entry point shared by the overlay and foreground service. */
fun assistantSettingsIntent(context: Context): Intent =
    Intent(context, RouteActivity::class.java).apply {
        action = ACTION_ASSISTANT_SETTINGS
        flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
    }

/** The conversation target is resolved in ChatService because it has repository/session access. */
data class AssistantConversationTarget(
    val conversationId: Uuid,
    val isExisting: Boolean,
)

/**
 * Resolves the assistant/model snapshot used to seed a new assistant-mode conversation.
 *
 * Existing conversations keep their persisted config; this is only for the empty conversation
 * before the first message binds its config.
 */
fun newAssistantConversation(
    conversationId: Uuid,
    settings: Settings,
): Conversation {
    val assistant = settings.getAssistantModeAssistant()
    val model = settings.getAssistantModeChatModel()
    return Conversation(
        id = conversationId,
        assistantId = assistant.id,
        messageNodes = emptyList(),
        config = ConversationConfig(
            chatModelId = model?.id,
            reasoningLevel = assistant.reasoningLevel,
            enableWebSearch = assistant.enableWebSearch,
            builtInSearch = model?.tools?.contains(me.rerere.ai.provider.BuiltInTools.Search) == true,
            mcpServers = assistant.mcpServers,
            workspaceId = assistant.workspaceId,
            enabledSkills = assistant.enabledSkills,
        ),
        modeInjectionIds = assistant.modeInjectionIds,
        lorebookIds = assistant.lorebookIds,
        newConversation = true,
    )
}

data class AssistantSpeechPlan(
    val autoSpeak: Boolean,
    val speakWhileGenerating: Boolean,
    val onlyReadQuoted: Boolean,
    val onlyReadOutsideBrackets: Boolean,
    val playbackSpeed: Float,
)

/**
 * Pure assistant-mode speech policy. Normal chat keeps using its existing display settings.
 */
fun AssistantModeSpeechPlan(settings: Settings): AssistantSpeechPlan {
    val assistant = settings.assistantSetting
    return AssistantSpeechPlan(
        autoSpeak = assistant.autoSpeak,
        speakWhileGenerating = assistant.autoSpeak && assistant.speakWhileGenerating,
        onlyReadQuoted = assistant.onlyReadQuoted,
        onlyReadOutsideBrackets = assistant.onlyReadOutsideBrackets,
        playbackSpeed = assistant.playbackSpeed,
    )
}

/** Same extraction rules as voice mode, centralized so assistant features cannot drift. */
fun String.extractAssistantSpeechText(plan: AssistantSpeechPlan): String {
    var text = this
    if (plan.onlyReadQuoted) text = text.extractQuotedContentAsText() ?: text
    if (plan.onlyReadOutsideBrackets) text = text.removeBracketedContent() ?: text
    return text
}