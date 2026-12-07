package com.useletterbox.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withLink
import androidx.compose.ui.text.withStyle
import java.text.DateFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

internal object Format {
    fun locale(tag: String): Locale = Locale.forLanguageTag(tag)

    fun time(ms: Double, locale: Locale): String =
        DateFormat.getTimeInstance(DateFormat.SHORT, locale).format(Date(ms.toLong()))

    fun day(ms: Double, locale: Locale, today: String, yesterday: String): String {
        val date = Calendar.getInstance().apply { timeInMillis = ms.toLong() }
        val now = Calendar.getInstance()
        if (sameDay(date, now)) return today
        now.add(Calendar.DAY_OF_YEAR, -1)
        if (sameDay(date, now)) return yesterday
        val thisYear = date.get(Calendar.YEAR) == Calendar.getInstance().get(Calendar.YEAR)
        val pattern = android.text.format.DateFormat.getBestDateTimePattern(locale, if (thisYear) "EEEMMMd" else "yMMMd")
        return SimpleDateFormat(pattern, locale).format(date.time)
    }

    /** Above a run of messages: "**Today** 2:19 PM". */
    fun stamp(ms: Double, locale: Locale, today: String, yesterday: String): AnnotatedString = buildAnnotatedString {
        withStyle(SpanStyle(fontWeight = FontWeight.SemiBold)) { append(day(ms, locale, today, yesterday)) }
        append(" ")
        append(time(ms, locale))
    }

    /** For the list of chats: the time today, else the day. */
    fun short(ms: Double, locale: Locale, yesterday: String): String {
        val date = Calendar.getInstance().apply { timeInMillis = ms.toLong() }
        val now = Calendar.getInstance()
        if (sameDay(date, now)) return time(ms, locale)
        now.add(Calendar.DAY_OF_YEAR, -1)
        if (sameDay(date, now)) return yesterday
        val pattern = android.text.format.DateFormat.getBestDateTimePattern(locale, "MMMd")
        return SimpleDateFormat(pattern, locale).format(date.time)
    }

    fun sameDay(a: Double, b: Double): Boolean = sameDay(
        Calendar.getInstance().apply { timeInMillis = a.toLong() },
        Calendar.getInstance().apply { timeInMillis = b.toLong() },
    )

    private fun sameDay(a: Calendar, b: Calendar) =
        a.get(Calendar.YEAR) == b.get(Calendar.YEAR) && a.get(Calendar.DAY_OF_YEAR) == b.get(Calendar.DAY_OF_YEAR)

    private val LINK = Regex("""(?:https?://|mailto:|www\.)[^\s<>"]+""", RegexOption.IGNORE_CASE)

    /** The web links in [text]: where each is, and the address it opens. */
    fun links(text: String): List<Pair<IntRange, String>> = LINK.findAll(text).mapNotNull { match ->
        // A sentence's full stop or closing bracket isn't part of the link.
        val value = match.value.trimEnd('.', ',', ';', ':', '!', '?', ')', ']', '\'', '"')
        if (value.length < 5) return@mapNotNull null
        val range = match.range.first until match.range.first + value.length
        val address = if (value.startsWith("www.", ignoreCase = true)) "https://$value" else value
        range to address
    }.toList()

    /** Text with its web links tappable. */
    fun linked(text: String, linkColor: Color): AnnotatedString = buildAnnotatedString {
        var at = 0
        val style = TextLinkStyles(SpanStyle(color = linkColor, textDecoration = TextDecoration.Underline))
        for ((range, address) in links(text)) {
            append(text.substring(at, range.first))
            withLink(LinkAnnotation.Url(address, style)) { append(text.substring(range)) }
            at = range.last + 1
        }
        append(text.substring(at))
    }
}
