package com.useletterbox.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.useletterbox.ChatConfig
import com.useletterbox.ChatState
import com.useletterbox.ChatStore
import com.useletterbox.ConversationSummary
import com.useletterbox.Route
import kotlinx.coroutines.launch

/**
 * The chat's first screen: the brand's color across the top with who they're
 * talking to, a card to send a new message, and their recent chats below.
 */
@Composable
internal fun HomeScreen(store: ChatStore, state: ChatState, config: ChatConfig, onClose: (() -> Unit)?) {
    val look = LocalLook.current
    val haptics = LocalHapticFeedback.current
    val recent = remember(state.conversations) { state.conversations.sortedByDescending { it.lastActivityAt } }
    LazyColumn(
        Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surfaceContainerLow),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        item(key = "top") {
            Box(Modifier.fillMaxWidth()) {
                Hero(store, config, onClose, Modifier.padding(bottom = 44.dp))
                NewChatCard(
                    store,
                    config,
                    Modifier.align(Alignment.BottomCenter).padding(horizontal = 16.dp),
                ) {
                    haptics.performHapticFeedback(HapticFeedbackType.ContextClick)
                    store.push(Route.NewChat)
                }
            }
        }
        if (recent.isNotEmpty()) {
            item(key = "title") {
                Text(
                    store.s("yourConversations"),
                    Modifier.widthIn(max = 600.dp).fillMaxWidth().padding(start = 32.dp, end = 32.dp, top = 28.dp, bottom = 8.dp).semantics { heading() },
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            item(key = "recent") {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier.widthIn(max = 600.dp).fillMaxWidth().padding(horizontal = 16.dp),
                ) {
                    Column {
                        recent.take(RECENT).forEachIndexed { index, conversation ->
                            if (index > 0) HorizontalDivider(Modifier.padding(start = 74.dp), color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                            ConversationRow(store, config, conversation) { store.pick(conversation.id) }
                        }
                        if (recent.size > RECENT) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                            Row(
                                Modifier.fillMaxWidth().clickable { store.push(Route.Chats) }.padding(horizontal = 20.dp, vertical = 16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    store.s("seeAll").replace("{count}", "${recent.size}"),
                                    Modifier.weight(1f),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = look.brand,
                                )
                                Icon(ChatIcons.Chevron, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        } else if (!state.synced) {
            item(key = "loading") {
                CircularProgressIndicator(Modifier.padding(top = 32.dp).size(24.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.outline)
            }
        }
        if (config.branded) {
            item(key = "powered") {
                Text(
                    "Powered by Letterbox",
                    Modifier.padding(top = 24.dp, bottom = 8.dp),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.outline,
                )
            }
        }
        item(key = "end") {
            Spacer(Modifier.navigationBarsPadding().height(16.dp))
        }
    }
}

private const val RECENT = 3

/** The brand's color with the company's mark, the team's faces, and the welcome. */
@Composable
private fun Hero(store: ChatStore, config: ChatConfig, onClose: (() -> Unit)?, modifier: Modifier = Modifier) {
    val look = LocalLook.current
    Column(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(bottomStart = 32.dp, bottomEnd = 32.dp))
            .background(Brush.verticalGradient(listOf(look.brand, lerp(look.brand, Color.Black, 0.14f))))
            .statusBarsPadding()
            .padding(start = 22.dp, end = 14.dp, top = 14.dp, bottom = 72.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Mark(config)
            Spacer(Modifier.weight(1f))
            if (config.team.isNotEmpty()) TeamAvatars(config, 36.dp, ring = look.brand)
            if (onClose != null) {
                Spacer(Modifier.width(8.dp))
                IconButton(
                    onClick = onClose,
                    colors = IconButtonDefaults.iconButtonColors(containerColor = look.onBrand.copy(alpha = 0.16f), contentColor = look.onBrand),
                ) { Icon(ChatIcons.Close, store.s("closeChat")) }
            }
        }
        Spacer(Modifier.height(28.dp))
        Text(
            config.title.ifEmpty { store.s("howCanWeHelp") },
            Modifier.padding(end = 8.dp).semantics { heading() },
            style = MaterialTheme.typography.headlineLarge,
            fontWeight = FontWeight.Bold,
            color = look.onBrand,
        )
        if (config.tagline.isNotEmpty()) {
            Spacer(Modifier.height(6.dp))
            Text(
                config.tagline,
                Modifier.padding(end = 8.dp),
                style = MaterialTheme.typography.bodyLarge,
                color = look.onBrand.copy(alpha = 0.85f),
            )
        }
    }
}

/** The company's logo shaped like an app icon, else its initial. */
@Composable
private fun Mark(config: ChatConfig) {
    val look = LocalLook.current
    if (look.logo != null || config.logo != null) {
        Identity(config, 44.dp)
    } else {
        Box(Modifier.size(44.dp).background(look.onBrand.copy(alpha = 0.16f), RoundedCornerShape(12.dp)), contentAlignment = Alignment.Center) {
            Text(
                config.company.firstOrNull()?.uppercase() ?: "?",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = look.onBrand,
            )
        }
    }
}

/** "Send us a message", with how soon the team replies. */
@Composable
private fun NewChatCard(store: ChatStore, config: ChatConfig, modifier: Modifier = Modifier, onWrite: () -> Unit) {
    val look = LocalLook.current
    val online = config.teamIn()
    Surface(
        onClick = onWrite,
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 8.dp,
        modifier = modifier.widthIn(max = 600.dp).fillMaxWidth(),
    ) {
        Row(Modifier.padding(start = 20.dp, end = 14.dp, top = 16.dp, bottom = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(store.s("sendUsAMessage"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(4.dp))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    StatusDot(online)
                    Text(
                        if (online) config.replyTimeText else store.s("awayNow"),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (!online && config.awayMessage.isNotEmpty()) {
                    Spacer(Modifier.height(6.dp))
                    Text(config.awayMessage, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Spacer(Modifier.width(12.dp))
            Box(Modifier.size(46.dp).background(look.brand, CircleShape), contentAlignment = Alignment.Center) {
                Icon(ChatIcons.Send, null, Modifier.size(20.dp), tint = look.onBrand)
            }
        }
    }
}

/** All their chats, from "See all" on the home screen. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ChatsScreen(store: ChatStore, state: ChatState, config: ChatConfig, onBack: () -> Unit) {
    val scope = rememberCoroutineScope()
    var refreshing by remember { mutableStateOf(false) }
    val bar = TopAppBarDefaults.pinnedScrollBehavior()
    val chats = remember(state.conversations) { state.conversations.sortedByDescending { it.lastActivityAt } }

    Scaffold(
        modifier = Modifier.nestedScroll(bar.nestedScrollConnection),
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        contentWindowInsets = WindowInsets(0),
        topBar = {
            TopAppBar(
                title = { Text(store.s("yourConversations"), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(ChatIcons.Back, store.s("back")) }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                    scrolledContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                ),
                scrollBehavior = bar,
            )
        },
    ) { padding ->
        PullToRefreshBox(
            isRefreshing = refreshing,
            onRefresh = {
                refreshing = true
                scope.launch {
                    store.refresh()
                    refreshing = false
                }
            },
            modifier = Modifier.fillMaxSize().padding(padding),
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                itemsIndexed(chats, key = { _, it -> it.id }) { index, conversation ->
                    val last = chats.lastIndex
                    val shape = RoundedCornerShape(
                        topStart = if (index == 0) 24.dp else 4.dp,
                        topEnd = if (index == 0) 24.dp else 4.dp,
                        bottomStart = if (index == last) 24.dp else 4.dp,
                        bottomEnd = if (index == last) 24.dp else 4.dp,
                    )
                    Surface(
                        shape = shape,
                        color = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.widthIn(max = 600.dp).fillMaxWidth().padding(bottom = 2.dp),
                    ) {
                        ConversationRow(store, config, conversation) { store.pick(conversation.id) }
                    }
                }
                item(key = "end") {
                    Spacer(Modifier.navigationBarsPadding().height(16.dp))
                }
            }
        }
    }
}

@Composable
private fun ConversationRow(store: ChatStore, config: ChatConfig, conversation: ConversationSummary, onClick: () -> Unit) {
    val look = LocalLook.current
    val author = conversation.preview?.author
    // The last word was the company's own (no teammate's name on it).
    val fromCompany = author == null || author.name == config.company
    val unread = conversation.unread > 0
    val preview = conversation.preview?.let {
        val text = it.text.ifEmpty { store.s("sentAFile") }
        if (it.fromTeam) text else "${store.s("you")}: $text"
    }.orEmpty()
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Avatar(
            author?.name ?: config.company,
            author?.image ?: if (fromCompany) config.logo else null,
            picture = if (fromCompany && author?.image == null) look.logo else null,
            size = 44.dp,
            seed = if (fromCompany) null else author?.seed,
        )
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    author?.name ?: config.company,
                    Modifier.weight(1f),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = if (unread) FontWeight.Bold else FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.size(8.dp))
                Text(
                    Format.short(conversation.lastActivityAt, Format.locale(config.locale), store.s("yesterday")),
                    style = MaterialTheme.typography.labelMedium,
                    color = if (unread) look.brand else MaterialTheme.colorScheme.onSurfaceVariant,
                    fontWeight = if (unread) FontWeight.Bold else FontWeight.Normal,
                )
            }
            Spacer(Modifier.height(2.dp))
            Row(verticalAlignment = Alignment.Top) {
                Text(
                    preview,
                    Modifier.weight(1f),
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (unread) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (unread) {
                    Spacer(Modifier.size(8.dp))
                    Box(
                        Modifier.padding(top = 2.dp).background(look.brand, CircleShape).padding(horizontal = 7.dp, vertical = 1.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            "${conversation.unread}",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = look.onBrand,
                        )
                    }
                } else if (conversation.status == "closed") {
                    Spacer(Modifier.size(8.dp))
                    Text(store.s("ended"), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.outline)
                }
            }
        }
    }
}

/** While the chat's look and words load, or when they couldn't. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun LoadingScreen(store: ChatStore, error: String?, onClose: (() -> Unit)?) {
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {},
                navigationIcon = {
                    if (onClose != null) {
                        IconButton(onClick = onClose) { Icon(ChatIcons.Close, store.s("closeChat")) }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
            )
        },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
            if (error == null) {
                CircularProgressIndicator(color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                Column(Modifier.padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(ChatIcons.Offline, null, Modifier.size(48.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(16.dp))
                    Text(error, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
                    Spacer(Modifier.height(20.dp))
                    FilledTonalButton(onClick = store::retryLoad, colors = greyButtonColors()) {
                        Icon(ChatIcons.Retry, null, Modifier.size(ButtonDefaults.IconSize))
                        Spacer(Modifier.size(ButtonDefaults.IconSpacing))
                        Text(store.s("tryAgain"))
                    }
                }
            }
        }
    }
}
