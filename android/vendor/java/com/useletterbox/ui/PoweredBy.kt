package com.useletterbox.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * "Powered by Letterbox" with the small Letterbox mark, at the foot of the chat
 * while the business is on its free trial. Letterbox hides it once they
 * subscribe (config.branded).
 */
@Composable
internal fun PoweredBy(modifier: Modifier = Modifier) {
    val uri = LocalUriHandler.current
    Row(
        modifier
            .clickable { uri.openUri("https://www.useletterbox.com/?ref=app-chat") }
            .clearAndSetSemantics {
                contentDescription = "Powered by Letterbox"
                role = Role.Button
            }
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        LetterboxMark()
        Text(
            buildAnnotatedString {
                append("Powered by ")
                withStyle(SpanStyle(fontWeight = FontWeight.SemiBold)) { append("Letterbox") }
            },
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** The Letterbox app icon, drawn small: a white L holding an envelope, on the brand blue square. */
@Composable
internal fun LetterboxMark(size: Dp = 12.dp) {
    Canvas(Modifier.size(size)) {
        val s = this.size.width / 24f
        drawRect(Color(0xFF2231DD))
        val envelope = Path().apply {
            moveTo(7.7f * s, 6.85f * s)
            lineTo(17.55f * s, 6.85f * s)
            lineTo(12.6f * s, 11.1f * s)
            close()
        }
        drawPath(envelope, Color.White.copy(alpha = 0.55f))
        drawLine(Color.White.copy(alpha = 0.55f), Offset(17.55f * s, 6.85f * s), Offset(17.55f * s, 16.65f * s), strokeWidth = 1.3f * s)
        val letter = Path().apply {
            moveTo(6.4f * s, 6f * s)
            lineTo(6.4f * s, 17.6f * s)
            lineTo(18f * s, 17.6f * s)
        }
        drawPath(letter, Color.White, style = Stroke(width = 2.8f * s, join = StrokeJoin.Miter))
    }
}
