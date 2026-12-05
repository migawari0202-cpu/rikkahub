package me.rerere.rikkahub.service

import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.Bundle
import android.service.voice.VoiceInteractionSession
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.util.Log
import android.view.View
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.delay
import me.rerere.rikkahub.R
import me.rerere.rikkahub.data.datastore.Settings
import me.rerere.rikkahub.data.datastore.SettingsStore
import me.rerere.rikkahub.data.datastore.getSelectedTTSProvider
import me.rerere.rikkahub.data.model.AssistantModeSpeechPlan
import me.rerere.rikkahub.data.model.assistantConversationIntent
import me.rerere.rikkahub.data.model.assistantSettingsIntent
import me.rerere.rikkahub.data.model.extractAssistantSpeechText
import me.rerere.rikkahub.ui.components.ui.AssistantOverlay
import me.rerere.rikkahub.ui.theme.RikkahubTheme
import me.rerere.tts.controller.TtsController
import okhttp3.OkHttpClient
import org.koin.compose.koinInject
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject
import kotlin.uuid.Uuid

class RikkaVoiceInteractionSession(context: Context) : VoiceInteractionSession(context), LifecycleOwner, ViewModelStoreOwner, SavedStateRegistryOwner, KoinComponent {

    companion object {
        private const val TAG = "RikkaVoiceSession"
    }

    private val lifecycleRegistry = LifecycleRegistry(this)
    private val store = ViewModelStore()
    private val savedStateRegistryController = SavedStateRegistryController.create(this)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val ttsManager by inject<me.rerere.tts.provider.TTSManager>()
    private val settingsStore by inject<SettingsStore>()
    private val chatService by inject<ChatService>()
    private val okHttpClient by inject<OkHttpClient>()
    private val appContext = context.applicationContext

    private val _isListening = MutableStateFlow(false)
    val isListening: StateFlow<Boolean> = _isListening.asStateFlow()

    private val _isThinking = MutableStateFlow(false)
    val isThinking: StateFlow<Boolean> = _isThinking.asStateFlow()

    private val _userText = mutableStateOf<String?>(null)
    val userText: String? get() = _userText.value

    private val _assistantText = mutableStateOf<String?>(null)
    val assistantText: String? get() = _assistantText.value

    private val _error = mutableStateOf(false)
    val error: Boolean get() = _error.value

    private var ttsController: TtsController? = null
    private var speechRecognizer: SpeechRecognizer? = null
    private var assistantConversationId: Uuid? = null
    private var speechStopRequested = false

    override val lifecycle: Lifecycle get() = lifecycleRegistry
    override val viewModelStore: ViewModelStore get() = store
    override val savedStateRegistry: SavedStateRegistry get() = savedStateRegistryController.savedStateRegistry

    override fun onCreateContentView(): View {
        Log.d(TAG, "onCreateContentView called, lifecycleState=${lifecycleRegistry.currentState}")
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_START)
        return ComposeView(context).apply {
            setViewTreeLifecycleOwner(this@RikkaVoiceInteractionSession)
            setViewTreeViewModelStoreOwner(this@RikkaVoiceInteractionSession)
            setViewTreeSavedStateRegistryOwner(this@RikkaVoiceInteractionSession)
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setContent {
                RikkahubTheme {
                    val settings by settingsStore.settingsFlow.collectAsStateWithLifecycle()
                    val listening by isListening.collectAsStateWithLifecycle()
                    val thinking by isThinking.collectAsStateWithLifecycle()
                    DisposableEffect(settings) {
                        val provider = settings.getSelectedTTSProvider()
                        ttsController = TtsController(appContext, ttsManager).also {
                            it.setProvider(provider)
                        }
                        onDispose { ttsController?.dispose(); ttsController = null }
                    }
                    Log.d(TAG, "onCreateContentView: About to compose AssistantOverlay")
                    AssistantOverlay(
                        settings = settings,
                        isListening = listening,
                        isThinking = thinking,
                        userText = userText,
                        assistantText = assistantText,
                        onError = error,
                        onStartListening = ::startListening,
                        onStopListening = ::stopListening,
                        onModelClick = { openAssistantSettings() },
                        onDismiss = {
                            Log.d(TAG, "onDismiss called")
                            hide()
                        },
                    )
                }
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        Log.d(TAG, "onDestroy called")
        speechRecognizer?.destroy()
        speechRecognizer = null
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_DESTROY)
        scope.cancel()
    }

    private fun startListening() {
        Log.d(TAG, "startListening called")
        if (_isListening.value) {
            Log.d(TAG, "Already listening, returning")
            return
        }
        _isListening.value = true
        _error.value = false
        _assistantText.value = null
        _userText.value = null
        _isThinking.value = false
        speechStopRequested = false
        Log.d(TAG, "Starting speech recognition")
        scope.launch {
            try {
                // Use OS speech recognition
                val recognizer = SpeechRecognizer.createSpeechRecognizer(appContext)
                speechRecognizer = recognizer
                Log.d(TAG, "SpeechRecognizer created")
                val listener = object : RecognitionListener {
                    override fun onReadyForSpeech(params: Bundle?) {
                        Log.d(TAG, "onReadyForSpeech")
                    }
                    override fun onBeginningOfSpeech() {
                        Log.d(TAG, "onBeginningOfSpeech")
                    }
                    override fun onRmsChanged(rmsdB: Float) {}
                    override fun onEndOfSpeech() {
                        Log.d(TAG, "onEndOfSpeech")
                    }
                    override fun onError(errorCode: Int) {
                        Log.e(TAG, "Speech recognition error: $errorCode")
                        val retryable = when (errorCode) {
                            SpeechRecognizer.ERROR_SERVER,
                            SpeechRecognizer.ERROR_NETWORK,
                            SpeechRecognizer.ERROR_NETWORK_TIMEOUT,
                            SpeechRecognizer.ERROR_NO_MATCH,
                            SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> {
                                // 致命的じゃないエラー（再試行可能）
                                Log.d(TAG, "Non-fatal error ($errorCode), user can retry.")
                                true
                            }
                            else -> {
                                false
                            }
                        }
                        _error.value = !retryable
                        _isListening.value = false
                        _isThinking.value = false
                        speechStopRequested = false
                        if (speechRecognizer === recognizer) speechRecognizer = null
                        recognizer.destroy()
                    }
                    override fun onBufferReceived(buffer: ByteArray?) {}
                    override fun onPartialResults(partialResults: Bundle?) {
                        val results = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        val text = results?.firstOrNull()
                        Log.d(TAG, "onPartialResults: text=$text")
                        if (!text.isNullOrBlank()) {
                            _userText.value = text
                            _isThinking.value = true
                        }
                    }
                    override fun onEvent(eventType: Int, params: Bundle?) {}
                    override fun onResults(results: Bundle?) {
                        val resultList = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        val text = resultList?.firstOrNull()
                        Log.d(TAG, "onResults: text=$text")
                        if (!text.isNullOrBlank()) {
                            _userText.value = text
                            _isThinking.value = true
                            sendMessageAndSpeak(text)
                        }
                        _isListening.value = false
                        _isThinking.value = !text.isNullOrBlank()
                        speechStopRequested = false
                        if (speechRecognizer === recognizer) speechRecognizer = null
                        recognizer.destroy()
                    }
                }
                recognizer.setRecognitionListener(listener)
                Log.d(TAG, "Recognition listener set")
                val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                    putExtra(RecognizerIntent.EXTRA_PROMPT, appContext.getString(R.string.assistant_mode_listening))
                    putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
                }
                recognizer.startListening(intent)
                Log.d(TAG, "startListening called on SpeechRecognizer")
                // If the recognizer sends no terminal callback, return to the retryable idle state.
                withTimeoutOrNull(30_000) {
                    while (_isListening.value) {
                        delay(500)
                    }
                }
                if (_isListening.value) {
                    Log.d(TAG, "Speech recognition timed out")
                    _isListening.value = false
                    _isThinking.value = false
                    speechStopRequested = false
                    if (speechRecognizer === recognizer) speechRecognizer = null
                    recognizer.cancel()
                    recognizer.destroy()
                }
            } catch (e: Exception) {
                Log.e(TAG, "Speech recognition failed", e)
                _error.value = true
                _isListening.value = false
                _isThinking.value = false
                speechStopRequested = false
                speechRecognizer?.destroy()
                speechRecognizer = null
            }
        }
    }

    private fun stopListening() {
        if (speechStopRequested) return
        val recognizer = speechRecognizer
        if (recognizer == null) {
            _isListening.value = false
            _isThinking.value = false
            return
        }
        speechStopRequested = true
        recognizer.stopListening()
    }

    private fun sendMessageAndSpeak(userText: String) {
        scope.launch {
            try {
                _isThinking.value = true
                val conversationId = assistantConversationId
                    ?: chatService.prepareAssistantConversation().conversationId.also {
                        assistantConversationId = it
                    }
                val reply = chatService.enqueueVoiceMessage(conversationId, userText).await()
                _assistantText.value = reply?.takeIf { it.isNotBlank() }
                _isThinking.value = false

                val speechPlan = AssistantModeSpeechPlan(settingsStore.awaitLoaded())
                if (speechPlan.autoSpeak) {
                    reply?.extractAssistantSpeechText(speechPlan)
                        ?.takeIf { it.isNotBlank() }
                        ?.let { ttsController?.speak(it) }
                }
            } catch (e: Exception) {
                Log.e(TAG, "Assistant response failed", e)
                _error.value = true
                _isThinking.value = false
            }
        }
    }

    private fun openAssistantApp() {
        startAssistantActivity(assistantConversationIntent(context))
    }

    private fun openAssistantSettings() {
        startAssistantActivity(assistantSettingsIntent(context).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) })
        hide()
    }
}
