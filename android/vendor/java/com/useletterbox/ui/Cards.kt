package com.useletterbox.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.useletterbox.ChatStore

/** A card in the chat, on a soft grey. */
@Composable
internal fun ChatCard(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Surface(
        modifier.fillMaxWidth(),
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        content = content,
    )
}

@Composable
internal fun ErrorLine(text: String, modifier: Modifier = Modifier) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Icon(ChatIcons.Error, null, Modifier.size(16.dp), tint = MaterialTheme.colorScheme.error)
        Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
    }
}

/**
 * "Answers from AI": asked before the first message, so nothing they write
 * reaches the AI until they agree (Google Play's AI content rules). They can
 * always choose a person instead.
 */
@Composable
internal fun ConsentCard(store: ChatStore, error: String?) {
    var busy by remember { mutableStateOf(false) }
    val haptics = LocalHapticFeedback.current
    fun answer(granted: Boolean) {
        busy = true
        haptics.performHapticFeedback(HapticFeedbackType.ContextClick)
        store.launch {
            consent(granted)
            busy = false
        }
    }
    ChatCard {
        Column(Modifier.padding(20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                CardIcon(ChatIcons.Sparkles)
                Text(store.s("aiConsentTitle"), style = MaterialTheme.typography.titleMedium)
            }
            Spacer(Modifier.height(12.dp))
            Text(store.s("aiConsentBody"), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (error != null) ErrorLine(error, Modifier.padding(top = 10.dp))
            Spacer(Modifier.height(18.dp))
            Button(
                onClick = { answer(true) },
                enabled = !busy,
                colors = brandButtonColors(),
                modifier = Modifier.fillMaxWidth().height(52.dp),
            ) {
                Text(store.s("aiConsentAccept"), style = MaterialTheme.typography.titleSmall)
            }
            Spacer(Modifier.height(8.dp))
            FilledTonalButton(
                onClick = { answer(false) },
                enabled = !busy,
                colors = greyButtonColors(),
                modifier = Modifier.fillMaxWidth().height(52.dp),
            ) {
                Icon(ChatIcons.Person, null, Modifier.size(ButtonDefaults.IconSize))
                Spacer(Modifier.size(ButtonDefaults.IconSpacing))
                Text(store.s("talkToPerson"), style = MaterialTheme.typography.titleSmall)
            }
        }
    }
}

private val FACES = listOf("😞", "🙁", "😐", "🙂", "😄")

/** "How was this chat?", once the chat has ended. */
@Composable
internal fun RatingCard(store: ChatStore) {
    val look = LocalLook.current
    val haptics = LocalHapticFeedback.current
    var score by rememberSaveable { mutableStateOf<Int?>(null) }
    var comment by rememberSaveable { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    ChatCard {
        Column(Modifier.padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(store.s("howWasChat"), style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
            Spacer(Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                (1..5).forEach { value ->
                    val picked = score == value
                    val size by animateFloatAsState(if (picked) 1.15f else 1f, spring(dampingRatio = 0.5f), label = "face")
                    Box(
                        Modifier
                            .size(52.dp)
                            .scale(size)
                            .background(if (picked) look.brandSoft else MaterialTheme.colorScheme.surfaceContainer, CircleShape)
                            .clickable(role = Role.RadioButton) {
                                haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                                score = value
                            }
                            .alpha(if (score == null || picked) 1f else 0.4f)
                            .semantics {
                                contentDescription = store.s("face$value")
                                selected = picked
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(FACES[value - 1], fontSize = 28.sp)
                    }
                }
            }
            AnimatedVisibility(score != null, enter = fadeIn() + expandVertically()) {
                Column(Modifier.padding(top = 16.dp)) {
                    OutlinedTextField(
                        value = comment,
                        onValueChange = { comment = it },
                        placeholder = { Text(store.s("addComment")) },
                        modifier = Modifier.fillMaxWidth(),
                        maxLines = 4,
                        shape = RoundedCornerShape(16.dp),
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                        colors = fieldColors(),
                    )
                    Spacer(Modifier.height(10.dp))
                    Button(
                        onClick = {
                            val value = score ?: return@Button
                            busy = true
                            store.launch {
                                rate(value, comment.trim())
                                busy = false
                            }
                            haptics.performHapticFeedback(HapticFeedbackType.Confirm)
                        },
                        enabled = !busy,
                        colors = brandButtonColors(),
                        modifier = Modifier.fillMaxWidth().height(52.dp),
                    ) {
                        Text(store.s("sendFeedback"), style = MaterialTheme.typography.titleSmall)
                    }
                }
            }
        }
    }
}

/** Offers notifications after they've written, never at launch. */
@Composable
internal fun NotifyCard(store: ChatStore, onTurnOn: () -> Unit) {
    ChatCard {
        Row(
            Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            CardIcon(ChatIcons.Bell)
            Text(store.s("notifyCard"), Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
            FilledTonalButton(onClick = onTurnOn, colors = softButtonColors()) {
                Text(store.s("notifyTurnOn"), style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

/** "Report this answer" on an AI message. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ReportSheet(store: ChatStore, onSend: (String?) -> Unit, onDismiss: () -> Unit) {
    val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var reason by rememberSaveable { mutableStateOf("") }
    val focus = remember { FocusRequester() }
    val haptics = LocalHapticFeedback.current
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheet, containerColor = MaterialTheme.colorScheme.surfaceContainerLow) {
        Column(Modifier.padding(horizontal = 24.dp).padding(bottom = 16.dp).navigationBarsPadding().imePadding()) {
            Text(store.s("reportAnswer"), style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.height(16.dp))
            OutlinedTextField(
                value = reason,
                onValueChange = { reason = it },
                placeholder = { Text(store.s("reportPlaceholder")) },
                modifier = Modifier.fillMaxWidth().focusRequester(focus),
                minLines = 3,
                maxLines = 6,
                shape = RoundedCornerShape(16.dp),
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                colors = fieldColors(),
            )
            Spacer(Modifier.height(16.dp))
            Button(
                onClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.Confirm)
                    onSend(reason.trim().ifEmpty { null })
                },
                colors = brandButtonColors(),
                modifier = Modifier.fillMaxWidth().height(52.dp),
            ) {
                Text(store.s("reportSend"), style = MaterialTheme.typography.titleSmall)
            }
        }
    }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
}

/** Text fields on cards: white (or the darkest grey) inside, the brand's color when focused. */
@Composable
internal fun fieldColors() = OutlinedTextFieldDefaults.colors(
    focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
    focusedBorderColor = LocalLook.current.brand,
    unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
    cursorColor = LocalLook.current.brand,
    focusedLabelColor = LocalLook.current.brand,
)
