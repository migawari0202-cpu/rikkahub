package me.rerere.rikkahub.ui.pages.chat

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import me.rerere.ai.core.MessageRole
import me.rerere.rikkahub.data.datastore.Settings
import me.rerere.rikkahub.data.model.Conversation
import me.rerere.rikkahub.data.model.AssistantModeSpeechPlan
import me.rerere.rikkahub.data.model.extractAssistantSpeechText
import me.rerere.rikkahub.ui.context.LocalTTSState
import me.rerere.rikkahub.utils.extractQuotedContentAsText
import me.rerere.rikkahub.utils.removeBracketedContent

@Composable
fun TTSAutoPlay(
    vm: ChatVM,
    setting: Settings,
    conversation: Conversation,
    assistantMode: Boolean = false,
) {
    // Auto-play TTS after generation completes
    val tts = LocalTTSState.current
    val currentConversation by rememberUpdatedState(conversation)
    val updatedSetting by rememberUpdatedState(setting)
    val assistantSpeech = remember(updatedSetting.assistantSetting) {
        AssistantModeSpeechPlan(updatedSetting)
    }
    LaunchedEffect(Unit) {
        vm.generationDoneFlow.collect { conversationId ->
            if (conversationId != currentConversation.id || vm.voiceSession.state.value.isActive) {
                return@collect
            }
            val shouldSpeak = if (assistantMode) {
                assistantSpeech.autoSpeak
            } else {
                updatedSetting.displaySetting.autoPlayTTSAfterGeneration
            }
            if (!shouldSpeak) return@collect
            val lastMessage = currentConversation.currentMessages.lastOrNull()
            if (lastMessage != null && lastMessage.role == MessageRole.ASSISTANT) {
                val text = lastMessage.toText()
                val textToSpeak = if (assistantMode) {
                    text.extractAssistantSpeechText(assistantSpeech)
                } else {
                    var normalText = text
                    if (updatedSetting.displaySetting.ttsOnlyReadQuoted) {
                        normalText = normalText.extractQuotedContentAsText() ?: normalText
                    }
                    if (updatedSetting.displaySetting.ttsOnlyReadOutsideBrackets) {
                        normalText = normalText.removeBracketedContent() ?: normalText
                    }
                    normalText
                }
                if (textToSpeak.isNotBlank()) {
                    tts.setSpeed(
                        if (assistantMode) assistantSpeech.playbackSpeed
                        else updatedSetting.defaultTTSPlaybackSpeed
                    )
                    tts.speak(textToSpeak)
                }
            }
        }
    }
}
