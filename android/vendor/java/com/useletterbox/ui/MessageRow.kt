package com.useletterbox.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.graphics.BitmapFactory
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.useletterbox.ChatConfig
import com.useletterbox.ChatFile
import com.useletterbox.ChatMessage
import com.useletterbox.ChatStore
import com.useletterbox.PendingMessage
import com.useletterbox.ReviewRequest
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.ui.graphics.ImageBitmap
import androidx.core.graphics.drawable.toBitmap
import androidx.core.net.toUri
import com.useletterbox.TypingAuthor

private val AVATAR = 32.dp
private val AVATAR_GAP = 8.dp
/** Names and notes line up with the bubbles' text. */
private val TEXT_INSET = AVATAR + AVATAR_GAP + 14.dp

/**
 * A message in the chat: theirs on the end in the brand's color, the team's
 * at the start with who wrote it. AI answers say so, can be reported, and
 * note that AI can make mistakes.
 */
@Composable
internal fun MessageRow(
    message: ChatMessage,
    config: ChatConfig,
    store: ChatStore,
    first: Boolean,
    last: Boolean,
    status: String?,
    showChoices: Boolean,
    showAiNote: Boolean,
    onReport: () -> Unit,
    onChoice: (String) -> Unit,
    onOpen: (String) -> Unit,
) {
    val look = LocalLook.current
    // Sent as the company (the AI, or no teammate's name on it): its logo.
    val fromCompany = message.bot || message.author == null || message.author.name == config.company
    val authorName = if (message.bot) store.s("aiAssistant") else message.author?.name ?: config.company

    Column(
        Modifier.fillMaxWidth().padding(horizontal = 12.dp).padding(top = if (first) 12.dp else 2.dp),
        horizontalAlignment = if (message.fromTeam) Alignment.Start else Alignment.End,
    ) {
        if (message.fromTeam && first) {
            Row(
                Modifier.padding(start = TEXT_INSET, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(authorName, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (message.bot) {
                    Text(
                        store.s("aiLabel"),
                        Modifier.background(look.brandSoft, CircleShape).padding(horizontal = 6.dp, vertical = 1.dp),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = look.brand,
                    )
                }
            }
        }
        if (message.fromTeam) {
            Row(verticalAlignment = Alignment.Bottom) {
                Box(Modifier.size(AVATAR)) {
                    if (last) {
                        Avatar(
                            authorName,
                            message.author?.image ?: if (fromCompany) config.logo else null,
                            picture = if (fromCompany && message.author?.image == null) look.logo else null,
                            size = AVATAR,
                            seed = if (fromCompany) null else message.author?.seed,
                        )
                    }
                }
                Spacer(Modifier.width(AVATAR_GAP))
                Content(message, config, store, first, last, onReport, onOpen, Modifier.weight(1f, fill = false))
                Spacer(Modifier.width(48.dp))
            }
        } else {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                Spacer(Modifier.width(64.dp))
                Content(message, config, store, first, last, onReport, onOpen, Modifier.weight(1f, fill = false))
            }
        }
        if (showChoices && message.choices.isNotEmpty()) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(start = AVATAR + AVATAR_GAP, top = 8.dp, bottom = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                message.choices.forEach { choice ->
                    FilledTonalButton(
                        onClick = { onChoice(choice) },
                        colors = softButtonColors(),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    ) {
                        Text(choice, style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }
        if (status != null) {
            Text(
                status,
                Modifier.padding(top = 3.dp, end = 4.dp),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (message.answer && (showAiNote || message.reported)) {
            Row(
                Modifier.padding(start = TEXT_INSET, top = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                val note = MaterialTheme.typography.labelSmall
                if (message.reported) {
                    Icon(ChatIcons.Check, null, Modifier.size(12.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(store.s("reported"), style = note, color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    Text(store.s("aiMayBeWrong"), style = note, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(
                        store.s("reportAnswer"),
                        Modifier.clip(CircleShape).clickable(onClick = onReport).padding(horizontal = 4.dp, vertical = 2.dp),
                        style = note,
                        fontWeight = FontWeight.SemiBold,
                        color = look.brand,
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun Content(
    message: ChatMessage,
    config: ChatConfig,
    store: ChatStore,
    first: Boolean,
    last: Boolean,
    onReport: () -> Unit,
    onOpen: (String) -> Unit,
    modifier: Modifier,
) {
    val look = LocalLook.current
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    var menu by remember { mutableStateOf(false) }
    Column(modifier, horizontalAlignment = if (message.fromTeam) Alignment.Start else Alignment.End, verticalArrangement = Arrangement.spacedBy(3.dp)) {
        message.files.forEach { file -> FileView(file, onOpen) }
        val review = message.review
        if (review != null) {
            ReviewCard(message, review, config, store)
        } else if (message.text.isNotEmpty()) {
            Box {
                BubbleText(
                    text = Format.linked(message.text, if (message.fromTeam) look.brand else look.onBrand),
                    fromTeam = message.fromTeam,
                    first = first,
                    last = last,
                    modifier = Modifier.combinedClickable(
                        onClick = {},
                        onLongClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            menu = true
                        },
                        onLongClickLabel = store.s("copy"),
                    ),
                )
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    DropdownMenuItem(
                        text = { Text(store.s("copy")) },
                        leadingIcon = { Icon(ChatIcons.Copy, null) },
                        onClick = {
                            menu = false
                            context.getSystemService(ClipboardManager::class.java)
                                ?.setPrimaryClip(ClipData.newPlainText(null, message.text))
                        },
                    )
                    if (message.answer && !message.reported) {
                        DropdownMenuItem(
                            text = { Text(store.s("reportAnswer"), color = MaterialTheme.colorScheme.error) },
                            leadingIcon = { Icon(ChatIcons.Flag, null, tint = MaterialTheme.colorScheme.error) },
                            onClick = {
                                menu = false
                                onReport()
                            },
                        )
                    }
                }
            }
        }
    }
}

/**
 * The team asking them to review the app: the app's icon and name, the
 * team's words and a button to the app's Play page. Tapping it only opens
 * the store; whether to review is up to them.
 */
@Composable
private fun ReviewCard(message: ChatMessage, review: ReviewRequest, config: ChatConfig, store: ChatStore) {
    val look = LocalLook.current
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val app = remember { HostApp.of(context) }
    val onGoogle = review.platform != "ios"
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = look.received,
        contentColor = look.receivedText,
        modifier = Modifier.widthIn(max = 300.dp),
    ) {
        Column(Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                val icon = app.icon
                if (icon != null) {
                    Image(icon, null, Modifier.size(46.dp).clip(RoundedCornerShape(12.dp)), contentScale = ContentScale.Crop)
                } else {
                    Avatar(config.company, config.logo, picture = look.logo, size = 46.dp)
                }
                Spacer(Modifier.width(12.dp))
                Column {
                    Text(app.name ?: config.company, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        if (onGoogle) "Google Play" else "App Store",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            if (message.text.isNotEmpty()) {
                Spacer(Modifier.height(10.dp))
                Text(Format.linked(message.text, look.brand), style = MaterialTheme.typography.bodyLarge)
            }
            Spacer(Modifier.height(12.dp))
            Button(
                onClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.ContextClick)
                    store.launch { reviewOpened(message.id) }
                    HostApp.openStore(context, review.url)
                },
                colors = brandButtonColors(),
                modifier = Modifier.fillMaxWidth().height(48.dp),
            ) {
                Icon(ChatIcons.Star, null, Modifier.size(ButtonDefaults.IconSize))
                Spacer(Modifier.size(ButtonDefaults.IconSpacing))
                Text(store.s(if (onGoogle) "rateOnGooglePlay" else "rateOnAppStore"), style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

/** The app the chat is in: its name and icon for the review card, and its store page. */
internal class HostApp(val name: String?, val icon: ImageBitmap?) {
    companion object {
        fun of(context: Context): HostApp {
            val pm = context.packageManager
            val name = runCatching { pm.getApplicationLabel(context.applicationInfo).toString() }.getOrNull()?.takeIf { it.isNotBlank() }
            val icon = runCatching { pm.getApplicationIcon(context.packageName).toBitmap(144, 144).asImageBitmap() }.getOrNull()
            return HostApp(name, icon)
        }

        /** In the Play Store app when it's there, else the page in a browser. */
        fun openStore(context: Context, url: String) {
            val uri = url.toUri()
            val id = uri.getQueryParameter("id")
            val flags = Intent.FLAG_ACTIVITY_NEW_TASK
            if (uri.host == "play.google.com" && id != null) {
                val market = Intent(Intent.ACTION_VIEW, "market://details?id=$id".toUri()).setPackage("com.android.vending").addFlags(flags)
                if (runCatching { context.startActivity(market) }.isSuccess) return
            }
            runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, uri).addFlags(flags)) }
        }
    }
}

/** A bubble of text, in the brand's color for theirs and the team's color for the team's. */
@Composable
internal fun BubbleText(text: AnnotatedString, fromTeam: Boolean, first: Boolean, last: Boolean, modifier: Modifier = Modifier) {
    val look = LocalLook.current
    val shape = Bubble.shape(fromTeam, first, last, look.grouped)
    Box(
        Modifier
            .clip(shape)
            .background(if (fromTeam) look.received else look.brand)
            .then(modifier)
            .padding(horizontal = 14.dp, vertical = 10.dp),
    ) {
        Text(text, style = MaterialTheme.typography.bodyLarge, color = if (fromTeam) look.receivedText else look.onBrand)
    }
}

/** A photo or file in a message. */
@Composable
private fun FileView(file: ChatFile, onOpen: (String) -> Unit) {
    val look = LocalLook.current
    val uri = LocalUriHandler.current
    val link = file.url ?: return
    if (file.isImage) {
        RemoteImage(
            link,
            Modifier
                .size(width = 232.dp, height = 174.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(look.received)
                .clickable { onOpen(link) }
                .semantics { contentDescription = file.name },
            placeholder = {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(Modifier.size(24.dp), strokeWidth = 2.dp, color = look.receivedText.copy(alpha = 0.5f))
                }
            },
        )
    } else {
        Row(
            Modifier
                .clip(RoundedCornerShape(20.dp))
                .background(look.received)
                .clickable { runCatching { uri.openUri(link) } }
                .padding(8.dp)
                .padding(end = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(Modifier.size(36.dp).background(look.brandSoft, RoundedCornerShape(10.dp)), contentAlignment = Alignment.Center) {
                Icon(ChatIcons.File, null, Modifier.size(18.dp), tint = look.brand)
            }
            Text(
                file.name,
                Modifier.weight(1f, fill = false),
                style = MaterialTheme.typography.labelLarge,
                color = look.receivedText,
                maxLines = 1,
                overflow = TextOverflow.MiddleEllipsis,
            )
            Icon(ChatIcons.Download, null, Modifier.size(18.dp), tint = look.receivedText.copy(alpha = 0.6f))
        }
    }
}

/** The chat's welcome, as the team's first bubble. */
@Composable
internal fun GreetingRow(text: String, config: ChatConfig) {
    val look = LocalLook.current
    Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp).padding(top = 12.dp), verticalAlignment = Alignment.Bottom) {
        Avatar(config.company, config.logo, picture = look.logo, size = AVATAR)
        Spacer(Modifier.width(AVATAR_GAP))
        BubbleText(Format.linked(text, look.brand), fromTeam = true, first = true, last = true, modifier = Modifier.weight(1f, fill = false))
        Spacer(Modifier.width(48.dp))
    }
}

/** "Sam is typing": three dots in a bubble. */
@Composable
internal fun TypingRow(typing: TypingAuthor, label: String) {
    val look = LocalLook.current
    val transition = rememberInfiniteTransition(label = "typing")
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 12.dp).padding(top = 12.dp).semantics { contentDescription = label },
        verticalAlignment = Alignment.Bottom,
    ) {
        Avatar(typing.name, typing.image, size = AVATAR, seed = typing.seed)
        Spacer(Modifier.width(AVATAR_GAP))
        Row(
            Modifier
                .clip(Bubble.shape(fromTeam = true, first = true, last = true, grouped = look.grouped))
                .background(look.received)
                .padding(horizontal = 16.dp, vertical = 15.dp),
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            repeat(3) { index ->
                val alpha by transition.animateFloat(
                    initialValue = 0.3f,
                    targetValue = 1f,
                    animationSpec = infiniteRepeatable(tween(500, delayMillis = index * 160), RepeatMode.Reverse),
                    label = "dot$index",
                )
                Box(Modifier.size(8.dp).alpha(alpha).background(look.receivedText.copy(alpha = 0.55f), CircleShape))
            }
        }
    }
}

/** Their message on its way, or one that didn't go. */
@Composable
internal fun PendingRow(item: PendingMessage, store: ChatStore, first: Boolean, last: Boolean) {
    var menu by remember { mutableStateOf(false) }
    val image = remember(item.image) { item.image?.let { BitmapFactory.decodeByteArray(it, 0, it.size)?.asImageBitmap() } }
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 12.dp).padding(top = if (first) 12.dp else 2.dp),
        horizontalAlignment = Alignment.End,
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
            Spacer(Modifier.width(64.dp))
            if (item.failed) {
                Box {
                    IconButton(onClick = { menu = true }) {
                        Icon(ChatIcons.Error, store.s("notDelivered"), tint = MaterialTheme.colorScheme.error)
                    }
                    DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                        DropdownMenuItem(
                            text = { Text(store.s("tryAgain")) },
                            leadingIcon = { Icon(ChatIcons.Retry, null) },
                            onClick = {
                                menu = false
                                store.launch { retry(item) }
                            },
                        )
                        DropdownMenuItem(
                            text = { Text(store.s("delete"), color = MaterialTheme.colorScheme.error) },
                            leadingIcon = { Icon(ChatIcons.Delete, null, tint = MaterialTheme.colorScheme.error) },
                            onClick = {
                                menu = false
                                store.discard(item)
                            },
                        )
                    }
                }
            }
            Column(
                Modifier.weight(1f, fill = false).alpha(if (item.failed) 0.6f else 1f),
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                if (image != null) {
                    Image(
                        image,
                        null,
                        Modifier.size(width = 232.dp, height = 174.dp).clip(RoundedCornerShape(20.dp)),
                        contentScale = ContentScale.Crop,
                    )
                }
                if (item.text.isNotEmpty()) {
                    BubbleText(AnnotatedString(item.text), fromTeam = false, first = first, last = last)
                }
            }
        }
        val note = when {
            item.failed -> store.s("notDelivered")
            last -> store.s("sending")
            else -> null
        }
        if (note != null) {
            Text(
                note,
                Modifier.padding(top = 3.dp, end = 4.dp),
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Medium,
                color = if (item.failed) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** A photo from the chat, full screen: pinch or double-tap to zoom. */
@Composable
internal fun ImageViewer(url: String, store: ChatStore, onClose: () -> Unit) {
    val uri = LocalUriHandler.current
    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        Box(Modifier.fillMaxSize().background(Color.Black)) {
            RemoteImage(
                url,
                Modifier
                    .fillMaxSize()
                    .pointerInput(Unit) {
                        detectTransformGestures { _, pan, zoom, _ ->
                            scale = (scale * zoom).coerceIn(1f, 5f)
                            offset = if (scale > 1f) offset + pan else Offset.Zero
                        }
                    }
                    .pointerInput(Unit) {
                        detectTapGestures(onDoubleTap = {
                            scale = if (scale > 1f) 1f else 2.5f
                            offset = Offset.Zero
                        })
                    }
                    .graphicsLayer(scaleX = scale, scaleY = scale, translationX = offset.x, translationY = offset.y),
                contentScale = ContentScale.Fit,
                placeholder = {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = Color.White)
                    }
                },
            )
            Row(Modifier.fillMaxWidth().statusBarsPadding().padding(4.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                val colors = IconButtonDefaults.iconButtonColors(containerColor = Color.Black.copy(alpha = 0.4f), contentColor = Color.White)
                IconButton(onClick = onClose, colors = colors) { Icon(ChatIcons.Close, store.s("closeChat")) }
                IconButton(onClick = { runCatching { uri.openUri(url) } }, colors = colors) { Icon(ChatIcons.Download, store.s("download")) }
            }
        }
    }
}
