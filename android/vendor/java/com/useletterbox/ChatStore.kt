package com.useletterbox

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

/** A screen of the chat. */
internal sealed interface Route {
    data object NewChat : Route
    data class Conversation(val id: String) : Route

    /** All their chats (the earlier ones too). */
    data object Chats : Route
}

/** Their message on its way, or one that didn't go. */
internal data class PendingMessage(
    val id: String = UUID.randomUUID().toString(),
    val text: String,
    val image: ByteArray?,
    val failed: Boolean = false,
)

internal data class ChatState(
    val config: ChatConfig? = null,
    val theme: LetterboxTheme = LetterboxTheme(),
    val loadError: String? = null,
    val visitor: VisitorInfo? = null,
    val conversations: List<ConversationSummary> = emptyList(),
    val thread: ThreadPayload? = null,
    val pending: List<PendingMessage> = emptyList(),
    val sendError: String? = null,
    val unreadCount: Int = 0,
    /** The chat whose messages are on screen (null: a new chat). */
    val openConversationId: String? = null,
    /** Their chats have loaded once (the home screen shows them from then). */
    val synced: Boolean = false,
    /** Screens over the home screen (empty: the home screen). */
    val path: List<Route> = emptyList(),
)

/**
 * Everything the chat knows: the session, the chat's look and words, their
 * chats, and the one on screen, kept fresh by polling while it's open.
 */
internal class ChatStore(
    val appKey: String,
    val options: Letterbox.Options,
    private val api: Api,
    private val prefs: Prefs,
    private val appInfo: () -> JSONObject,
    private val scope: CoroutineScope,
    private val clock: () -> Long = System::currentTimeMillis,
) {
    private val mutableState = MutableStateFlow(ChatState(theme = options.theme))
    val state: StateFlow<ChatState> = mutableState
    private val current: ChatState get() = mutableState.value
    private fun change(block: (ChatState) -> ChatState) = mutableState.update(block)

    var identity: Map<String, String>? = null
    var attributes: Map<String, Any> = emptyMap()
    /** Details to remove from the person, sent once with the next session. */
    var removedAttributes: Set<String> = emptySet()
    var labels: List<String>? = null
    var onUnreadChange: ((Int) -> Unit)? = null

    private var pushToken: Pair<String, String>? = null
    private var sessionChecked = false
    private val sessionLock = Mutex()
    private var pollJob: Job? = null
    private var visible = false
    /** When the last beat and "typing" went (null: not yet). */
    private var lastBeat: Long? = null
    /** The chat to open with, from `Letterbox.show(context, conversationId)` or a tapped alert. */
    private var requested: String? = null
    /** Their chats have loaded at least once. */
    @Volatile private var synced = false
    private var lastTyping: Long? = null

    /** Runs work that should finish even if the screen that started it closes. */
    fun launch(block: suspend ChatStore.() -> Unit): Job = scope.launch { block() }

    // Words

    val locale: String get() = options.locale ?: Device.language

    /** One of the chat's words, in its language. */
    fun s(key: String): String = current.config?.strings?.get(key) ?: FALLBACK[key] ?: key

    fun message(error: Throwable): String = when ((error as? LetterboxException)?.kind) {
        LetterboxException.Kind.Network -> s("cantConnect")
        LetterboxException.Kind.Unavailable, LetterboxException.Kind.Server -> error.message ?: s("error")
        else -> s("error")
    }

    fun setTheme(theme: LetterboxTheme) = change { it.copy(theme = theme) }

    // Session

    private val tokenKey get() = "session.$appKey"
    private val pushKey get() = "push.$appKey"

    var token: String?
        get() = prefs[tokenKey]
        set(value) {
            prefs[tokenKey] = value
        }

    val hasSession: Boolean get() = token != null

    /** The session, opened (or picked up with this launch's details) once per launch. */
    suspend fun session(): String = sessionLock.withLock {
        val existing = token
        if (sessionChecked && existing != null) existing else openSession()
    }

    private suspend fun openSession(): String {
        val body = JSONObject()
            .put("key", appKey)
            .put("app", appInfo())
            .put("language", Device.language)
            .put("timezone", Device.timezone)
            .put("locale", locale)
        token?.let { body.put("token", it) }
        identity?.let { body.put("identity", JSONObject(it)) }
        val details = JSONObject(attributes)
        for (key in removedAttributes) if (!attributes.containsKey(key)) details.put(key, JSONObject.NULL)
        if (details.length() > 0) body.put("attributes", details)
        labels?.let { body.put("labels", JSONArray(it)) }
        val result = api.post("session", body)
        val fresh = result.str("token")
        if (!result.bool("ok") || fresh == null) {
            val reason = if (result.str("reason") == "limited") "busy" else "unavailable"
            throw LetterboxException(LetterboxException.Kind.Unavailable, s(reason))
        }
        token = fresh
        sessionChecked = true
        removedAttributes = emptySet()
        scope.launch { registerPush() }
        return fresh
    }

    /** The session is opened again on its next use (new identity or details). */
    fun sessionChanged() {
        sessionChecked = false
        if (visible) scope.launch { refresh() }
    }

    /** An action with the session, opening a new one if it ended. */
    suspend fun call(action: String, body: JSONObject = JSONObject()): JSONObject {
        body.put("locale", locale)
        body.put("token", session())
        return try {
            api.post(action, body)
        } catch (error: LetterboxException) {
            if (error.kind != LetterboxException.Kind.SessionEnded) throw error
            sessionLock.withLock {
                token = null
                sessionChecked = false
            }
            body.put("token", session())
            api.post(action, body)
        }
    }

    // Loading and polling

    /** The chat's look and words (fetched each time the chat opens, so changes in Settings show), then their chats. */
    suspend fun load() {
        try {
            val config = ChatConfig.from(api.post("config", JSONObject().put("key", appKey).put("locale", locale)))
            change { it.copy(config = config, loadError = null) }
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            // What was loaded before still works offline.
            if (current.config == null) {
                change { it.copy(loadError = message(error)) }
                return
            }
        }
        refresh()
    }

    fun retryLoad() {
        change { it.copy(loadError = null) }
        scope.launch { load() }
    }

    suspend fun refresh() {
        if (current.config == null) return
        quietly {
            val body = JSONObject()
            current.openConversationId?.let { body.put("conversationId", it) }
            apply(SyncResult.from(call("sync", body)))
        }
    }

    private fun apply(result: SyncResult) {
        val open = current.openConversationId
        change { state ->
            val thread = when {
                result.thread != null && result.thread.conversation.id == open -> result.thread
                open == null -> null
                else -> state.thread
            }
            val next = state.copy(visitor = result.visitor, conversations = result.conversations, thread = thread)
            next.copy(synced = true)
        }
        synced = true
        updateUnread(result.conversations.sumOf { it.unread })
        // Replies on screen are read.
        if (visible && open != null && (result.conversations.firstOrNull { it.id == open }?.unread ?: 0) > 0) {
            scope.launch { quietly { call("read", JSONObject().put("conversationId", open)) } }
        }
    }

    fun appeared() {
        visible = true
        pollJob?.cancel()
        pollJob = scope.launch {
            while (isActive) {
                tick()
                delay(POLL_MS)
            }
        }
    }

    fun disappeared() {
        visible = false
        pollJob?.cancel()
        pollJob = null
    }

    private suspend fun tick() {
        if (current.config == null || !hasSession) return
        refresh()
        // The team sees them in the app; replies aren't pushed meanwhile.
        val now = clock()
        if (lastBeat.let { it == null || now - it >= BEAT_MS }) {
            lastBeat = now
            quietly { call("beat") }
        }
    }

    // Screens

    fun push(route: Route) = change { it.copy(path = it.path + route) }

    fun back() = change { it.copy(path = it.path.dropLast(1)) }

    /** The chat to open with, when it next opens. */
    fun requestConversation(id: String?) {
        requested = id
    }

    /** The chat is opening: at the home screen, or at the chat asked for (an alert was tapped). */
    fun chatOpened() {
        val id = requested
        requested = null
        change { it.copy(path = id?.let { listOf(Route.Conversation(it)) } ?: emptyList()) }
    }

    /** Straight to a chat while the chat is open (an alert was tapped), or back to the home screen. */
    fun showConversation(id: String?) = change { state ->
        state.copy(path = id?.let { listOf(Route.Conversation(it)) } ?: emptyList())
    }

    /** A chat picked from a list: if it's already open underneath, back to it rather than opening it twice. */
    fun pick(id: String) = change { state ->
        val route = Route.Conversation(id)
        val index = state.path.indexOf(route)
        state.copy(path = if (index >= 0) state.path.take(index + 1) else state.path + route)
    }

    /** The new chat on screen has started: it's that chat from now on. */
    fun started(id: String) = change { state ->
        val index = state.path.lastIndexOf(Route.NewChat)
        if (index < 0) state else state.copy(path = state.path.toMutableList().also { it[index] = Route.Conversation(id) })
    }

    // Chats

    fun openConversation(id: String?) {
        val state = current
        if (id == state.openConversationId && (id == null || state.thread?.conversation?.id == id)) return
        change {
            it.copy(
                openConversationId = id,
                thread = if (it.thread?.conversation?.id == id) it.thread else null,
                sendError = null,
            )
        }
        scope.launch { refresh() }
    }

    /** Sends a message (and a photo), starting a chat if none is open. The chat it went to, or null if it didn't send. */
    suspend fun send(text: String, image: ByteArray?, details: JSONObject? = null): String? {
        val trimmed = text.trim()
        if (trimmed.isEmpty() && image == null) return null
        val item = PendingMessage(text = trimmed, image = image)
        change { it.copy(pending = it.pending + item, sendError = null) }
        return try {
            val uploads = JSONArray()
            if (image != null) {
                val address = call("upload-url").getString("url")
                val storageId = api.upload(image, "image/jpeg", address)
                uploads.put(JSONObject().put("storageId", storageId).put("filename", "photo.jpg"))
            }
            val open = current.openConversationId
            val conversationId = if (open != null) {
                call("send", JSONObject().put("conversationId", open).put("text", trimmed).put("uploads", uploads))
                open
            } else {
                val body = JSONObject().put("text", trimmed).put("uploads", uploads)
                details?.let { body.put("details", it) }
                val started = call("start", body).getString("conversationId")
                change { it.copy(openConversationId = started) }
                started
            }
            lastTyping = null
            refresh()
            change { state -> state.copy(pending = state.pending.filterNot { it.id == item.id }) }
            conversationId
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            change { state ->
                state.copy(
                    pending = state.pending.map { if (it.id == item.id) it.copy(failed = true) else it },
                    sendError = message(error),
                )
            }
            null
        }
    }

    suspend fun retry(item: PendingMessage) {
        discard(item)
        send(item.text, item.image)
    }

    fun discard(item: PendingMessage) = change { state -> state.copy(pending = state.pending.filterNot { it.id == item.id }) }

    /** They're writing: the team sees "typing" (at most every few seconds). */
    fun typing() {
        val id = current.openConversationId ?: return
        val now = clock()
        if (lastTyping.let { it != null && now - it < TYPING_MS }) return
        lastTyping = now
        scope.launch { quietly { call("typing", JSONObject().put("conversationId", id).put("typing", true)) } }
    }

    private suspend fun act(action: String, body: JSONObject) {
        try {
            call(action, body)
            change { it.copy(sendError = null) }
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            change { it.copy(sendError = message(error)) }
        }
        refresh()
    }

    /** Their answer to "Answers from AI" (asked before the AI reads anything). */
    suspend fun consent(granted: Boolean) = act("consent", JSONObject().put("granted", granted))

    suspend fun handoff() {
        val id = current.openConversationId ?: return
        act("handoff", JSONObject().put("conversationId", id))
    }

    suspend fun end() {
        val id = current.openConversationId ?: return
        act("end", JSONObject().put("conversationId", id))
    }

    suspend fun rate(score: Int, comment: String?) {
        val id = current.openConversationId ?: return
        val body = JSONObject().put("conversationId", id).put("score", score)
        if (!comment.isNullOrBlank()) body.put("comment", comment)
        act("rate", body)
    }

    /** They tapped a review card's button (the team sees it was opened). */
    suspend fun reviewOpened(messageId: String) {
        act("review-opened", JSONObject().put("messageId", messageId))
    }

    suspend fun report(messageId: String, reason: String?) {
        val body = JSONObject().put("messageId", messageId)
        if (!reason.isNullOrBlank()) body.put("reason", reason)
        act("report", body)
    }

    // Unread

    suspend fun refreshUnread(): Int {
        if (!hasSession) return 0
        quietly { updateUnread(call("unread").optInt("count", 0)) }
        return current.unreadCount
    }

    private fun updateUnread(count: Int) {
        if (count == current.unreadCount) return
        change { it.copy(unreadCount = count) }
        onUnreadChange?.invoke(count)
    }

    // Push alerts

    val hasPushToken: Boolean get() = pushToken != null

    fun setPushToken(provider: String, token: String) {
        pushToken = provider to token
        scope.launch { registerPush() }
    }

    /** Tells Letterbox where this phone's alerts go, once there's a session (and again only when something changed). */
    suspend fun registerPush() {
        val (provider, push) = pushToken ?: return
        val session = token ?: return
        val signature = listOf(provider, push, session).joinToString(":")
        if (prefs[pushKey] == signature) return
        quietly {
            call("device", JSONObject().put("provider", provider).put("pushToken", push))
            prefs[pushKey] = signature
        }
    }

    /** Whether the chat has asked for notifications before (it asks once, after they write). */
    var notificationsAsked: Boolean
        get() = prefs[ASKED_KEY] == "1"
        set(value) {
            prefs[ASKED_KEY] = if (value) "1" else null
        }

    fun isShowing(conversationId: String): Boolean = visible && current.openConversationId == conversationId

    // Signing out

    suspend fun logout() {
        token?.let { session -> quietly { api.post("logout", JSONObject().put("token", session)) } }
        reset()
    }

    suspend fun deleteData() {
        token?.let { session -> api.post("delete", JSONObject().put("token", session).put("locale", locale)) }
        reset()
    }

    private fun reset() {
        token = null
        sessionChecked = false
        prefs[pushKey] = null
        identity = null
        attributes = emptyMap()
        removedAttributes = emptySet()
        labels = null
        change {
            it.copy(
                visitor = null,
                conversations = emptyList(),
                thread = null,
                pending = emptyList(),
                // A new person: back to the home screen, with no chats yet.
                path = emptyList(),
                openConversationId = null,
            )
        }
        synced = false
        updateUnread(0)
    }

    private suspend inline fun quietly(block: () -> Unit) {
        try {
            block()
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            // Polling tries again in a moment.
        }
    }

    companion object {
        const val POLL_MS = 3_000L
        const val BEAT_MS = 10_000L
        const val TYPING_MS = 3_000L
        private const val ASKED_KEY = "notificationsAsked"

        private val FALLBACK = mapOf(
            "cantConnect" to "Can't connect. Check your connection.",
            "tryAgain" to "Try again",
            "closeChat" to "Close",
            "back" to "Back",
            "error" to "Something went wrong.",
            "seeAll" to "See all {count}",
            "rateOnAppStore" to "Rate on the App Store",
            "rateOnGooglePlay" to "Rate on Google Play",
        )
    }
}
