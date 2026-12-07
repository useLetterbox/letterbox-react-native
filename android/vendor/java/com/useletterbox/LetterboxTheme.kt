package com.useletterbox

import androidx.annotation.ColorInt
import androidx.annotation.DrawableRes
import androidx.compose.ui.text.font.FontFamily
import kotlin.math.pow

/**
 * Your app's look for the chat. Anything you set here wins over the look
 * picked in Letterbox (Settings > Live chat > Mobile app); anything you leave
 * out follows Settings.
 *
 * ```kotlin
 * Letterbox.configure(this, "YOUR_APP_KEY", Letterbox.Options(
 *     theme = LetterboxTheme(
 *         accentColor = getColor(R.color.brand),
 *         accentColorDark = getColor(R.color.brand_dark),
 *         fontFamily = FontFamily(Font(R.font.inter_regular), Font(R.font.inter_semibold, FontWeight.SemiBold)),
 *         logo = R.drawable.logo,
 *     ),
 * ))
 * ```
 */
public class LetterboxTheme @JvmOverloads constructor(
    /** Their messages, buttons and links. */
    @param:ColorInt public val accentColor: Int? = null,
    /** The accent color in dark mode. Left out, [accentColor] is used. */
    @param:ColorInt public val accentColorDark: Int? = null,
    /** Text on the accent color. Left out, it's white or near-black, whichever reads better. */
    @param:ColorInt public val onAccentColor: Int? = null,
    @param:ColorInt public val onAccentColorDark: Int? = null,
    /** The team's message bubbles. */
    @param:ColorInt public val teamBubbleColor: Int? = null,
    @param:ColorInt public val teamBubbleColorDark: Int? = null,
    /** Text in the team's bubbles. */
    @param:ColorInt public val teamTextColor: Int? = null,
    @param:ColorInt public val teamTextColorDark: Int? = null,
    /** Behind the messages and the chat's first screen. */
    @param:ColorInt public val backgroundColor: Int? = null,
    @param:ColorInt public val backgroundColorDark: Int? = null,
    /** Your app's font. Text still grows and shrinks with the phone's font size. */
    public val fontFamily: FontFamily? = null,
    /** Your logo, from your app, in place of the one uploaded in Settings. */
    @param:DrawableRes public val logo: Int? = null,
    public val bubbles: Bubbles? = null,
    public val appearance: Appearance? = null,
    /** Android 12 and later: the chat's surfaces take their colors from the phone's wallpaper. */
    public val dynamicColor: Boolean = false,
) {
    public enum class Bubbles {
        /** Runs of messages grouped, with tighter corners where they join. */
        Grouped,
        /** Every bubble fully rounded. */
        Rounded,
    }

    public enum class Appearance {
        /** Light or dark, as the phone is set. */
        System,
        Light,
        Dark,
    }
}

/** How the app's theme and the look from Settings come together, in colors (ARGB ints). */
internal object Palette {
    private const val INK: Int = 0xFF17181A.toInt()
    private const val WHITE: Int = 0xFFFFFFFF.toInt()

    /** "#0f766e" or "0f766e". */
    fun hex(text: String?): Int? {
        var value = text?.trim() ?: return null
        if (value.startsWith("#")) value = value.substring(1)
        if (value.length != 6) return null
        val rgb = value.toLongOrNull(16) ?: return null
        return (0xFF000000 or rgb).toInt()
    }

    /** White or near-black text, whichever reads better on [argb] (the same rule as the web chat). */
    fun readable(argb: Int): Int {
        fun channel(shift: Int): Double {
            val c = ((argb shr shift) and 0xFF) / 255.0
            return if (c <= 0.03928) c / 12.92 else ((c + 0.055) / 1.055).pow(2.4)
        }
        val luminance = 0.2126 * channel(16) + 0.7152 * channel(8) + 0.0722 * channel(0)
        val onWhite = 1.05 / (luminance + 0.05)
        val onInk = (luminance + 0.05) / (0.0091 + 0.05)
        return if (onWhite >= onInk || onWhite >= 3) WHITE else INK
    }

    /** Dark mode: the app's choice, else the one in Settings, else the phone's. */
    fun dark(config: ChatConfig?, theme: LetterboxTheme, systemDark: Boolean): Boolean =
        when (theme.appearance ?: settingsAppearance(config)) {
            LetterboxTheme.Appearance.Light -> false
            LetterboxTheme.Appearance.Dark -> true
            else -> systemDark
        }

    private fun settingsAppearance(config: ChatConfig?) = when (config?.look?.appearance) {
        "light" -> LetterboxTheme.Appearance.Light
        "dark" -> LetterboxTheme.Appearance.Dark
        else -> null
    }

    /** Their bubbles, buttons and links: the app's color, else the one in Settings (with its dark mode version). */
    fun brand(config: ChatConfig?, theme: LetterboxTheme, dark: Boolean): Int? {
        theme.accentColor?.let { light -> return if (dark) theme.accentColorDark ?: light else light }
        if (config == null) return null
        return if (dark) hex(config.look?.darkColor) ?: hex(config.color) else hex(config.color)
    }

    fun onBrand(config: ChatConfig?, theme: LetterboxTheme, dark: Boolean, brand: Int): Int {
        (if (dark) theme.onAccentColorDark ?: theme.onAccentColor else theme.onAccentColor)?.let { return it }
        if (theme.accentColor != null || config == null) return readable(brand)
        val settings = if (dark && config.look?.darkColor != null) config.look.darkTextColor else config.textColor
        return hex(settings) ?: readable(brand)
    }

    /** Grouped runs, unless they picked plain rounded bubbles. */
    fun grouped(config: ChatConfig?, theme: LetterboxTheme): Boolean =
        theme.bubbles?.let { it == LetterboxTheme.Bubbles.Grouped } ?: (config?.look?.bubbles != "rounded")

    fun pick(dark: Boolean, light: Int?, darkColor: Int?): Int? = if (dark) darkColor ?: light else light
}
