package com.useletterbox.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.core.net.toUri
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.useletterbox.ChatConfig
import com.useletterbox.ChatMessage
import com.useletterbox.ChatState
import com.useletterbox.ChatStore
import com.useletterbox.PendingMessage
import com.useletterbox.Route
import com.useletterbox.TypingAuthor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject

/** A new time stamp after this long without messages. */
private const val STAMP_GAP = 15 * 60 * 1000.0

/** A row of the chat, oldest first. */
private sealed interface Line {
    val key: String

    data object Intro : Line { override val key = "intro" }
    data object Greeting : Line { override val key = "greeting" }
    data class Stamp(val at: Double, val id: String) : Line { override val key = "stamp-$id" }
    data class Message(
        val message: ChatMessage,
        val first: Boolean,
        val last: Boolean,
        val status: String?,
        val showChoices: Boolean,
        val showAiNote: Boolean,
    ) : Line { override val key = message.id }
    data class Pending(val item: PendingMessage, val first: Boolean, val last: Boolean) : Line { override val key = "pending-${item.id}" }
    data class Typing(val author: TypingAuthor) : Line { override val key = "typing" }
    data object Cards : Line { override val key = "cards" }
}

/**
 * One chat: its messages, and what they can do next (write, choose whether
 * the AI may answer, talk to a person, rate the chat). The chat's first
 * screen ([root]) is their latest chat, or a new one.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ThreadScreen(
    store: ChatStore,
    state: ChatState,
    config: ChatConfig,
    route: Route,
    root: Boolean = false,
    onClose: (() -> Unit)? = null,
) {
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val routeId = (route as? Route.Conversation)?.id
    var startedId by rememberSaveable(route) { mutableStateOf<String?>(null) }
    val input = rememberSaveable(route, saver = TextFieldState.Saver) { TextFieldState() }
    var photo by remember(route) { mutableStateOf<ByteArray?>(null) }
    var form by remember(route) { mutableStateOf(PreChatValues()) }
    var formError by remember(route) { mutableStateOf<String?>(null) }
    var reporting by remember { mutableStateOf<ChatMessage?>(null) }
    var viewing by remember { mutableStateOf<String?>(null) }
    var confirmEnd by remember { mutableStateOf(false) }
    var menu by remember { mutableStateOf(false) }

    val conversationId = routeId ?: startedId
    val thread = state.thread?.takeIf { it.conversation.id == conversationId }
    val messages = thread?.messages.orEmpty()
    val closed = thread?.conversation?.closed ?: false
    val visitor = state.visitor
    // Asked once, before the AI reads anything they write.
    val needsConsent = config.ai && visitor != null && visitor.aiConsent == null && conversationId == null
    val fields = if (conversationId == null && !needsConsent && visitor != null) Field.all(config.preChat, visitor) else emptyList()

    LaunchedEffect(conversationId) { store.openConversation(conversationId) }

    // Notifications: offered once they've written, only if the app gets alerts at all.
    var notifyEnabled by remember { mutableStateOf(NotificationManagerCompat.from(context).areNotificationsEnabled()) }
    var notifyAsked by remember { mutableStateOf(store.notificationsAsked) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        notifyEnabled = NotificationManagerCompat.from(context).areNotificationsEnabled()
    }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        notifyEnabled = granted || NotificationManagerCompat.from(context).areNotificationsEnabled()
    }
    val showNotify = store.options.askForNotifications && store.hasPushToken && !notifyEnabled && !notifyAsked &&
        messages.any { !it.fromTeam } && !closed
    fun turnOnNotifications() {
        notifyAsked = true
        store.notificationsAsked = true
        val canAsk = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        if (canAsk) {
            permission.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            // Turned off for the app: only its settings can turn them back on.
            val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
            } else {
                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, "package:${context.packageName}".toUri())
            }
            runCatching { context.startActivity(intent) }
        }
    }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) scope.launch { photo = withContext(Dispatchers.IO) { Photos.jpeg(context, uri) } }
    }

    val canSend = input.text.isNotBlank() || photo != null
    // They're writing: the team sees "typing".
    LaunchedEffect(input) {
        snapshotFlow { input.text.toString() }.drop(1).collect { if (it.isNotEmpty()) store.typing() }
    }
    fun send() {
        if (!canSend) return
        var details: JSONObject? = null
        if (conversationId == null && config.preChat.enabled && visitor != null) {
            when (val result = form.details(config.preChat, visitor, store::s)) {
                is PreChatValues.Result.Missing -> {
                    formError = result.label
                    haptics.performHapticFeedback(HapticFeedbackType.Reject)
                    return
                }
                is PreChatValues.Result.Ready -> details = result.details
            }
        }
        haptics.performHapticFeedback(HapticFeedbackType.Confirm)
        formError = null
        val message = input.text.toString()
        val image = photo
        input.clearText()
        photo = null
        // On the store's scope, so going back doesn't stop it sending.
        store.launch {
            val id = send(message, image, details)
            if (id != null && startedId == null && routeId == null) {
                startedId = id
                // Next time the chat opens, this is the chat it opens at.
                if (root) started(id)
            }
        }
    }

    // The chat's rows, oldest first; shown newest at the bottom.
    val lastAnswerId = messages.lastOrNull { it.answer }?.id
    val lastVisitorId = messages.lastOrNull { !it.fromTeam }?.id
    fun stamped(index: Int): Boolean {
        if (index == 0) return true
        val previous = messages[index - 1].createdAt
        val current = messages[index].createdAt
        return current - previous > STAMP_GAP || !Format.sameDay(previous, current)
    }
    fun sameAuthor(a: ChatMessage, b: ChatMessage) = a.from == b.from && a.author == b.author && a.bot == b.bot
    val lines = buildList {
        add(Line.Intro)
        if (!config.greeting.isNullOrEmpty()) add(Line.Greeting)
        messages.forEachIndexed { index, message ->
            if (stamped(index)) add(Line.Stamp(message.createdAt, message.id))
            val first = stamped(index) || !sameAuthor(messages[index - 1], message)
            val last = if (index + 1 < messages.size) {
                stamped(index + 1) || !sameAuthor(message, messages[index + 1])
            } else {
                // Their messages still sending carry on the run.
                message.fromTeam || state.pending.isEmpty()
            }
            val status = if (state.pending.isEmpty() && !message.fromTeam && message.id == lastVisitorId) {
                if ((thread?.teamReadAt ?: 0.0) >= message.createdAt) store.s("seen") else store.s("sent")
            } else {
                null
            }
            add(Line.Message(message, first, last, status, message.id == messages.lastOrNull()?.id && !closed, message.id == lastAnswerId))
        }
        state.pending.forEachIndexed { index, item ->
            add(Line.Pending(item, first = index == 0 && (messages.lastOrNull()?.fromTeam ?: true), last = index == state.pending.lastIndex))
        }
        thread?.agentTyping?.let { add(Line.Typing(it)) }
        if (fields.isNotEmpty() || (thread != null && closed) || showNotify) add(Line.Cards)
    }

    val list = rememberLazyListState()
    val changeKey = "${messages.size}-${state.pending.size}-${thread?.agentTyping != null}-$closed"
    LaunchedEffect(changeKey) {
        if (list.firstVisibleItemIndex <= 3) list.animateScrollToItem(0)
    }
    val bar = TopAppBarDefaults.pinnedScrollBehavior()

    Scaffold(
        modifier = Modifier.nestedScroll(bar.nestedScrollConnection),
        containerColor = LocalLook.current.background,
        contentWindowInsets = WindowInsets(0),
        topBar = {
            TopAppBar(
                navigationIcon = {
                    when {
                        !root -> IconButton(onClick = store::back) { Icon(ChatIcons.Back, store.s("back")) }
                        onClose != null -> IconButton(onClick = onClose) { Icon(ChatIcons.Close, store.s("closeChat")) }
                    }
                },
                title = { Header(store, config) },
                actions = {
                    // Earlier chats to look back at.
                    if (root && state.conversations.any { it.id != conversationId }) {
                        IconButton(onClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.ContextClick)
                            store.push(Route.Chats)
                        }) { Icon(ChatIcons.Chats, store.s("yourConversations")) }
                    }
                    if (thread != null && !closed) {
                        Box {
                            IconButton(onClick = { menu = true }) { Icon(ChatIcons.More, store.s("endChat")) }
                            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                                DropdownMenuItem(
                                    text = { Text(store.s("endChat")) },
                                    leadingIcon = { Icon(ChatIcons.Close, null) },
                                    onClick = {
                                        menu = false
                                        confirmEnd = true
                                    },
                                )
                            }
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = LocalLook.current.background,
                    scrolledContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                ),
                scrollBehavior = bar,
            )
        },
        bottomBar = {
            Column(
                Modifier
                    .fillMaxWidth()
                    .windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.ime))
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                if (needsConsent) {
                    ConsentCard(store, state.sendError)
                } else {
                    AnimatedVisibility(thread != null && thread.conversation.botActive && !closed, enter = fadeIn() + scaleIn(initialScale = 0.9f), exit = fadeOut()) {
                        FilledTonalButton(
                            onClick = {
                                haptics.performHapticFeedback(HapticFeedbackType.ContextClick)
                                store.launch { handoff() }
                            },
                            colors = greyButtonColors(),
                            modifier = Modifier.padding(bottom = 8.dp),
                        ) {
                            Icon(ChatIcons.Person, null, Modifier.size(ButtonDefaults.IconSize))
                            Spacer(Modifier.size(ButtonDefaults.IconSpacing))
                            Text(store.s("talkToPerson"))
                        }
                    }
                    (formError ?: state.sendError)?.let { ErrorLine(it, Modifier.fillMaxWidth().padding(start = 8.dp, bottom = 8.dp)) }
                    Composer(
                        store = store,
                        input = input,
                        photo = photo,
                        onRemovePhoto = { photo = null },
                        attachments = config.attachments,
                        onAttach = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                        placeholder = when {
                            closed -> store.s("writeToReopen")
                            conversationId == null -> store.s("writeMessage")
                            else -> store.s("writeReply")
                        },
                        canSend = canSend,
                        onSend = ::send,
                    )
                }
            }
        },
    ) { padding ->
        LazyColumn(
            state = list,
            reverseLayout = true,
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(top = 8.dp, bottom = 12.dp),
        ) {
            items(lines.asReversed(), key = { it.key }) { line ->
                val motion = Modifier.animateItem(fadeInSpec = tween(220), placementSpec = spring(stiffness = 600f), fadeOutSpec = tween(120))
                Box(motion) {
                    when (line) {
                        Line.Intro -> ThreadIntro(store, config)
                        Line.Greeting -> GreetingRow(config.greeting.orEmpty(), config)
                        is Line.Stamp -> SystemNote(
                            Format.stamp(line.at, Format.locale(config.locale), store.s("today"), store.s("yesterday")),
                            Modifier.padding(top = 8.dp),
                        )
                        is Line.Message -> MessageRow(
                            message = line.message,
                            config = config,
                            store = store,
                            first = line.first,
                            last = line.last,
                            status = line.status,
                            showChoices = line.showChoices,
                            showAiNote = line.showAiNote,
                            onReport = { reporting = line.message },
                            onChoice = { choice ->
                                haptics.performHapticFeedback(HapticFeedbackType.Confirm)
                                store.launch { send(choice, null) }
                            },
                            onOpen = { viewing = it },
                        )
                        is Line.Pending -> PendingRow(line.item, store, line.first, line.last)
                        is Line.Typing -> TypingRow(line.author, store.s("isTyping").replace("{name}", line.author.name))
                        Line.Cards -> Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            if (fields.isNotEmpty()) {
                                Spacer(Modifier.height(4.dp))
                                PreChatForm(store, config.preChat, fields, form) { form = it }
                            }
                            if (thread != null && closed) {
                                SystemNote(store.s("chatEnded"))
                                if (config.rating) {
                                    if (thread.conversation.rating == null) RatingCard(store) else SystemNote(store.s("thanksForRating"))
                                }
                            }
                            if (showNotify) {
                                Spacer(Modifier.height(4.dp))
                                NotifyCard(store, ::turnOnNotifications)
                            }
                        }
                    }
                }
            }
        }
    }

    if (confirmEnd) {
        AlertDialog(
            onDismissRequest = { confirmEnd = false },
            title = { Text(store.s("endChatConfirm")) },
            confirmButton = {
                TextButton(onClick = {
                    confirmEnd = false
                    store.launch { end() }
                }) { Text(store.s("endChat"), color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { confirmEnd = false }) { Text(store.s("keepIt")) }
            },
        )
    }
    reporting?.let { message ->
        ReportSheet(
            store,
            onSend = { reason ->
                reporting = null
                store.launch { report(message.id, reason) }
            },
            onDismiss = { reporting = null },
        )
    }
    viewing?.let { url -> ImageViewer(url, store) { viewing = null } }
}

/** The team's faces, the company, and whether they're in. */
/** Who they're writing to, at the top of the chat: the company's face, its name and line, and how soon it replies. */
@Composable
private fun ThreadIntro(store: ChatStore, config: ChatConfig) {
    Column(
        Modifier.fillMaxWidth().padding(start = 32.dp, end = 32.dp, top = 16.dp, bottom = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Identity(config, 64.dp)
        Spacer(Modifier.height(12.dp))
        Text(
            config.company,
            style = MaterialTheme.typography.titleLarge,
            textAlign = TextAlign.Center,
            modifier = Modifier.semantics { heading() },
        )
        if (config.tagline.isNotEmpty()) {
            Spacer(Modifier.height(2.dp))
            Text(
                config.tagline,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
        Spacer(Modifier.height(12.dp))
        val online = config.teamIn()
        StatusPill(if (online) config.replyTimeText else store.s("awayNow"), online)
    }
}

@Composable
private fun Header(store: ChatStore, config: ChatConfig) {
    val online = config.teamIn()
    Row(Modifier.semantics(mergeDescendants = true) {}, verticalAlignment = Alignment.CenterVertically) {
        TeamAvatars(config, 36.dp, ring = LocalLook.current.background)
        Spacer(Modifier.width(12.dp))
        Column {
            Text(config.company, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                StatusDot(online, 7.dp)
                Text(
                    if (online) config.replyTimeText else store.s("awayNow"),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/** Where they write: a photo button, a rounded field that grows, and the send button in the brand's color. */
@Composable
private fun Composer(
    store: ChatStore,
    input: TextFieldState,
    photo: ByteArray?,
    onRemovePhoto: () -> Unit,
    attachments: Boolean,
    onAttach: () -> Unit,
    placeholder: String,
    canSend: Boolean,
    onSend: () -> Unit,
) {
    val look = LocalLook.current
    val field = MaterialTheme.colorScheme.surfaceContainerHigh
    Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        if (attachments) {
            FilledTonalIconButton(
                onClick = onAttach,
                modifier = Modifier.size(48.dp),
                colors = IconButtonDefaults.filledTonalIconButtonColors(containerColor = field, contentColor = MaterialTheme.colorScheme.onSurface),
            ) {
                Icon(ChatIcons.Add, store.s("addPhoto"))
            }
        }
        Column(
            Modifier
                .weight(1f)
                .heightIn(min = 48.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(field),
        ) {
            AnimatedVisibility(photo != null, enter = fadeIn() + scaleIn(initialScale = 0.6f), exit = fadeOut() + scaleOut()) {
                val image = remember(photo) { photo?.let { BitmapFactory.decodeByteArray(it, 0, it.size)?.asImageBitmap() } }
                Box(Modifier.padding(start = 8.dp, top = 8.dp)) {
                    if (image != null) {
                        Image(image, null, Modifier.size(76.dp).clip(RoundedCornerShape(16.dp)), contentScale = ContentScale.Crop)
                    }
                    IconButton(
                        onClick = onRemovePhoto,
                        modifier = Modifier.align(Alignment.TopEnd).size(32.dp),
                        colors = IconButtonDefaults.iconButtonColors(containerColor = Color.Transparent, contentColor = Color.White),
                    ) {
                        Box(Modifier.size(22.dp).background(Color.Black.copy(alpha = 0.55f), CircleShape), contentAlignment = Alignment.Center) {
                            Icon(ChatIcons.Close, store.s("delete"), Modifier.size(14.dp))
                        }
                    }
                }
            }
            BasicTextField(
                state = input,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 13.dp),
                textStyle = MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.onSurface),
                cursorBrush = SolidColor(look.brand),
                lineLimits = TextFieldLineLimits.MultiLine(maxHeightInLines = 6),
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                decorator = { inner ->
                    Box {
                        if (input.text.isEmpty()) {
                            Text(placeholder, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                        }
                        inner()
                    }
                },
            )
        }
        val container by animateColorAsState(if (canSend) look.brand else field, label = "send")
        val content by animateColorAsState(
            if (canSend) look.onBrand else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
            label = "sendIcon",
        )
        FilledIconButton(
            onClick = onSend,
            enabled = canSend,
            modifier = Modifier.size(48.dp),
            colors = IconButtonDefaults.filledIconButtonColors(
                containerColor = container,
                contentColor = content,
                disabledContainerColor = container,
                disabledContentColor = content,
            ),
        ) {
            Icon(ChatIcons.Send, store.s("send"), Modifier.size(20.dp))
        }
    }
}
