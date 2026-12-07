package com.useletterbox.reactnative

import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.os.Handler
import android.os.Looper
import androidx.compose.ui.text.font.FontFamily
import com.useletterbox.Letterbox
import com.useletterbox.LetterboxTheme
import expo.modules.kotlin.exception.CodedException
import expo.modules.kotlin.exception.Exceptions
import expo.modules.kotlin.functions.Coroutine
import expo.modules.kotlin.modules.Module
import expo.modules.kotlin.modules.ModuleDefinition

/**
 * The Android side of `@useletterbox/react-native`: hands each call to the
 * Letterbox SDK, which shows the chat on native screens.
 *
 * Calls from JavaScript arrive on its own thread, and the SDK lives on the
 * main thread, so each call is posted there, in the order JavaScript made
 * them. `configure` runs right away: it moves its own work to the main thread.
 */
class LetterboxModule : Module() {
    private val context: Context
        get() = appContext.reactContext ?: throw Exceptions.ReactContextLost()

    private val main = Handler(Looper.getMainLooper())

    private fun onMain(block: () -> Unit) {
        main.post(block)
    }

    override fun definition() = ModuleDefinition {
        Name("Letterbox")
        Events("onUnreadChange")

        Function("configure") { appKey: String, options: Map<String, Any?> ->
            Letterbox.setWrapper("expo", "1.2.0")
            val defaults = Letterbox.Options()
            Letterbox.configure(
                context,
                appKey,
                Letterbox.Options(
                    baseUrl = options["baseUrl"] as? String ?: defaults.baseUrl,
                    locale = options["locale"] as? String,
                    askForNotifications = options["askForNotifications"] as? Boolean ?: true,
                    theme = theme(options["theme"]),
                ),
            )
            Letterbox.onUnreadChange = { count -> sendEvent("onUnreadChange", mapOf("count" to count)) }
        }

        Function("identify") { identity: Map<String, Any?> ->
            val id = identity["id"] as? String ?: return@Function
            val hash = identity["hash"] as? String
            val name = identity["name"] as? String
            val email = identity["email"] as? String
            onMain { Letterbox.identify(id, hash, name, email) }
        }

        Function("setAttributes") { attributes: Map<String, Any?> ->
            val values = attributes.mapNotNull { (key, value) -> value?.let { key to it } }.toMap()
            onMain { Letterbox.setAttributes(values) }
        }

        Function("removeAttributes") { keys: List<String> ->
            onMain { Letterbox.removeAttributes(keys) }
        }

        Function("setLabels") { labels: List<String> ->
            onMain { Letterbox.setLabels(labels) }
        }

        Function("show") { conversationId: String? ->
            if (!Letterbox.isConfigured) throw NotConfigured()
            val target = appContext.currentActivity ?: context
            onMain { Letterbox.show(target, conversationId) }
        }

        Function("setTheme") { values: Map<String, Any?> ->
            val theme = theme(values)
            onMain { Letterbox.theme = theme }
        }

        Function("getUnreadCount") {
            Letterbox.unreadCount
        }

        Function("setPushToken") { token: String ->
            onMain { Letterbox.setPushToken(token) }
        }

        Function("logout") {
            onMain { Letterbox.logout() }
        }

        AsyncFunction("deleteData") Coroutine { ->
            Letterbox.deleteData()
        }
    }

    /** The theme from JavaScript: hex colors (with dark versions), a font, a logo's name. */
    private fun theme(raw: Any?): LetterboxTheme {
        @Suppress("UNCHECKED_CAST")
        val values = raw as? Map<String, Any?> ?: return LetterboxTheme()
        fun color(key: String): Int? = (values[key] as? String)?.let { runCatching { Color.parseColor(it) }.getOrNull() }
        return LetterboxTheme(
            accentColor = color("accentColor"),
            accentColorDark = color("accentColorDark"),
            onAccentColor = color("onAccentColor"),
            onAccentColorDark = color("onAccentColorDark"),
            teamBubbleColor = color("teamBubbleColor"),
            teamBubbleColorDark = color("teamBubbleColorDark"),
            teamTextColor = color("teamTextColor"),
            teamTextColorDark = color("teamTextColorDark"),
            backgroundColor = color("backgroundColor"),
            backgroundColorDark = color("backgroundColorDark"),
            fontFamily = (values["fontFamily"] as? String)?.let(::font),
            logo = (values["logo"] as? String)?.let(::drawable),
            bubbles = when (values["bubbles"]) {
                "tails" -> LetterboxTheme.Bubbles.Grouped
                "rounded" -> LetterboxTheme.Bubbles.Rounded
                else -> null
            },
            appearance = when (values["appearance"]) {
                "system" -> LetterboxTheme.Appearance.System
                "light" -> LetterboxTheme.Appearance.Light
                "dark" -> LetterboxTheme.Appearance.Dark
                else -> null
            },
        )
    }

    /** A font in the app: res/font, or assets/fonts (where the expo-font plugin puts them). */
    private fun font(name: String): FontFamily? {
        val resource = context.resources.getIdentifier(name.lowercase().replace('-', '_'), "font", context.packageName)
        if (resource != 0) {
            return runCatching { FontFamily(androidx.compose.ui.text.font.Font(resource)) }.getOrNull()
        }
        for (path in listOf("fonts/$name.ttf", "fonts/$name.otf")) {
            val typeface = runCatching { Typeface.createFromAsset(context.assets, path) }.getOrNull()
            if (typeface != null) return FontFamily(typeface)
        }
        return null
    }

    private fun drawable(name: String): Int? {
        val resources = context.resources
        for (type in listOf("drawable", "mipmap")) {
            val id = resources.getIdentifier(name, type, context.packageName)
            if (id != 0) return id
        }
        return null
    }
}

private class NotConfigured : CodedException("Call Letterbox.configure() before Letterbox.show().")
