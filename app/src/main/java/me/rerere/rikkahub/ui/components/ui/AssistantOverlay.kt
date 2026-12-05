package me.rerere.rikkahub.ui.components.ui

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.flow.collect
import me.rerere.hugeicons.HugeIcons
import me.rerere.hugeicons.stroke.Brain02
import me.rerere.hugeicons.stroke.Cancel01
import me.rerere.hugeicons.stroke.Mic01
import me.rerere.hugeicons.stroke.Mic02
import me.rerere.rikkahub.R
import me.rerere.rikkahub.data.datastore.Settings
import me.rerere.rikkahub.data.datastore.getAssistantModeAssistant
import kotlin.math.abs
import kotlin.math.sin

private enum class AssistantOverlayState {
    Idle,
    Listening,
    Thinking,
    Answer,
    Error,
}

private object VoicePalette {
    val blue = Color(0xFF65A9FF)
    val cyan = Color(0xFF6CE5E8)
    val violet = Color(0xFF9A7BFF)
    val pink = Color(0xFFEF8FCB)
    val teal = Color(0xFF56D6C5)
}

/** Full-screen voice assistant surface launched by the system assistant shortcut. */
@Composable
fun AssistantOverlay(
    settings: Settings,
    isListening: Boolean,
    isThinking: Boolean,
    userText: String?,
    assistantText: String?,
    onError: Boolean,
    onStartListening: () -> Unit,
    onStopListening: () -> Unit,
    onModelClick: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val assistantName = settings.getAssistantModeAssistant().name
        .ifBlank { stringResource(R.string.assistant_mode_digital_assistant) }
    val overlayState = when {
        onError -> AssistantOverlayState.Error
        isListening -> AssistantOverlayState.Listening
        isThinking -> AssistantOverlayState.Thinking
        !assistantText.isNullOrBlank() -> AssistantOverlayState.Answer
        else -> AssistantOverlayState.Idle
    }
    val interactionSource = remember { MutableInteractionSource() }
    var isMicPressed by remember { mutableStateOf(false) }
    LaunchedEffect(interactionSource) {
        interactionSource.interactions.collect { interaction ->
            when (interaction) {
                is PressInteraction.Press -> isMicPressed = true
                is PressInteraction.Release, is PressInteraction.Cancel -> isMicPressed = false
            }
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFF090B13),
                        Color(0xFF10101C),
                        Color(0xFF080A10),
                    ),
                ),
            ),
    ) {
        AmbientGlow(
            color = if (isListening) VoicePalette.cyan else VoicePalette.violet,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .offset(y = (-180).dp)
                .size(480.dp),
        )
        AmbientGlow(
            color = if (isListening) VoicePalette.blue else VoicePalette.violet,
            modifier = Modifier.align(Alignment.Center).size(460.dp),
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = assistantName,
                        style = MaterialTheme.typography.titleLarge,
                        color = Color.White,
                    )
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = stringResource(
                            when (overlayState) {
                                AssistantOverlayState.Listening -> R.string.assistant_mode_listening
                                AssistantOverlayState.Thinking -> R.string.assistant_mode_thinking
                                AssistantOverlayState.Error -> R.string.assistant_mode_error
                                else -> R.string.assistant_mode_digital_assistant
                            },
                        ),
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White.copy(alpha = 0.58f),
                    )
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.08f)),
                ) {
                    Icon(
                        imageVector = HugeIcons.Cancel01,
                        contentDescription = stringResource(R.string.assistant_mode_cancel),
                        tint = Color.White.copy(alpha = 0.82f),
                    )
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center,
            ) {
                Crossfade(targetState = overlayState, label = "assistantLiveState") { state ->
                    when (state) {
                        AssistantOverlayState.Error -> StateMessage(
                            text = stringResource(R.string.assistant_mode_error),
                            color = colors.error,
                        )

                        AssistantOverlayState.Idle -> Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                        ) {
                            VoiceOrb(active = false)
                            Spacer(Modifier.height(28.dp))
                            Text(
                                text = stringResource(R.string.assistant_mode_tap_to_speak),
                                style = MaterialTheme.typography.titleMedium,
                                color = Color.White.copy(alpha = 0.72f),
                                textAlign = TextAlign.Center,
                            )
                        }

                        AssistantOverlayState.Listening -> Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                        ) {
                            VoiceOrb(active = true)
                            Spacer(Modifier.height(28.dp))
                            Text(
                                text = userText?.takeIf { it.isNotBlank() }
                                    ?: stringResource(R.string.assistant_mode_listening),
                                style = MaterialTheme.typography.titleMediumEmphasized,
                                color = Color.White,
                                textAlign = TextAlign.Center,
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }

                        AssistantOverlayState.Thinking -> Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                        ) {
                            VoiceOrb(active = true)
                            Spacer(Modifier.height(28.dp))
                            userText?.takeIf { it.isNotBlank() }?.let {
                                Text(
                                    text = it,
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = Color.White.copy(alpha = 0.62f),
                                    textAlign = TextAlign.Center,
                                    maxLines = 3,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Spacer(Modifier.height(12.dp))
                            }
                            Text(
                                text = stringResource(R.string.assistant_mode_thinking),
                                style = MaterialTheme.typography.titleMedium,
                                color = Color.White.copy(alpha = 0.86f),
                            )
                        }

                        AssistantOverlayState.Answer -> Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                        ) {
                            VoiceOrb(active = false, modifier = Modifier.size(148.dp))
                            Spacer(Modifier.height(24.dp))
                            userText?.takeIf { it.isNotBlank() }?.let {
                                Text(
                                    text = it,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = Color.White.copy(alpha = 0.55f),
                                    textAlign = TextAlign.Center,
                                    maxLines = 3,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(horizontal = 20.dp),
                                )
                                Spacer(Modifier.height(16.dp))
                            }
                            Surface(
                                shape = RoundedCornerShape(28.dp),
                                color = Color.White.copy(alpha = 0.07f),
                                modifier = Modifier.widthIn(max = 520.dp),
                            ) {
                                Text(
                                    text = assistantText.orEmpty(),
                                    style = MaterialTheme.typography.bodyLarge.copy(lineHeight = 28.sp),
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 22.dp, vertical = 20.dp),
                                    maxLines = 10,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }

            if (isListening || isThinking) {
                VoiceWaveform(
                    active = isListening || isThinking,
                    color = if (isListening) colors.tertiary else colors.primary,
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .width(120.dp)
                        .height(26.dp),
                )
                Spacer(Modifier.height(14.dp))
            } else {
                Spacer(Modifier.height(40.dp))
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(
                    onClick = onModelClick,
                    modifier = Modifier
                        .size(52.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.08f)),
                ) {
                    Icon(
                        imageVector = HugeIcons.Brain02,
                        contentDescription = stringResource(R.string.assistant_mode_model_switch),
                        modifier = Modifier.size(24.dp),
                        tint = Color.White.copy(alpha = 0.82f),
                    )
                }
                Spacer(Modifier.weight(1f))
                val micBackground = if (isListening) Color(0xFF17334E) else Color(0xFF29243C)
                val micForeground = if (isListening) Color(0xFFB9E7FF) else Color(0xFFE6DAFF)
                Surface(
                    modifier = Modifier
                        .size(76.dp)
                        .clickable(
                            interactionSource = interactionSource,
                            indication = null,
                            onClick = {
                                if (isListening) onStopListening() else onStartListening()
                            },
                        ),
                    shape = CircleShape,
                    color = if (isMicPressed) Color.Transparent else micBackground,
                    tonalElevation = if (isMicPressed) 8.dp else 4.dp,
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .then(
                                if (isMicPressed) {
                                    Modifier.background(
                                        Brush.radialGradient(
                                            listOf(
                                                Color.Cyan.copy(alpha = 0.9f),
                                                VoicePalette.violet.copy(alpha = 0.62f),
                                            ),
                                        ),
                                    )
                                } else {
                                    Modifier
                                },
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = if (isListening) HugeIcons.Mic02 else HugeIcons.Mic01,
                            contentDescription = stringResource(
                                if (isListening) R.string.assistant_mode_listening
                                else R.string.assistant_mode_tap_to_speak,
                            ),
                            modifier = Modifier.size(34.dp),
                            tint = if (isMicPressed) Color.DarkGray else micForeground,
                        )
                    }
                }
                Spacer(Modifier.weight(1f))
                Spacer(Modifier.size(52.dp))
            }
        }
    }
}

@Composable
private fun AmbientGlow(color: Color, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier.background(
            Brush.radialGradient(
                colors = listOf(color.copy(alpha = 0.24f), color.copy(alpha = 0.08f), Color.Transparent),
            ),
            CircleShape,
        ),
    )
}

@Composable
private fun VoiceOrb(active: Boolean, modifier: Modifier = Modifier.size(224.dp)) {
    val transition = rememberInfiniteTransition(label = "voiceOrb")
    val pulse by transition.animateFloat(
        initialValue = 0.96f,
        targetValue = if (active) 1.06f else 1.015f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = if (active) 980 else 2200,
                easing = FastOutSlowInEasing,
            ),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "orbPulse",
    )
    androidx.compose.foundation.Canvas(modifier = modifier) {
        val center = Offset(size.width / 2f, size.height / 2f)
        val orbRadius = size.minDimension * 0.29f * pulse
        val glowRadius = size.minDimension * if (active) 0.48f else 0.42f
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    VoicePalette.cyan.copy(alpha = if (active) 0.45f else 0.3f),
                    VoicePalette.violet.copy(alpha = 0.24f),
                    Color.Transparent,
                ),
                center = center,
                radius = glowRadius,
            ),
            radius = glowRadius,
            center = center,
        )
        drawCircle(
            brush = Brush.sweepGradient(
                colors = listOf(
                    VoicePalette.blue,
                    VoicePalette.violet,
                    VoicePalette.pink,
                    VoicePalette.teal,
                    VoicePalette.blue,
                ),
                center = center,
            ),
            radius = orbRadius,
            center = center,
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color.White.copy(alpha = 0.52f), Color.Transparent),
                center = Offset(center.x - orbRadius * 0.38f, center.y - orbRadius * 0.48f),
                radius = orbRadius * 0.92f,
            ),
            radius = orbRadius,
            center = center,
        )
        if (active) {
            drawCircle(
                color = Color.White.copy(alpha = 0.16f),
                radius = orbRadius * 1.32f,
                center = center,
                style = Stroke(width = 1.dp.toPx()),
            )
        }
    }
}

@Composable
private fun VoiceWaveform(active: Boolean, color: Color, modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "voiceWaveform")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (Math.PI * 2).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1100, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "wavePhase",
    )
    androidx.compose.foundation.Canvas(modifier = modifier) {
        val count = 17
        val barWidth = 3.dp.toPx()
        val gap = (size.width - count * barWidth) / (count - 1)
        val centerIndex = (count - 1) / 2f
        repeat(count) { index ->
            val distance = abs(index - centerIndex) / centerIndex
            val envelope = (1f - distance).coerceAtLeast(0.12f)
            val wave = 0.18f + 0.82f * abs(sin(phase + index * 0.64f))
            val barHeight = if (active) {
                (4.dp.toPx() + 20.dp.toPx() * envelope * wave)
            } else {
                4.dp.toPx()
            }
            val left = index * (barWidth + gap)
            drawRoundRect(
                color = color.copy(alpha = if (active) 0.88f else 0.36f),
                topLeft = Offset(left, (size.height - barHeight) / 2f),
                size = Size(barWidth, barHeight),
                cornerRadius = CornerRadius(barWidth / 2f),
            )
        }
    }
}

@Composable
private fun StateMessage(text: String, color: Color) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleMedium,
        color = color,
        textAlign = TextAlign.Center,
        modifier = Modifier.padding(horizontal = 24.dp),
    )
}
