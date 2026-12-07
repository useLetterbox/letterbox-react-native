package com.useletterbox

import android.content.Context
import android.content.Intent
import android.os.Handler
import android.os.Looper
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ProcessLifecycleOwner
import com.useletterbox.ui.LetterboxActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Letterbox in-app chat: your customers chat with your team from inside your
 * app, on native screens, and the chats land in your Letterbox inbox.
 *
 * ```kotlin
 * // In Application.onCreate
 * Letterbox.configure(this, "YOUR_APP_KEY")
 * // On your Help button
 * Letterbox.show(context)
 * ```
 */
public object Letterbox {
    public class Options @JvmOverloads constructor(
        /** Where Letterbox is (only change this for testing). */
        public val baseUrl: String = "https://www.useletterbox.com",
        /** The chat's language ("de", "fr", ...). Default: the phone's. */
        public val locale: String? = null,
        /** Offer to turn on notifications in the chat, after they write (never at launch). */
        public val askForNotifications: Boolean = true,
        /** Your app's colors, font and logo for the chat. What you leave out follows Settings > In-app chat. */
        public val theme: LetterboxTheme = LetterboxTheme(),
    )

    @Volatile internal var store: ChatStore? = null
        private set
    internal lateinit var appContext: Context
        private set
    private var watching = false

    /** Sets Letterbox up. Call once, in `Application.onCreate`. Nothing is sent until the chat is opened (or a session exists from before). */
    @JvmStatic
    @JvmOverloads
    public fun configure(context: Context, appKey: String, options: Options = Options()) {
        val key = appKey.trim()
        appContext = context.applicationContext
        if (store?.appKey == key) return
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
        val fresh = ChatStore(
            appKey = key,
            options = options,
            api = Api(options.baseUrl),
            prefs = FilePrefs(appContext),
            appInfo = { Device.appInfo(appContext) },
            scope = scope,
        )
        store = fresh
        Push.createChannel(appContext)
        onMain {
            if (!watching) {
                watching = true
                // Back in the app: the badge on your Help button catches up.
                ProcessLifecycleOwner.get().lifecycle.addObserver(object : DefaultLifecycleObserver {
                    override fun onStart(owner: LifecycleOwner) {
                        store?.let { current -> current.launch { refreshUnread() } }
                    }
                })
            }
            fresh.launch { refreshUnread() }
        }
    }

    @JvmStatic
    public val isConfigured: Boolean get() = store != null

    // Who they are

    /**
     * Your signed-in user, so your team knows who they're talking to. `hash`
     * is the HMAC-SHA256 of `id` with your identity secret (Settings > Live
     * chat > Identity verification), made on your server.
     */
    @JvmStatic
    @JvmOverloads
    public fun identify(id: String, hash: String? = null, name: String? = null, email: String? = null) {
        val store = store ?: return
        val identity = buildMap {
            put("id", id)
            hash?.let { put("hash", it) }
            name?.let { put("name", it) }
            email?.let { put("email", it) }
        }
        if (store.identity == identity) return
        store.identity = identity
        store.sessionChanged()
    }

    /** Details your team sees next to the chat (plan, account id, ...). Values are text, numbers or true/false. */
    @JvmStatic
    public fun setAttributes(attributes: Map<String, Any>) {
        val store = store ?: return
        store.attributes = attributes.filterValues { it is String || it is Number || it is Boolean }
        store.removedAttributes = store.removedAttributes - store.attributes.keys
        store.sessionChanged()
    }

    /** Removes details set with [setAttributes] that no longer apply, such as a plan they've left. */
    @JvmStatic
    public fun removeAttributes(keys: List<String>) {
        val store = store ?: return
        if (keys.isEmpty()) return
        store.attributes = store.attributes - keys.toSet()
        store.removedAttributes = store.removedAttributes + keys
        store.sessionChanged()
    }

    /** Labels on this person's chats (if "Let your website label chats" is on). */
    @JvmStatic
    public fun setLabels(labels: List<String>) {
        val store = store ?: return
        store.labels = labels
        store.sessionChanged()
    }

    // The chat

    /**
     * Opens the chat over your app, from your own Help button (any look you
     * like). It opens straight into their latest chat, with everything said
     * before, or a new one if they haven't written yet; at a chat if you pass one.
     */
    @JvmStatic
    @JvmOverloads
    public fun show(context: Context, conversationId: String? = null) {
        checkNotNull(store) { "Call Letterbox.configure() before Letterbox.show()" }
        val intent = Intent(context, LetterboxActivity::class.java)
        if (conversationId != null) intent.putExtra(LetterboxActivity.EXTRA_CONVERSATION, conversationId)
        if (context !is android.app.Activity) intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
    }

    /** Your app's look for the chat. Change it any time (when your app's own theme changes, say); an open chat follows. */
    @JvmStatic
    public var theme: LetterboxTheme
        get() = store?.state?.value?.theme ?: LetterboxTheme()
        set(value) {
            store?.setTheme(value)
        }

    /** Unread replies, for a badge on your Help button. */
    @JvmStatic
    public val unreadCount: Int get() = store?.state?.value?.unreadCount ?: 0

    /** Called (on the main thread) when the number of unread replies changes. */
    @JvmStatic
    public var onUnreadChange: ((Int) -> Unit)?
        get() = store?.onUnreadChange
        set(value) {
            store?.onUnreadChange = value
        }

    /** Checks for unread replies now. */
    public suspend fun refreshUnread(): Int = store?.refreshUnread() ?: 0

    // Push alerts

    /** The token from Firebase Messaging (`onNewToken`), or an Expo push token. */
    @JvmStatic
    public fun setPushToken(token: String) {
        val provider = if (token.startsWith("ExponentPushToken[") || token.startsWith("ExpoPushToken[")) "expo" else "fcm"
        store?.setPushToken(provider, token)
    }

    /** Whether a Firebase message's data is a Letterbox alert. */
    @JvmStatic
    public fun isLetterboxMessage(data: Map<String, String>): Boolean =
        data["letterbox"] == "1" && !data["conversationId"].isNullOrEmpty()

    /**
     * Shows a Letterbox alert that arrived while your app is open (nothing
     * when that chat is already on screen). Call from your
     * `FirebaseMessagingService.onMessageReceived` with `message.data`;
     * returns false for your own messages.
     */
    @JvmStatic
    public fun handleMessage(context: Context, data: Map<String, String>): Boolean {
        if (!isLetterboxMessage(data)) return false
        val conversationId = data.getValue("conversationId")
        if (store?.isShowing(conversationId) == true) return true
        Push.show(context.applicationContext, conversationId, data["title"].orEmpty(), data["body"].orEmpty())
        store?.launch { refreshUnread() }
        return true
    }

    /**
     * Opens the chat when someone taps an alert Android showed while your app
     * was closed. Call from your launcher activity's `onCreate` and
     * `onNewIntent`; returns false for other intents.
     */
    @JvmStatic
    public fun handleIntent(context: Context, intent: Intent?): Boolean {
        val extras = intent?.extras ?: return false
        if (extras.getString("letterbox") != "1") return false
        val conversationId = extras.getString("conversationId") ?: return false
        if (store == null) return false
        intent.removeExtra("letterbox")
        show(context, conversationId)
        return true
    }

    // Signing out

    /** When they sign out of your app: this phone stops getting their alerts, and the next person starts fresh. Their chats stay. */
    @JvmStatic
    public fun logout() {
        val store = store ?: return
        store.launch { logout() }
    }

    /** When they delete their account: their chats, files, sessions and phones are deleted from Letterbox for good. */
    public suspend fun deleteData() {
        val store = store ?: throw LetterboxException(LetterboxException.Kind.NotConfigured, "Letterbox isn't configured.")
        store.deleteData()
    }

    /** For the React Native module: says which SDK the sessions come from ("expo/1.0.0"). */
    @JvmStatic
    public fun setWrapper(name: String, version: String) {
        Device.sdkTag = "$name/$version"
    }

    private fun onMain(block: () -> Unit) {
        if (Looper.myLooper() == Looper.getMainLooper()) block() else Handler(Looper.getMainLooper()).post(block)
    }
}
