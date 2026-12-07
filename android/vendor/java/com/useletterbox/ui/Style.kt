package com.useletterbox.ui

import android.os.Build
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.useletterbox.ChatConfig
import com.useletterbox.LetterboxTheme
import com.useletterbox.Palette

/** The chat's colors once the app's theme and the look from Settings are put together. */
@Immutable
internal data class Look(
    val dark: Boolean,
    val brand: Color,
    val onBrand: Color,
    val received: Color,
    val receivedText: Color,
    val background: Color,
    val grouped: Boolean,
    /** The app's own logo (a drawable), before the one uploaded in Settings. */
    val logo: Int?,
) {
    /** A soft wash of the brand's color, for chips and icons. */
    val brandSoft: Color get() = brand.copy(alpha = if (dark) 0.22f else 0.12f).compositeOver(background)
}

internal val LocalLook = staticCompositionLocalOf<Look> { error("No chat look") }

internal object ChatColors {
    val online = Color(0xFF1EA446)
    val onlineDark = Color(0xFF3DD164)
}

/** Neutral greys (no tint), so the brand's color is the only color on screen. */
private val Light = lightColorScheme(
    background = Color(0xFFFFFFFF),
    onBackground = Color(0xFF1A1B1E),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF1A1B1E),
    surfaceVariant = Color(0xFFE6E7EA),
    onSurfaceVariant = Color(0xFF5C5E64),
    surfaceTint = Color.Transparent,
    surfaceBright = Color(0xFFFFFFFF),
    surfaceDim = Color(0xFFDDDEE1),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF6F6F8),
    surfaceContainer = Color(0xFFF0F1F3),
    surfaceContainerHigh = Color(0xFFEAEBED),
    surfaceContainerHighest = Color(0xFFE4E5E8),
    secondary = Color(0xFF5C5E64),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFE4E5E8),
    onSecondaryContainer = Color(0xFF1A1B1E),
    tertiary = Color(0xFF5C5E64),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFE4E5E8),
    onTertiaryContainer = Color(0xFF1A1B1E),
    outline = Color(0xFF8D8F96),
    outlineVariant = Color(0xFFD7D8DC),
    error = Color(0xFFC62828),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFCE4E4),
    onErrorContainer = Color(0xFF5F1111),
    inverseSurface = Color(0xFF2E3033),
    inverseOnSurface = Color(0xFFF1F1F3),
    scrim = Color(0xFF000000),
)

private val Dark = darkColorScheme(
    background = Color(0xFF111214),
    onBackground = Color(0xFFE4E4E7),
    surface = Color(0xFF111214),
    onSurface = Color(0xFFE4E4E7),
    surfaceVariant = Color(0xFF34363A),
    onSurfaceVariant = Color(0xFFC3C5CB),
    surfaceTint = Color.Transparent,
    surfaceBright = Color(0xFF37393D),
    surfaceDim = Color(0xFF111214),
    surfaceContainerLowest = Color(0xFF0C0D0E),
    surfaceContainerLow = Color(0xFF191A1C),
    surfaceContainer = Color(0xFF1D1E21),
    surfaceContainerHigh = Color(0xFF27292B),
    surfaceContainerHighest = Color(0xFF323436),
    secondary = Color(0xFFC3C5CB),
    onSecondary = Color(0xFF1A1B1E),
    secondaryContainer = Color(0xFF34363A),
    onSecondaryContainer = Color(0xFFE4E4E7),
    tertiary = Color(0xFFC3C5CB),
    onTertiary = Color(0xFF1A1B1E),
    tertiaryContainer = Color(0xFF34363A),
    onTertiaryContainer = Color(0xFFE4E4E7),
    outline = Color(0xFF8D8F96),
    outlineVariant = Color(0xFF424448),
    error = Color(0xFFFF8A80),
    onError = Color(0xFF4A0B0B),
    errorContainer = Color(0xFF7A1C1C),
    onErrorContainer = Color(0xFFFFDAD6),
    inverseSurface = Color(0xFFE4E4E7),
    inverseOnSurface = Color(0xFF2E3033),
    scrim = Color(0xFF000000),
)

/** Material 3, in the brand's color and the app's font, light or dark as the app and Settings say. */
@Composable
internal fun ChatTheme(config: ChatConfig?, theme: LetterboxTheme, content: @Composable () -> Unit) {
    val dark = Palette.dark(config, theme, isSystemInDarkTheme())
    val context = LocalContext.current
    val base: ColorScheme = when {
        theme.dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S ->
            if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        dark -> Dark
        else -> Light
    }
    val brandArgb = Palette.brand(config, theme, dark)
    val brand = brandArgb?.let(::Color) ?: if (dark) Color(0xFFE4E4E7) else Color(0xFF1A1B1E)
    val onBrand = Color(brandArgb?.let { Palette.onBrand(config, theme, dark, it) } ?: if (dark) 0xFF17181A.toInt() else 0xFFFFFFFF.toInt())
    val background = Palette.pick(dark, theme.backgroundColor, theme.backgroundColorDark)?.let(::Color) ?: base.background
    val received = Palette.pick(dark, theme.teamBubbleColor, theme.teamBubbleColorDark)?.let(::Color) ?: base.surfaceContainerHigh
    val receivedText = Palette.pick(dark, theme.teamTextColor, theme.teamTextColorDark)?.let(::Color)
        ?: if (Palette.pick(dark, theme.teamBubbleColor, theme.teamBubbleColorDark) != null) Color(Palette.readable(received.toArgb())) else base.onSurface
    val scheme = base.copy(
        primary = brand,
        onPrimary = onBrand,
        primaryContainer = brand.copy(alpha = if (dark) 0.24f else 0.14f).compositeOver(background),
        onPrimaryContainer = base.onSurface,
        inversePrimary = brand,
        background = background,
        surface = background,
        surfaceContainerLowest = if (theme.backgroundColor != null) background else base.surfaceContainerLowest,
    )
    val look = Look(
        dark = dark,
        brand = brand,
        onBrand = onBrand,
        received = received,
        receivedText = receivedText,
        background = background,
        grouped = Palette.grouped(config, theme),
        logo = theme.logo,
    )
    val typography = remember(theme.fontFamily) { typography(theme.fontFamily) }
    CompositionLocalProvider(LocalLook provides look) {
        MaterialTheme(colorScheme = scheme, typography = typography, content = content)
    }
}

private fun Color.toArgb(): Int = android.graphics.Color.argb(
    (alpha * 255).toInt(), (red * 255).toInt(), (green * 255).toInt(), (blue * 255).toInt(),
)

/** Material's type scale, in the app's font if it gave one (sizes still follow the phone's font size). */
private fun typography(family: FontFamily?): Typography {
    val base = Typography()
    if (family == null) return base
    fun TextStyle.f() = copy(fontFamily = family)
    return Typography(
        displayLarge = base.displayLarge.f(), displayMedium = base.displayMedium.f(), displaySmall = base.displaySmall.f(),
        headlineLarge = base.headlineLarge.f(), headlineMedium = base.headlineMedium.f(), headlineSmall = base.headlineSmall.f(),
        titleLarge = base.titleLarge.f(), titleMedium = base.titleMedium.f(), titleSmall = base.titleSmall.f(),
        bodyLarge = base.bodyLarge.f(), bodyMedium = base.bodyMedium.f(), bodySmall = base.bodySmall.f(),
        labelLarge = base.labelLarge.f(), labelMedium = base.labelMedium.f(), labelSmall = base.labelSmall.f(),
    )
}

// Bubbles

internal object Bubble {
    val Round: Dp = 20.dp
    val Joined: Dp = 5.dp

    /**
     * A message's shape. Grouped (like Android's own messaging apps): the
     * corners where a run of messages joins are tight, on the sender's side.
     */
    fun shape(fromTeam: Boolean, first: Boolean, last: Boolean, grouped: Boolean): Shape {
        if (!grouped) return RoundedCornerShape(Round)
        val top = if (first) Round else Joined
        val bottom = if (last) Round else Joined
        return if (fromTeam) {
            RoundedCornerShape(topStart = top, topEnd = Round, bottomEnd = Round, bottomStart = bottom)
        } else {
            RoundedCornerShape(topStart = Round, topEnd = top, bottomEnd = bottom, bottomStart = Round)
        }
    }
}

// Faces

/** A person's photo, the app's logo, their portrait (teammates without a photo, as on the website), or their initial. */
@Composable
internal fun Avatar(name: String, image: String?, modifier: Modifier = Modifier, picture: Int? = null, size: Dp = 32.dp, seed: String? = null) {
    val initial: @Composable () -> Unit = {
        Box(
            Modifier.size(size).background(MaterialTheme.colorScheme.surfaceContainerHighest, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                name.firstOrNull()?.uppercase() ?: "?",
                style = TextStyle(fontSize = (size.value * 0.42f).sp, fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
    Box(modifier.size(size).clip(CircleShape).clearAndSetSemantics {}) {
        when {
            picture != null -> Image(painterResource(picture), null, Modifier.size(size), contentScale = ContentScale.Crop)
            image != null -> RemoteImage(image, Modifier.size(size), placeholder = initial)
            seed != null && Portrait.url(seed) != null -> RemoteImage(
                Portrait.url(seed),
                Modifier.size(size).background(Portrait.background(seed), CircleShape),
            )
            else -> initial()
        }
    }
}

/** The same drawn portraits the website shows for teammates without a photo. */
internal object Portrait {
    private val colors = longArrayOf(0xFFDCD0F7, 0xFFCDE5F9, 0xFFFBD6DE, 0xFFFCDFC6, 0xFFCDEEDB, 0xFFEFE4C6)
    private val valid = Regex("^[A-Za-z0-9_-]{1,64}$")

    /** The portrait's background, picked from the seed like the website does. */
    fun background(seed: String): Color {
        var value = 0
        for (char in seed) value = value * 31 + char.code
        return Color(colors[(kotlin.math.abs(value.toLong()) % colors.size).toInt()])
    }

    fun url(seed: String): String? {
        if (!valid.matches(seed)) return null
        val base = com.useletterbox.Letterbox.store?.options?.baseUrl?.trimEnd('/') ?: return null
        return "$base/avatars/$seed/png?v=1"
    }
}

/** Up to three of the team's faces, overlapping. */
@Composable
internal fun TeamAvatars(config: ChatConfig, size: Dp, ring: Color, modifier: Modifier = Modifier) {
    val look = LocalLook.current
    if (config.team.isEmpty()) {
        Avatar(config.company, config.logo, modifier, picture = look.logo, size = size)
        return
    }
    Box(modifier) {
        config.team.take(3).forEachIndexed { index, member ->
            Avatar(
                member.name,
                member.image,
                Modifier
                    .padding(start = size * 0.7f * index)
                    .background(ring, CircleShape)
                    .padding(2.dp),
                size = size - 4.dp,
                seed = member.seed,
            )
        }
    }
}

/** The company's face: its logo shaped like an app icon, else the team, else its initial on the brand's color. */
@Composable
internal fun Identity(config: ChatConfig, size: Dp) {
    val look = LocalLook.current
    val icon = RoundedCornerShape(size * 0.28f)
    val outline = Modifier.size(size).clip(icon).border(0.5.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f), icon)
    Box(Modifier.clearAndSetSemantics {}) {
        when {
            look.logo != null -> Image(painterResource(look.logo), null, outline, contentScale = ContentScale.Crop)
            config.logo != null -> RemoteImage(config.logo, outline.background(MaterialTheme.colorScheme.surfaceContainer))
            config.team.isNotEmpty() -> TeamAvatars(config, size * 0.72f, ring = look.background)
            else -> Box(Modifier.size(size).background(look.brand, CircleShape), contentAlignment = Alignment.Center) {
                Text(
                    config.company.firstOrNull()?.uppercase() ?: "?",
                    style = TextStyle(fontSize = (size.value * 0.42f).sp, fontWeight = FontWeight.SemiBold),
                    color = look.onBrand,
                )
            }
        }
    }
}

/** "● Typically replies in a few minutes" or "● We're away right now". */
@Composable
internal fun StatusDot(online: Boolean, size: Dp = 8.dp) {
    val look = LocalLook.current
    Box(
        Modifier.size(size).background(
            if (online) (if (look.dark) ChatColors.onlineDark else ChatColors.online) else MaterialTheme.colorScheme.outline,
            CircleShape,
        ),
    )
}

@Composable
internal fun StatusPill(text: String, online: Boolean) {
    Row(
        Modifier
            .background(MaterialTheme.colorScheme.surfaceContainerHigh, CircleShape)
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        StatusDot(online)
        Text(text, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
    }
}

/** An icon on a soft circle of the brand's color, heading a card. */
@Composable
internal fun CardIcon(icon: ImageVector, size: Dp = 40.dp) {
    val look = LocalLook.current
    Box(Modifier.size(size).background(look.brandSoft, CircleShape), contentAlignment = Alignment.Center) {
        Icon(icon, null, Modifier.size(size * 0.5f), tint = look.brand)
    }
}

/** A short line in the middle of the chat: "Today 2:19 PM", "Chat ended". */
@Composable
internal fun SystemNote(text: androidx.compose.ui.text.AnnotatedString, modifier: Modifier = Modifier) {
    Text(
        text,
        modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 8.dp),
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
    )
}

@Composable
internal fun SystemNote(text: String, modifier: Modifier = Modifier) =
    SystemNote(androidx.compose.ui.text.AnnotatedString(text), modifier)

/** The brand's color as the main button's. */
@Composable
internal fun brandButtonColors() = androidx.compose.material3.ButtonDefaults.buttonColors(
    containerColor = LocalLook.current.brand,
    contentColor = LocalLook.current.onBrand,
)

/** A soft brand-colored button, for choices and second actions. */
@Composable
internal fun softButtonColors() = androidx.compose.material3.ButtonDefaults.filledTonalButtonColors(
    containerColor = LocalLook.current.brandSoft,
    contentColor = LocalLook.current.brand,
)

/** A neutral grey button. */
@Composable
internal fun greyButtonColors() = androidx.compose.material3.ButtonDefaults.filledTonalButtonColors(
    containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
    contentColor = MaterialTheme.colorScheme.onSurface,
)
