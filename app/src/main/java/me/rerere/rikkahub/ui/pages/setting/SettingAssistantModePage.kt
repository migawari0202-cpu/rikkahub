package me.rerere.rikkahub.ui.pages.setting

import android.annotation.SuppressLint
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.PowerManager
import android.provider.Settings as SystemSettings
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.draw.clip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LargeFlexibleTopAppBar
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlin.math.roundToInt
import kotlin.uuid.Uuid
import me.rerere.ai.provider.ModelType
import me.rerere.asr.ASRProviderSetting
import me.rerere.tts.provider.TTSProviderSetting
import me.rerere.hugeicons.HugeIcons
import me.rerere.hugeicons.stroke.AiBrain01
import me.rerere.hugeicons.stroke.AlertCircle
import me.rerere.hugeicons.stroke.ArrowRight01
import me.rerere.hugeicons.stroke.Brain02
import me.rerere.hugeicons.stroke.Cancel01
import me.rerere.hugeicons.stroke.LookTop
import me.rerere.hugeicons.stroke.Mic01
import me.rerere.hugeicons.stroke.Rocket01
import me.rerere.hugeicons.stroke.Settings03
import me.rerere.hugeicons.stroke.SmartPhone01
import me.rerere.hugeicons.stroke.StopCircle
import me.rerere.hugeicons.stroke.Voice
import me.rerere.hugeicons.stroke.VolumeHigh
import me.rerere.hugeicons.stroke.Zap
import me.rerere.rikkahub.R
import me.rerere.rikkahub.Screen
import me.rerere.rikkahub.data.datastore.ASSISTANT_PLAYBACK_SPEED_RANGE
import me.rerere.rikkahub.data.datastore.AssistantSetting
import me.rerere.rikkahub.data.datastore.getAssistantModeASRProvider
import me.rerere.rikkahub.data.datastore.getAssistantModeAssistant
import me.rerere.rikkahub.data.datastore.getAssistantModeChatModel
import me.rerere.rikkahub.data.datastore.getAssistantModeTTSProvider
import me.rerere.rikkahub.service.AssistantModeForegroundService
import me.rerere.rikkahub.ui.components.ai.ModelSelector
import me.rerere.rikkahub.ui.components.nav.BackButton
import me.rerere.rikkahub.ui.components.ui.AutoAIIcon
import me.rerere.rikkahub.ui.components.ui.CardGroup
import me.rerere.rikkahub.ui.components.ui.CardGroupIcon
import me.rerere.rikkahub.ui.components.ui.CardGroupValue
import me.rerere.rikkahub.ui.components.ui.Tag
import me.rerere.rikkahub.ui.components.ui.TagType
import me.rerere.rikkahub.ui.components.ui.permission.PermissionManager
import me.rerere.rikkahub.ui.components.ui.permission.PermissionNotification
import me.rerere.rikkahub.ui.components.ui.permission.rememberPermissionState
import me.rerere.rikkahub.ui.components.ui.switchItem
import me.rerere.rikkahub.ui.context.LocalNavController
import me.rerere.rikkahub.ui.hooks.rememberCustomTtsState
import me.rerere.rikkahub.ui.theme.CustomColors
import me.rerere.rikkahub.utils.plus
import org.koin.androidx.compose.koinViewModel


/**
 * アシスタントモードの設定ページ。
 *
 * システムのアシスタント（VoiceInteractionService / ACTION_ASSIST）として RikkaHub を使ったときに、
 * ・何を使うか（アシスタント・モデル・読み上げ／音声入力のエンジン）
 * ・どう読み上げますか（自動再生、逐次再生、速度、読み上げる範囲）
 * ・バックグラウンドで常駐するか
 * をまとめて決める。
 */
@Composable
fun SettingAssistantModePage(vm: SettingVM = koinViewModel()) {
    val settings by vm.settings.collectAsStateWithLifecycle()
    val assistantSetting = settings.assistantSetting
    val context = LocalContext.current
    val navController = LocalNavController.current
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()

    val digitalAssistantName = stringResource(R.string.assistant_mode_digital_assistant)
    val followSpeechSettings = stringResource(R.string.assistant_mode_follow_speech_settings)
    val followDefault = stringResource(R.string.assistant_mode_follow_default)
    val systemTtsLabel = stringResource(R.string.assistant_mode_tts_system)

    val modeAssistant = settings.getAssistantModeAssistant()
    val modeAssistantName = modeAssistant.name.ifBlank { digitalAssistantName }
    val modeTTSProvider = settings.getAssistantModeTTSProvider()
    // 未選択のときは OS 標準の読み上げ。名前が空のプロバイダもラベルで代替する
    val modeTTSName = when (modeTTSProvider) {
        is TTSProviderSetting.SystemTTS -> systemTtsLabel
        else -> modeTTSProvider.name.ifBlank { systemTtsLabel }
    }
    val modeASRProvider = settings.getAssistantModeASRProvider()
    val modeModelName = settings.getAssistantModeChatModel()?.displayName

    var showTTSProviderPicker by remember { mutableStateOf(false) }
    var showASRProviderPicker by remember { mutableStateOf(false) }
    // 読み上げ速度はスライダー操作中の値を常に表示したいのでローカルに持つ（保存は指を離したとき）
    var playbackSpeed by remember(assistantSetting.playbackSpeed) {
        mutableFloatStateOf(assistantSetting.playbackSpeed)
    }
    var ignoringBatteryOptimizations by remember { mutableStateOf(isIgnoringBatteryOptimization(context)) }
    LifecycleResumeEffect(Unit) {
        ignoringBatteryOptimizations = isIgnoringBatteryOptimization(context)
        onPauseOrDispose { }
    }

    // 常駐は通知を出すため、通知権限が無い端末ではスイッチを押したときにまとめて要求する
    val permissionState = rememberPermissionState(
        permissions = buildSet {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                add(PermissionNotification)
            }
        }
    )
    PermissionManager(permissionState = permissionState)
    var pendingKeepAliveStart by remember { mutableStateOf(false) }
    LaunchedEffect(permissionState.allPermissionsGranted, pendingKeepAliveStart) {
        if (pendingKeepAliveStart && permissionState.allPermissionsGranted) {
            pendingKeepAliveStart = false
            AssistantModeForegroundService.start(context)
        }
    }

    fun updateAssistantSetting(transform: (AssistantSetting) -> AssistantSetting) {
        vm.updateSettings { it.copy(assistantSetting = transform(it.assistantSetting)) }
    }

    fun setKeepAliveInBackground(enabled: Boolean) {
        updateAssistantSetting { it.copy(keepAliveInBackground = enabled) }
        when {
            !enabled -> AssistantModeForegroundService.stop(context)
            !permissionState.allPermissionsGranted -> {
                pendingKeepAliveStart = true
                permissionState.requestPermissions()
            }

            else -> AssistantModeForegroundService.start(context)
        }
    }

    Scaffold(
        topBar = {
            LargeFlexibleTopAppBar(
                title = { Text(stringResource(R.string.assistant_mode_title)) },
                navigationIcon = { BackButton() },
                scrollBehavior = scrollBehavior,
                colors = CustomColors.topBarColors,
            )
        },
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = CustomColors.topBarColors.containerColor,
    ) { contentPadding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = contentPadding + PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item {
                CardGroup(title = { Text(stringResource(R.string.assistant_mode_group_mode)) }) {
                    switchItem(
                        checked = assistantSetting.enabled,
                        onCheckedChange = { checked -> updateAssistantSetting { it.copy(enabled = checked) } },
                        leadingContent = { CardGroupIcon(HugeIcons.Voice) },
                        supportingContent = { Text(stringResource(R.string.assistant_mode_enable_desc)) },
                        headlineContent = { Text(stringResource(R.string.assistant_mode_enable)) },
                    )
                    item(
                        onClick = { openSystemAssistantSettings(context) },
                        leadingContent = { CardGroupIcon(HugeIcons.SmartPhone01) },
                        supportingContent = { Text(stringResource(R.string.assistant_mode_system_assistant_desc)) },
                        headlineContent = { Text(stringResource(R.string.assistant_mode_system_assistant)) },
                        trailingContent = {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                if (!assistantSetting.enabled) {
                                    Tag(type = TagType.WARNING) {
                                        Text(stringResource(R.string.assistant_mode_disabled_tag))
                                    }
                                }
                                Icon(HugeIcons.ArrowRight01, contentDescription = null)
                            }
                        },
                    )
                    item(
                        headlineContent = { Text(stringResource(R.string.assistant_mode_summary)) },
                        supportingContent = {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                AssistantModeSummaryRow(
                                    icon = HugeIcons.LookTop,
                                    label = stringResource(R.string.assistant_mode_summary_assistant),
                                    value = modeAssistantName,
                                )
                                AssistantModeSummaryRow(
                                    icon = HugeIcons.Brain02,
                                    label = stringResource(R.string.assistant_mode_summary_model),
                                    value = modeModelName ?: followDefault,
                                )
                                AssistantModeSummaryRow(
                                    icon = HugeIcons.VolumeHigh,
                                    label = stringResource(R.string.assistant_mode_summary_tts),
                                    value = modeTTSName,
                                )
                                AssistantModeSummaryRow(
                                    icon = HugeIcons.Mic01,
                                    label = stringResource(R.string.assistant_mode_summary_asr),
                                    value = modeASRProvider?.name ?: followSpeechSettings,
                                )
                                AssistantModeSummaryRow(
                                    icon = HugeIcons.Rocket01,
                                    label = stringResource(R.string.assistant_mode_summary_background),
                                    value = stringResource(
                                        if (assistantSetting.keepAliveInBackground) {
                                            R.string.assistant_mode_summary_background_on
                                        } else {
                                            R.string.assistant_mode_summary_background_off
                                        }
                                    ),
                                )
                            }
                        },
                    )
                }
            }
            item {
                CardGroup(title = { Text(stringResource(R.string.assistant_mode_group_sources)) }) {
                    // 専用のデジタルアシスタント（通常チャットのアシスタントとは別の記憶・ツール・ワークスペースを持つ）
                    item(
                        leadingContent = { CardGroupIcon(HugeIcons.LookTop) },
                        headlineContent = { Text(stringResource(R.string.assistant_mode_digital_assistant)) },
                        supportingContent = {
                            Text(stringResource(R.string.assistant_mode_digital_assistant_desc))
                        },
                        trailingContent = { CardGroupValue(modeAssistantName) },
                    )
                    item(
                        onClick = { navController.navigate(Screen.AssistantDetail(modeAssistant.id.toString())) },
                        leadingContent = { CardGroupIcon(HugeIcons.Settings03) },
                        supportingContent = { Text(stringResource(R.string.assistant_mode_edit_assistant_desc)) },
                        headlineContent = { Text(stringResource(R.string.assistant_mode_edit_assistant)) },
                        trailingContent = {
                            Icon(HugeIcons.ArrowRight01, contentDescription = null)
                        },
                    )
                    if (modeModelName == null) {
                        item(
                            leadingContent = { CardGroupIcon(HugeIcons.AlertCircle) },
                            supportingContent = {
                                Text(stringResource(R.string.assistant_mode_model_not_set_desc))
                            },
                            headlineContent = { Text(stringResource(R.string.assistant_mode_model_not_set)) },
                        )
                    }
                    formItem(
                        headlineContent = { Text(stringResource(R.string.assistant_mode_model)) },
                        supportingContent = {
                            Text(
                                assistantSetting.chatModelId?.let { stringResource(R.string.assistant_mode_picked_separately) }
                                    ?: stringResource(R.string.assistant_mode_follow_default_model)
                            )
                        },
                        leadingContent = { CardGroupIcon(HugeIcons.AiBrain01) },
                    ) {
                        ModelSelector(
                            modelId = assistantSetting.chatModelId,
                            providers = settings.providers,
                            type = ModelType.CHAT,
                            allowClear = true,
                        ) { model ->
                            // ModelSelector の解除は空の Model なので、既定に従うに戻す
                            updateAssistantSetting {
                                it.copy(chatModelId = if (model.modelId.isBlank()) null else model.id)
                            }
                        }
                    }
                    item(
                        onClick = { showTTSProviderPicker = true },
                        leadingContent = { CardGroupIcon(HugeIcons.VolumeHigh) },
                        supportingContent = { Text(stringResource(R.string.assistant_mode_tts_desc)) },
                        headlineContent = { Text(stringResource(R.string.assistant_mode_tts_provider)) },
                        trailingContent = { CardGroupValue(modeTTSName) },
                    )
                    item(
                        onClick = { showASRProviderPicker = true },
                        leadingContent = { CardGroupIcon(HugeIcons.Mic01) },
                        supportingContent = { Text(stringResource(R.string.assistant_mode_asr_provider_desc)) },
                        headlineContent = { Text(stringResource(R.string.assistant_mode_asr_provider)) },
                        trailingContent = { CardGroupValue(modeASRProvider?.name ?: followSpeechSettings) },
                    )
                    item(
                        onClick = { navController.navigate(Screen.SettingSpeech) },
                        leadingContent = { CardGroupIcon(HugeIcons.Mic01) },
                        supportingContent = { Text(stringResource(R.string.assistant_mode_speech_page_desc)) },
                        headlineContent = { Text(stringResource(R.string.assistant_mode_speech_page)) },
                        trailingContent = {
                            Icon(HugeIcons.ArrowRight01, contentDescription = null)
                        },
                    )
                }
            }


            item {
                CardGroup(title = { Text(stringResource(R.string.assistant_mode_group_speech)) }) {
                    switchItem(
                        checked = assistantSetting.autoSpeak,
                        onCheckedChange = { checked -> updateAssistantSetting { it.copy(autoSpeak = checked) } },
                        leadingContent = { CardGroupIcon(HugeIcons.VolumeHigh) },
                        supportingContent = { Text(stringResource(R.string.assistant_mode_auto_speak_desc)) },
                        headlineContent = { Text(stringResource(R.string.assistant_mode_auto_speak)) },
                    )
                    switchItem(
                        checked = assistantSetting.speakWhileGenerating,
                        onCheckedChange = { checked -> updateAssistantSetting { it.copy(speakWhileGenerating = checked) } },
                        enabled = assistantSetting.autoSpeak,
                        supportingContent = { Text(stringResource(R.string.assistant_mode_stream_speak_desc)) },
                        headlineContent = { Text(stringResource(R.string.assistant_mode_stream_speak)) },
                    )
                    formItem(
                        headlineContent = { Text(stringResource(R.string.assistant_mode_playback_speed)) },
                        supportingContent = { Text(stringResource(R.string.assistant_mode_playback_speed_desc)) },
                        trailingContent = {
                            CardGroupValue("x" + "%.1f".format(playbackSpeed))
                        },
                    ) {
                        Slider(
                            value = playbackSpeed,
                            onValueChange = { playbackSpeed = (it * 10).roundToInt() / 10f },
                            // ドラッグ中はローカルにだけ反映し、手を離したところで保存する（毎回書くと重い）
                            onValueChangeFinished = {
                                updateAssistantSetting { it.copy(playbackSpeed = playbackSpeed) }
                            },
                            valueRange = ASSISTANT_PLAYBACK_SPEED_RANGE,
                            steps = ((ASSISTANT_PLAYBACK_SPEED_RANGE.endInclusive - ASSISTANT_PLAYBACK_SPEED_RANGE.start) * 10)
                                .roundToInt() - 1,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    switchItem(
                        checked = assistantSetting.onlyReadQuoted,
                        onCheckedChange = { checked -> updateAssistantSetting { it.copy(onlyReadQuoted = checked) } },
                        supportingContent = { Text(stringResource(R.string.assistant_mode_only_quoted_desc)) },
                        headlineContent = { Text(stringResource(R.string.assistant_mode_only_quoted)) },
                    )
                    switchItem(
                        checked = assistantSetting.onlyReadOutsideBrackets,
                        onCheckedChange = { checked -> updateAssistantSetting { it.copy(onlyReadOutsideBrackets = checked) } },
                        supportingContent = { Text(stringResource(R.string.assistant_mode_outside_brackets_desc)) },
                        headlineContent = { Text(stringResource(R.string.assistant_mode_outside_brackets)) },
                    )
                    formItem(
                        headlineContent = { Text(stringResource(R.string.assistant_mode_preview)) },
                        supportingContent = { Text(stringResource(R.string.assistant_mode_preview_desc)) },
                    ) {
                        AssistantModeSpeechPreview(
                            provider = modeTTSProvider,
                            speed = playbackSpeed,
                        )
                    }
                }
            }
            item {
                CardGroup(title = { Text(stringResource(R.string.assistant_mode_group_background)) }) {
                    switchItem(
                        checked = assistantSetting.keepAliveInBackground,
                        onCheckedChange = { checked -> setKeepAliveInBackground(checked) },
                        enabled = assistantSetting.enabled,
                        leadingContent = { CardGroupIcon(HugeIcons.Rocket01) },
                        supportingContent = { Text(stringResource(R.string.assistant_mode_keep_alive_desc)) },
                        headlineContent = { Text(stringResource(R.string.assistant_mode_keep_alive)) },
                    )
                    switchItem(
                        checked = assistantSetting.continueWhenScreenOff,
                        onCheckedChange = { checked ->
                            updateAssistantSetting { it.copy(continueWhenScreenOff = checked) }
                        },
                        enabled = assistantSetting.keepAliveInBackground,
                        supportingContent = { Text(stringResource(R.string.assistant_mode_screen_off_desc)) },
                        headlineContent = { Text(stringResource(R.string.assistant_mode_screen_off)) },
                    )
                    switchItem(
                        checked = assistantSetting.autoStartOnBoot,
                        onCheckedChange = { checked ->
                            updateAssistantSetting { it.copy(autoStartOnBoot = checked) }
                        },
                        enabled = assistantSetting.keepAliveInBackground,
                        supportingContent = { Text(stringResource(R.string.assistant_mode_boot_desc)) },
                        headlineContent = { Text(stringResource(R.string.assistant_mode_boot)) },
                    )
                    switchItem(
                        checked = assistantSetting.openAppWhenLaunched,
                        onCheckedChange = { checked ->
                            updateAssistantSetting { it.copy(openAppWhenLaunched = checked) }
                        },
                        leadingContent = { CardGroupIcon(HugeIcons.Zap) },
                        supportingContent = { Text(stringResource(R.string.assistant_mode_open_app_desc)) },
                        headlineContent = { Text(stringResource(R.string.assistant_mode_open_app)) },
                    )
                    item(
                        onClick = { openBatteryOptimizationSettings(context, ignoringBatteryOptimizations) },
                        leadingContent = { CardGroupIcon(HugeIcons.SmartPhone01) },
                        supportingContent = {
                            Text(
                                stringResource(
                                    if (ignoringBatteryOptimizations) {
                                        R.string.assistant_mode_battery_on
                                    } else {
                                        R.string.assistant_mode_battery_off
                                    }
                                )
                            )
                        },
                        headlineContent = { Text(stringResource(R.string.assistant_mode_battery)) },
                        trailingContent = {
                            Icon(HugeIcons.ArrowRight01, contentDescription = null)
                        },
                    )
                }
            }
        }
    }

    if (showTTSProviderPicker) {
        AssistantModeProviderSheet(
            providers = settings.ttsProviders.map { provider ->
                provider.id to when (provider) {
                    is TTSProviderSetting.SystemTTS -> provider.name.ifBlank { systemTtsLabel }
                    else -> provider.name.ifBlank { provider.id.toString() }
                }
            },
            selectedId = assistantSetting.ttsProviderId,
            // 未選択のときは音声設定ではなく OS 標準の読み上げにフォールバックする
            followDefaultLabel = systemTtsLabel,
            onFollowDefault = { updateAssistantSetting { it.copy(ttsProviderId = null) } },
            onSelect = { id -> updateAssistantSetting { it.copy(ttsProviderId = id) } },
            onManage = {
                showTTSProviderPicker = false
                navController.navigate(Screen.SettingSpeech)
            },
            manageLabel = stringResource(R.string.assistant_mode_speech_page),
            onDismiss = { showTTSProviderPicker = false },
        )
    }

    if (showASRProviderPicker) {
        AssistantModeProviderSheet(
            providers = settings.asrProviders.map { it.id to it.name },
            selectedId = assistantSetting.asrProviderId,
            followDefaultLabel = followSpeechSettings,
            onFollowDefault = { updateAssistantSetting { it.copy(asrProviderId = null) } },
            onSelect = { id -> updateAssistantSetting { it.copy(asrProviderId = id) } },
            onManage = {
                showASRProviderPicker = false
                navController.navigate(Screen.SettingSpeech)
            },
            manageLabel = stringResource(R.string.assistant_mode_speech_page),
            onDismiss = { showASRProviderPicker = false },
        )
    }
}



/** サマリー欄の一行：アイコン + 項目名 + 現在の値 */
@Composable
private fun AssistantModeSummaryRow(
    icon: ImageVector,
    label: String,
    value: String,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            modifier = Modifier.size(16.dp),
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMediumEmphasized,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
            textAlign = androidx.compose.ui.text.style.TextAlign.End,
        )
    }
}

/**
 * アシスタントモードで使うエンジンと速度のまま、テスト文を読み上げる。
 *
 * 画面標準の LocalTTSState はアプリ本体の設定に従ってしまうので、ここだけ上書きした状態を作る。
 */
@Composable
private fun AssistantModeSpeechPreview(
    provider: TTSProviderSetting?,
    speed: Float,
) {
    val tts = rememberCustomTtsState(
        providerOverride = provider,
        speedOverride = speed,
    )
    val isSpeaking by tts.isSpeaking.collectAsStateWithLifecycle()
    val isAvailable by tts.isAvailable.collectAsStateWithLifecycle()
    val error by tts.error.collectAsStateWithLifecycle()
    val testText = stringResource(R.string.setting_tts_page_test_text)
    val height = ButtonDefaults.ExtraSmallContainerHeight

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = when {
                provider == null -> stringResource(R.string.assistant_mode_preview_no_provider)
                !isAvailable -> stringResource(R.string.assistant_mode_preview_unavailable)
                error != null -> error.orEmpty()
                else -> stringResource(R.string.assistant_mode_preview_ready, "%.1f".format(speed))
            },
            style = MaterialTheme.typography.bodySmall,
            color = if (error != null) {
                MaterialTheme.colorScheme.error
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
        )
        Button(
            onClick = {
                if (isSpeaking) {
                    tts.stop()
                } else {
                    tts.speak(testText)
                }
            },
            enabled = isAvailable,
            shapes = ButtonDefaults.shapesFor(height),
            modifier = Modifier.heightIn(min = height),
        ) {
            Icon(
                imageVector = if (isSpeaking) HugeIcons.StopCircle else HugeIcons.VolumeHigh,
                contentDescription = null,
                modifier = Modifier.size(ButtonDefaults.iconSizeFor(height)),
            )
            Text(
                text = stringResource(if (isSpeaking) R.string.stop else R.string.test_tts),
                style = ButtonDefaults.textStyleFor(height),
                modifier = Modifier.padding(start = ButtonDefaults.iconSpacingFor(height)),
            )
        }
    }
}

/** ピッカーの 1 行 */
@Composable
private fun AssistantModePickerRow(
    label: String,
    supporting: String?,
    selected: Boolean,
    onClick: () -> Unit,
) {
    ListItem(
        headlineContent = {
            Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis)
        },
        supportingContent = supporting?.let {
            {
                Text(
                    text = it,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        },
        trailingContent = {
            RadioButton(selected = selected, onClick = null)
        },
        colors = ListItemDefaults.colors(
            containerColor = if (selected) {
                MaterialTheme.colorScheme.surfaceContainerHigh
            } else {
                Color.Transparent
            }
        ),
        modifier = Modifier
            .clip(CircleShape)
            .clickable(onClick = onClick),
    )
}


/** 音声エンジン用のシート。「音声設定に従う」以外にプロバイダ管理へ抜ける欄も出す */
@Composable
private fun AssistantModeProviderSheet(
    providers: List<Pair<Uuid, String>>,
    selectedId: Uuid?,
    followDefaultLabel: String,
    onFollowDefault: () -> Unit,
    onSelect: (Uuid) -> Unit,
    onManage: () -> Unit,
    manageLabel: String,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberBottomSheetState(
        initialValue = SheetValue.Hidden,
        enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
    )
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = stringResource(R.string.assistant_mode_provider_sheet_title),
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.padding(vertical = 8.dp),
            )
            Column(
                modifier = Modifier
                    .heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                AssistantModePickerRow(
                    label = followDefaultLabel,
                    supporting = null,
                    selected = selectedId == null,
                    onClick = {
                        onFollowDefault()
                        onDismiss()
                    },
                )
                providers.forEach { (id, name) ->
                    AssistantModePickerRow(
                        label = name,
                        supporting = null,
                        selected = id == selectedId,
                        onClick = {
                            onSelect(id)
                            onDismiss()
                        },
                    )
                }
            }
            ListItem(
                leadingContent = {
                    Icon(HugeIcons.Settings03, contentDescription = null)
                },
                headlineContent = { Text(manageLabel) },
                trailingContent = {
                    Icon(HugeIcons.ArrowRight01, contentDescription = null)
                },
                colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                modifier = Modifier
                    .clip(CircleShape)
                    .clickable(onClick = onManage),
            )
        }
    }
}

private fun isIgnoringBatteryOptimization(context: Context): Boolean =
    context.getSystemService(PowerManager::class.java)?.isIgnoringBatteryOptimizations(context.packageName) == true

/** 常駐が電池節約で殺されないよう、バッテリー最適化の除外設定へ誘導する。無い ROM ではアプリ情報画面に落とす。 */
@SuppressLint("BatteryLife")
private fun openBatteryOptimizationSettings(context: Context, ignoring: Boolean) {
    val intents = buildList {
        if (!ignoring) {
            add(
                Intent(
                    SystemSettings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                    "package:${context.packageName}".toUri()
                )
            )
        }
        add(Intent(SystemSettings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
        add(
            Intent(
                SystemSettings.ACTION_APPLICATION_DETAILS_SETTINGS,
                "package:${context.packageName}".toUri()
            )
        )
    }
    for (intent in intents) {
        try {
            context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            return
        } catch (_: ActivityNotFoundException) {
            // 次の候補を試す
        }
    }
}

/** デジタルアシスタントの切り替え画面を開く。無い端末では音声設定、それも無ければアプリ情報へ。 */
private fun openSystemAssistantSettings(context: Context) {
    val intents = listOf(
        Intent("android.settings.ASSIST"),
        Intent(SystemSettings.ACTION_VOICE_INPUT_SETTINGS),
        Intent(
            SystemSettings.ACTION_APPLICATION_DETAILS_SETTINGS,
            "package:${context.packageName}".toUri()
        ),
    )
    for (intent in intents) {
        try {
            context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            return
        } catch (_: ActivityNotFoundException) {
            // 次の候補を試す
        }
    }
}


