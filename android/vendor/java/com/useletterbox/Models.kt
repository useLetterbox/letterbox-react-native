package com.useletterbox

import org.json.JSONObject
import java.util.Calendar
import java.util.TimeZone

// What the Letterbox API sends back (https://www.useletterbox.com/api/sdk/v1),
// read by hand so the SDK needs no JSON library and no reflection.

internal fun JSONObject.str(key: String): String? = if (!has(key) || isNull(key)) null else optString(key)
internal fun JSONObject.text(key: String, fallback: String = ""): String = str(key) ?: fallback
internal fun JSONObject.bool(key: String, fallback: Boolean = false): Boolean =
    if (!has(key) || isNull(key)) fallback else optBoolean(key, fallback)
internal fun JSONObject.boolOrNull(key: String): Boolean? = if (!has(key) || isNull(key)) null else optBoolean(key)
internal fun JSONObject.num(key: String): Double = optDouble(key, 0.0).let { if (it.isNaN()) 0.0 else it }
internal fun JSONObject.obj(key: String): JSONObject? = if (!has(key) || isNull(key)) null else optJSONObject(key)
internal inline fun <T> JSONObject.items(key: String, read: (JSONObject) -> T): List<T> {
    val array = optJSONArray(key) ?: return emptyList()
    return (0 until array.length()).mapNotNull { array.optJSONObject(it)?.let(read) }
}
internal fun JSONObject.strings(key: String): List<String> {
    val array = optJSONArray(key) ?: return emptyList()
    return (0 until array.length()).mapNotNull { if (array.isNull(it)) null else array.optString(it) }
}

internal data class TeamMember(val seed: String, val name: String, val image: String?) {
    companion object {
        fun from(json: JSONObject) = TeamMember(json.text("seed"), json.text("name"), json.str("image"))
    }
}

internal data class DayHours(val open: Boolean, val start: String, val end: String)

internal data class OfficeHours(val enabled: Boolean, val timezone: String, val days: List<DayHours>) {
    /** Whether the team is in at [now], by the business's hours. */
    fun isOpen(now: Long = System.currentTimeMillis()): Boolean {
        if (!enabled || days.size != 7) return true
        val calendar = Calendar.getInstance(TimeZone.getTimeZone(timezone))
        calendar.timeInMillis = now
        // Sunday first, like the server sends them.
        val day = days[calendar.get(Calendar.DAY_OF_WEEK) - 1]
        val start = minutes(day.start)
        val end = minutes(day.end)
        if (!day.open || start == null || end == null) return false
        val minute = calendar.get(Calendar.HOUR_OF_DAY) * 60 + calendar.get(Calendar.MINUTE)
        // Hours past midnight ("22:00" to "02:00") wrap around.
        return if (end > start) minute in start until end else minute >= start || minute < end
    }

    companion object {
        fun minutes(text: String): Int? {
            val bits = text.split(":").mapNotNull { it.toIntOrNull() }
            if (bits.size != 2 || bits[0] !in 0..24 || bits[1] !in 0..59) return null
            return bits[0] * 60 + bits[1]
        }

        fun from(json: JSONObject?) = OfficeHours(
            enabled = json?.bool("enabled") ?: false,
            timezone = json?.text("timezone", "UTC") ?: "UTC",
            days = json?.items("days") { DayHours(it.bool("open"), it.text("start"), it.text("end")) } ?: emptyList(),
        )
    }
}

internal data class PreChatQuestion(
    val id: String,
    val label: String,
    /** "text", "textarea", "number", "select" or "checkbox". */
    val type: String,
    val options: List<String>,
    val required: Boolean,
)

internal data class PreChat(
    val enabled: Boolean,
    val message: String,
    /** "off", "optional" or "required". */
    val name: String,
    val email: String,
    val phone: String,
    val questions: List<PreChatQuestion>,
) {
    companion object {
        fun from(json: JSONObject?) = PreChat(
            enabled = json?.bool("enabled") ?: false,
            message = json?.text("message") ?: "",
            name = json?.text("name", "off") ?: "off",
            email = json?.text("email", "off") ?: "off",
            phone = json?.text("phone", "off") ?: "off",
            questions = json?.items("questions") {
                PreChatQuestion(it.text("id"), it.text("label"), it.text("type", "text"), it.strings("options"), it.bool("required"))
            } ?: emptyList(),
        )
    }
}

/** The look picked in Settings for apps. */
internal data class AppLook(
    val darkColor: String?,
    val darkTextColor: String?,
    val bubbles: String?,
    val appearance: String?,
)

internal data class ChatConfig(
    val key: String,
    val company: String,
    val logo: String?,
    val color: String,
    val textColor: String,
    val title: String,
    val tagline: String,
    val greeting: String?,
    val replyTimeText: String,
    val locale: String,
    val team: List<TeamMember>,
    val officeHours: OfficeHours,
    val online: Boolean,
    val awayMessage: String,
    val preChat: PreChat,
    val rating: Boolean,
    val attachments: Boolean,
    val branded: Boolean,
    val ai: Boolean,
    val strings: Map<String, String>,
    val look: AppLook?,
) {
    /** The team is in now (someone's online, within office hours). */
    fun teamIn(now: Long = System.currentTimeMillis()): Boolean = online && officeHours.isOpen(now)

    companion object {
        fun from(json: JSONObject): ChatConfig {
            val strings = json.optJSONObject("strings")
            return ChatConfig(
                key = json.text("key"),
                company = json.text("company"),
                logo = json.str("logo"),
                color = json.text("color", "#2231dd"),
                textColor = json.text("textColor", "#ffffff"),
                title = json.text("title"),
                tagline = json.text("tagline"),
                greeting = json.str("greeting"),
                replyTimeText = json.text("replyTimeText"),
                locale = json.text("locale", "en"),
                team = json.items("team", TeamMember::from),
                officeHours = OfficeHours.from(json.obj("officeHours")),
                online = json.bool("online"),
                awayMessage = json.text("awayMessage"),
                preChat = PreChat.from(json.obj("preChat")),
                rating = json.bool("rating"),
                attachments = json.bool("attachments"),
                branded = json.bool("branded"),
                ai = json.bool("ai"),
                strings = strings?.keys()?.asSequence()?.associateWith { strings.optString(it) } ?: emptyMap(),
                look = json.obj("look")?.let {
                    AppLook(it.str("darkColor"), it.str("darkTextColor"), it.str("bubbles"), it.str("appearance"))
                },
            )
        }
    }
}

internal data class Author(val name: String, val seed: String, val image: String?) {
    companion object {
        fun from(json: JSONObject?) = json?.let { Author(it.text("name"), it.text("seed"), it.str("image")) }
    }
}

internal data class VisitorInfo(
    val name: String?,
    val displayName: String,
    val email: String?,
    val phone: String?,
    val answered: List<String>,
    /** Whether they said the AI may read their messages (null: not asked yet). */
    val aiConsent: Boolean?,
) {
    companion object {
        fun from(json: JSONObject) = VisitorInfo(
            name = json.str("name"),
            displayName = json.text("displayName"),
            email = json.str("email"),
            phone = json.str("phone"),
            answered = json.strings("answered"),
            aiConsent = json.boolOrNull("aiConsent"),
        )
    }
}

internal data class ConversationPreview(val text: String, val fromTeam: Boolean, val author: Author?)

internal data class ConversationSummary(
    val id: String,
    val status: String,
    val lastActivityAt: Double,
    val preview: ConversationPreview?,
    val unread: Int,
) {
    companion object {
        fun from(json: JSONObject) = ConversationSummary(
            id = json.text("_id"),
            status = json.text("status"),
            lastActivityAt = json.num("lastActivityAt"),
            preview = json.obj("preview")?.let { ConversationPreview(it.text("text"), it.bool("fromTeam"), Author.from(it.obj("author"))) },
            unread = json.optInt("unread", 0),
        )
    }
}

internal data class ChatFile(val id: String, val name: String, val type: String, val size: Double, val url: String?) {
    val isImage: Boolean get() = type.startsWith("image/")
}

internal data class ChatMessage(
    val id: String,
    /** "visitor" or "team". */
    val from: String,
    val author: Author?,
    val text: String,
    val choices: List<String>,
    /** Written by the AI. */
    val bot: Boolean,
    /** An answer the AI wrote (not its note handing the chat over), which they can report. */
    val answer: Boolean,
    /** They reported this AI answer. */
    val reported: Boolean,
    val createdAt: Double,
    val files: List<ChatFile>,
    /** The team asked them to review the app: a button to its store page. */
    val review: ReviewRequest? = null,
) {
    val fromTeam: Boolean get() = from == "team"

    companion object {
        fun from(json: JSONObject): ChatMessage {
            val bot = json.bool("bot")
            return ChatMessage(
                id = json.text("_id"),
                from = json.text("from"),
                author = Author.from(json.obj("author")),
                text = json.text("text"),
                choices = json.strings("choices"),
                bot = bot,
                answer = json.bool("answer", bot),
                reported = json.bool("reported"),
                createdAt = json.num("createdAt"),
                files = json.items("files") { ChatFile(it.text("_id"), it.text("name"), it.text("type"), it.num("size"), it.str("url")) },
                review = json.obj("review")?.let { ReviewRequest.from(it) },
            )
        }
    }
}

internal data class ConversationInfo(val id: String, val status: String, val rating: Int?, val botActive: Boolean) {
    val closed: Boolean get() = status == "closed"
}

/** A store review request: "android" opens Google Play, "ios" the App Store. */
internal data class ReviewRequest(val platform: String, val url: String) {
    companion object {
        /** Only the stores' own pages, so a card can never open anything else. */
        fun from(json: JSONObject): ReviewRequest? {
            val url = json.str("url") ?: return null
            val host = runCatching { java.net.URI(url) }.getOrNull()?.takeIf { it.scheme == "https" }?.host ?: return null
            if (host != "play.google.com" && host != "apps.apple.com") return null
            return ReviewRequest(json.text("platform"), url)
        }
    }
}

internal data class TypingAuthor(val name: String, val image: String?, val seed: String? = null)

internal data class ThreadPayload(
    val conversation: ConversationInfo,
    val messages: List<ChatMessage>,
    val teamReadAt: Double,
    val agentTyping: TypingAuthor?,
) {
    companion object {
        fun from(json: JSONObject): ThreadPayload? {
            val conversation = json.obj("conversation") ?: return null
            return ThreadPayload(
                conversation = ConversationInfo(
                    id = conversation.text("_id"),
                    status = conversation.text("status"),
                    rating = conversation.obj("rating")?.optInt("score"),
                    botActive = conversation.bool("botActive"),
                ),
                messages = json.items("messages", ChatMessage::from),
                teamReadAt = json.num("teamReadAt"),
                agentTyping = json.obj("agentTyping")?.let { TypingAuthor(it.text("name"), it.str("image"), it.str("seed")) },
            )
        }
    }
}

internal data class SyncResult(
    val visitor: VisitorInfo,
    val conversations: List<ConversationSummary>,
    val thread: ThreadPayload?,
) {
    companion object {
        fun from(json: JSONObject) = SyncResult(
            visitor = VisitorInfo.from(json.obj("visitor") ?: JSONObject()),
            conversations = json.items("conversations", ConversationSummary::from),
            thread = json.obj("thread")?.let(ThreadPayload::from),
        )
    }
}
