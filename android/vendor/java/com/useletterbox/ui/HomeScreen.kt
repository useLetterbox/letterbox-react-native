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
 * The chat's first screen, built like an Android screen: who they're
 * talking to, one button to write, and their chats in a card. The brand's
 * color is kept for what they can press.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun HomeScreen(store: ChatStore, state: ChatState, config: ChatConfig, onClose: (() -> Unit)?) {
    val list = rememberLazyListState()
    val scrolled by remember { derivedStateOf { list.firstVisibleItemIndex > 0 || list.firstVisibleItemScrollOffset > 240 } }
    val scope = rememberCoroutineScope()
    var refreshing by remember { mutableStateOf(false) }
    val haptics = LocalHapticFeedback.current
    val bar = TopAppBarDefaults.pinnedScrollBehavior()

    Scaffold(
        modifier = Modifier.nestedScroll(bar.nestedScrollConnection),
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0),
        topBar = {
            TopAppBar(
                title = {
                    // The header says who they're talking to; the bar shows it once that's scrolled away.
                    AnimatedVisibility(scrolled, enter = fadeIn(), exit = fadeOut()) {
                        Text(config.company, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                },
                navigationIcon = {
                    if (onClose != null) {
                        IconButton(onClick = onClose) { Icon(ChatIcons.Close, store.s("closeChat")) }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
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
                state = list,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                item(key = "header") {
                    Header(store, config) {
                        haptics.performHapticFeedback(HapticFeedbackType.ContextClick)
                        store.push(Route.NewChat)
                    }
                }
                if (state.conversations.isNotEmpty()) {
                    item(key = "title") {
                        Text(
                            store.s("yourConversations"),
                            Modifier.widthIn(max = 600.dp).fillMaxWidth().padding(start = 16.dp, top = 28.dp, bottom = 8.dp).semantics { heading() },
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    itemsIndexed(state.conversations, key = { _, it -> it.id }) { index, conversation ->
                        val last = state.conversations.lastIndex
                        val shape = RoundedCornerShape(
                            topStart = if (index == 0) 24.dp else 4.dp,
                            topEnd = if (index == 0) 24.dp else 4.dp,
                            bottomStart = if (index == last) 24.dp else 4.dp,
                            bottomEnd = if (index == last) 24.dp else 4.dp,
                        )
                        Surface(
                            shape = shape,
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            modifier = Modifier.widthIn(max = 600.dp).fillMaxWidth().padding(bottom = 2.dp),
                        ) {
                            ConversationRow(store, config, conversation) {
                                store.push(Route.Conversation(conversation.id))
                            }
                        }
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
    }
}

@Composable
private fun Header(store: ChatStore, config: ChatConfig, onWrite: () -> Unit) {
    Column(
        Modifier.widthIn(max = 600.dp).fillMaxWidth().padding(top = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Identity(config, 72.dp)
        Spacer(Modifier.height(16.dp))
        Text(
            config.company,
            style = MaterialTheme.typography.headlineSmall,
            textAlign = TextAlign.Center,
            modifier = Modifier.semantics { heading() },
        )
        if (config.tagline.isNotEmpty()) {
            Spacer(Modifier.height(4.dp))
            Text(
                config.tagline,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
        Spacer(Modifier.height(16.dp))
        val online = config.teamIn()
        StatusPill(if (online) config.replyTimeText else store.s("awayNow"), online)
        Spacer(Modifier.height(24.dp))
        Button(
            onClick = onWrite,
            modifier = Modifier.fillMaxWidth().height(56.dp),
            colors = brandButtonColors(),
            contentPadding = PaddingValues(horizontal = 24.dp),
        ) {
            Icon(ChatIcons.Edit, null, Modifier.size(ButtonDefaults.IconSize))
            Spacer(Modifier.size(ButtonDefaults.IconSpacing))
            Text(store.s("sendUsAMessage"), style = MaterialTheme.typography.titleMedium)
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
