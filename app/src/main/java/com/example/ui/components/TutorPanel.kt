package com.example.ui.components

import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ai.TutorChatMessage
import com.example.ai.TutorContextPayload
import com.example.ai.buildQuickAskChips
import com.example.ui.theme.*

@Composable
fun SheetTabSwitcher(
    activeTab: BottomSheetTab,
    hasSelectedMuscle: Boolean,
    onSelectTab: (BottomSheetTab) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = CardEspresso,
        border = BorderStroke(1.dp, CardBorderGold),
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .padding(bottom = 10.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(3.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            TabPill(
                label = "Inspector",
                selected = activeTab == BottomSheetTab.INSPECTOR,
                showGoldDot = false,
                onClick = { onSelectTab(BottomSheetTab.INSPECTOR) },
                testTag = "sheet_tab_inspector",
                modifier = Modifier.weight(1f)
            )
            TabPill(
                label = "Ask Tutor",
                selected = activeTab == BottomSheetTab.TUTOR,
                showGoldDot = hasSelectedMuscle,
                onClick = { onSelectTab(BottomSheetTab.TUTOR) },
                testTag = "sheet_tab_tutor",
                modifier = Modifier.weight(1f)
            )
        }
    }
}

enum class BottomSheetTab {
    INSPECTOR,
    TUTOR
}

@Composable
private fun TabPill(
    label: String,
    selected: Boolean,
    showGoldDot: Boolean,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(999.dp),
        color = if (selected) BurnishedGold else CardEspresso.copy(alpha = 0f),
        modifier = modifier
            .heightIn(min = 38.dp)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                color = if (selected) VoidBlack else IvoryMuted
            )
            if (showGoldDot) {
                Spacer(modifier = Modifier.width(6.dp))
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .background(if (selected) VoidBlack else BurnishedGold, CircleShape)
                )
            }
        }
    }
}

@Composable
fun TutorPanel(
    contextPayload: TutorContextPayload,
    messages: List<TutorChatMessage>,
    streamingText: String,
    isLoading: Boolean,
    errorMessage: String?,
    onSendQuestion: (String) -> Unit,
    onRetry: () -> Unit = {},
    onClearChat: () -> Unit,
    modifier: Modifier = Modifier
) {
    var inputText by remember { mutableStateOf("") }
    val quickChips = remember(contextPayload) { buildQuickAskChips(contextPayload) }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Live context badge + Clear button
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = CardEspresso,
                border = BorderStroke(1.dp, GoldSoft.copy(alpha = 0.75f)),
                modifier = Modifier.weight(1f)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .background(BurnishedGold, CircleShape)
                    )
                    Text(
                        text = contextPayload.badgeSummary,
                        style = MaterialTheme.typography.labelSmall,
                        color = BurnishedGold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            if (messages.isNotEmpty() || errorMessage != null) {
                Surface(
                    onClick = onClearChat,
                    shape = RoundedCornerShape(999.dp),
                    color = CardEspresso,
                    border = BorderStroke(1.dp, CardBorderGold),
                    modifier = Modifier
                        .heightIn(min = 36.dp)
                        .testTag("tutor_clear_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteSweep,
                            contentDescription = "Clear conversation",
                            tint = IvoryMuted,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = "Clear",
                            style = MaterialTheme.typography.labelSmall,
                            color = IvoryMuted
                        )
                    }
                }
            }
        }

        // Chat transcript
        if (messages.isEmpty() && !isLoading && streamingText.isEmpty() && errorMessage == null) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = CardEspresso.copy(alpha = 0.75f),
                border = BorderStroke(1.dp, CardBorderGold.copy(alpha = 0.65f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        tint = BurnishedGold,
                        modifier = Modifier.size(20.dp)
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(
                            text = "Biomechanics Tutor ready",
                            style = MaterialTheme.typography.titleSmall,
                            color = IvoryPrimary
                        )
                        Text(
                            text = "Rotate or tap any muscle in 3D while asking questions. Answers stay grounded in the live joint angle, compressive vs. tensile loads, and tapped anatomy.",
                            style = MaterialTheme.typography.bodySmall,
                            color = IvoryMuted
                        )
                    }
                }
            }
        } else {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                messages.forEach { msg ->
                    TutorMessageBubble(message = msg)
                }

                if (streamingText.isNotEmpty()) {
                    TutorMessageBubble(
                        message = TutorChatMessage(id = "streaming", isUser = false, text = streamingText),
                        isStreaming = true
                    )
                } else if (isLoading) {
                    GoldPulsingLoader()
                }
            }
        }

        if (errorMessage != null) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = StateCompression.copy(alpha = 0.14f),
                border = BorderStroke(1.dp, StateCompression.copy(alpha = 0.7f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ErrorOutline,
                        contentDescription = null,
                        tint = StateSelected,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = errorMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = IvoryPrimary,
                        modifier = Modifier.weight(1f)
                    )
                    if (messages.any { it.isUser } && !isLoading) {
                        Surface(
                            onClick = onRetry,
                            shape = RoundedCornerShape(999.dp),
                            color = CardEspresso,
                            border = BorderStroke(1.dp, BurnishedGold),
                            modifier = Modifier
                                .heightIn(min = 34.dp)
                                .testTag("tutor_retry_button")
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            ) {
                                Text(
                                    text = "Retry",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = BurnishedGold
                                )
                            }
                        }
                    }
                }
            }
        }

        // 3 dynamic scrollable quick-ask chips
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            quickChips.forEachIndexed { idx, chipText ->
                Surface(
                    onClick = { if (!isLoading) onSendQuestion(chipText) },
                    shape = RoundedCornerShape(999.dp),
                    color = CardEspresso,
                    border = BorderStroke(1.dp, BurnishedGold.copy(alpha = 0.7f)),
                    modifier = Modifier
                        .heightIn(min = 40.dp)
                        .testTag("tutor_chip_$idx")
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Text(
                            text = chipText,
                            style = MaterialTheme.typography.labelSmall,
                            color = IvoryPrimary,
                            maxLines = 1
                        )
                    }
                }
            }
        }

        // Input bar + Send button (48.dp touch target)
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = inputText,
                onValueChange = { inputText = it },
                placeholder = {
                    Text(
                        text = "Ask about this joint or muscle…",
                        style = MaterialTheme.typography.bodySmall,
                        color = IvorySubtle
                    )
                },
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyMedium.copy(color = IvoryPrimary),
                shape = RoundedCornerShape(16.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = CardEspresso,
                    unfocusedContainerColor = CardEspresso,
                    focusedBorderColor = BurnishedGold,
                    unfocusedBorderColor = CardBorderGold,
                    cursorColor = BurnishedGold
                ),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                keyboardActions = KeyboardActions(
                    onSend = {
                        val trimmed = inputText.trim()
                        if (trimmed.isNotEmpty() && !isLoading) {
                            onSendQuestion(trimmed)
                            inputText = ""
                        }
                    }
                ),
                modifier = Modifier
                    .weight(1f)
                    .testTag("tutor_input")
            )

            Surface(
                shape = CircleShape,
                color = if (inputText.isNotBlank() && !isLoading) BurnishedGold else CardEspresso,
                border = BorderStroke(1.dp, if (inputText.isNotBlank() && !isLoading) BurnishedGold else CardBorderGold)
            ) {
                IconButton(
                    onClick = {
                        val trimmed = inputText.trim()
                        if (trimmed.isNotEmpty() && !isLoading) {
                            onSendQuestion(trimmed)
                            inputText = ""
                        }
                    },
                    enabled = inputText.isNotBlank() && !isLoading,
                    modifier = Modifier.testTag("tutor_send_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Send,
                        contentDescription = "Send question",
                        tint = if (inputText.isNotBlank() && !isLoading) VoidBlack else IvorySubtle,
                        modifier = Modifier.size(19.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun TutorMessageBubble(
    message: TutorChatMessage,
    isStreaming: Boolean = false
) {
    val alignment = if (message.isUser) Alignment.CenterEnd else Alignment.CenterStart
    val bgColor = if (message.isUser) CardHighlightBg else CardEspresso
    val borderColor = if (message.isUser) BurnishedGold.copy(alpha = 0.7f) else CardBorderGold

    Box(modifier = Modifier.fillMaxWidth(), contentAlignment = alignment) {
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = bgColor,
            border = BorderStroke(1.dp, borderColor),
            modifier = Modifier.fillMaxWidth(if (message.isUser) 0.86f else 0.98f)
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text(
                    text = parseInlineBold(message.text),
                    fontFamily = BodyFontFamily,
                    fontSize = 12.5.sp,
                    lineHeight = 18.sp,
                    color = IvoryPrimary
                )
                if (isStreaming) {
                    Text(
                        text = "Streaming…",
                        style = MaterialTheme.typography.labelSmall,
                        color = BurnishedGold
                    )
                }
            }
        }
    }
}

@Composable
private fun GoldPulsingLoader() {
    val infiniteTransition = rememberInfiniteTransition(label = "gold_pulse")
    val pulse by infiniteTransition.animateFloat(
        initialValue = 0.35f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 700, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse_alpha"
    )
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = CardEspresso,
        border = BorderStroke(1.dp, GoldSoft.copy(alpha = 0.7f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .alpha(pulse)
                    .background(BurnishedGold, CircleShape)
            )
            Text(
                text = "Analyzing live 3D biomechanics…",
                style = MaterialTheme.typography.bodySmall,
                color = BurnishedGold,
                modifier = Modifier.alpha(pulse)
            )
        }
    }
}

private fun parseInlineBold(raw: String): AnnotatedString = buildAnnotatedString {
    var cursor = 0
    while (cursor < raw.length) {
        val open = raw.indexOf("**", cursor)
        if (open < 0) {
            append(raw.substring(cursor))
            break
        }
        val close = raw.indexOf("**", open + 2)
        if (close < 0) {
            append(raw.substring(cursor))
            break
        }
        append(raw.substring(cursor, open))
        withStyle(SpanStyle(color = BurnishedGold, fontWeight = FontWeight.Bold)) {
            append(raw.substring(open + 2, close))
        }
        cursor = close + 2
    }
}
