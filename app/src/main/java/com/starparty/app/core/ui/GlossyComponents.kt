package com.starparty.app.core.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun GlossyHeaderBar(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    val ext = LocalStarPartyColors.current
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(Brush.horizontalGradient(listOf(ext.headerStart, ext.headerEnd)))
            .statusBarsPadding(),
        content = content,
    )
}

@Composable
fun GlossyCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 20.dp,
    borderColor: Color? = null,
    onClick: (() -> Unit)? = null,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    content: @Composable ColumnScope.() -> Unit,
) {
    val ext = LocalStarPartyColors.current
    val shape = RoundedCornerShape(cornerRadius)
    val clickMod = if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier
    Surface(
        modifier = modifier
            .shadow(
                elevation = if (ext.isDark) 8.dp else 6.dp,
                shape = shape,
                ambientColor = ElectricBlue.copy(alpha = 0.22f),
                spotColor = ElectricCyan.copy(alpha = 0.18f),
            )
            .clip(shape)
            .background(Brush.verticalGradient(listOf(ext.cardStart, ext.cardEnd)))
            .border(BorderStroke(1.dp, borderColor ?: ext.glassBorder), shape)
            .then(clickMod),
        color = Color.Transparent,
        shape = shape,
    ) {
        Column(modifier = Modifier.padding(contentPadding), content = content)
    }
}

@Composable
fun GlossyButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    cyanAccent: Boolean = false,
) {
    val gradient = if (cyanAccent) {
        Brush.horizontalGradient(listOf(ElectricBlue, ElectricCyan))
    } else {
        Brush.horizontalGradient(listOf(Color(0xFF0E4FA8), ElectricBlue, Color(0xFF1995FF)))
    }
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier
            .height(50.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(
                if (enabled) gradient
                else Brush.horizontalGradient(listOf(Color.Gray.copy(0.35f), Color.Gray.copy(0.25f)))
            ),
        colors = ButtonDefaults.buttonColors(
            containerColor = Color.Transparent,
            disabledContainerColor = Color.Transparent,
            contentColor = Color.White,
        ),
        shape = RoundedCornerShape(16.dp),
        contentPadding = PaddingValues(horizontal = 20.dp),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
            color = if (enabled) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/**
 * Always displays the user's non-unique Nickname with their unique `@handle`
 * directly underneath it — core identity rule across the entire StarParty app.
 */
@Composable
fun UserIdentityLabel(
    nickname: String,
    handle: String,
    modifier: Modifier = Modifier,
    nicknameColor: Color = MaterialTheme.colorScheme.onSurface,
    compact: Boolean = false,
) {
    val ext = LocalStarPartyColors.current
    Column(modifier = modifier) {
        Text(
            text = nickname.ifBlank { "Member" },
            style = if (compact) MaterialTheme.typography.labelLarge else MaterialTheme.typography.titleMedium,
            color = nicknameColor,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = "@${handle.removePrefix("@")}",
            style = MaterialTheme.typography.labelSmall,
            color = ext.handleText,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
fun GlossyAvatar(
    nickname: String,
    accentHex: Long = 0xFF1F80E0,
    size: Dp = 46.dp,
    isSpeaking: Boolean = false,
    isOnline: Boolean = false,
    isHost: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val initials = nickname.trim()
        .split(" ")
        .filter { it.isNotEmpty() }
        .take(2)
        .joinToString("") { it.first().uppercase() }
        .ifEmpty { "SP" }
    val ringWidth = when {
        isHost -> if (size <= 28.dp) 2.2.dp else 2.6.dp
        isSpeaking -> 2.5.dp
        else -> 1.5.dp
    }
    val ringBrush = when {
        isHost -> Brush.linearGradient(
            listOf(Color(0xFFFFF3B0), GoldBadge, Color(0xFFD97706))
        )
        isSpeaking -> Brush.linearGradient(listOf(MicGreen, MicGreen))
        else -> Brush.linearGradient(
            listOf(ElectricCyan.copy(alpha = 0.7f), ElectricCyan.copy(alpha = 0.7f))
        )
    }

    Box(modifier = modifier.size(size)) {
        Box(
            modifier = Modifier
                .size(size)
                .clip(CircleShape)
                .background(
                    Brush.linearGradient(
                        listOf(Color(accentHex), NavyDeep)
                    )
                )
                .border(ringWidth, ringBrush, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = initials,
                color = Color.White,
                fontWeight = FontWeight.ExtraBold,
                fontSize = (size.value * 0.34f).sp,
            )
        }
        if (isHost) {
            val crownWidth = (size.value * 0.44f).coerceIn(11f, 22f).dp
            HostCrownBadge(
                width = crownWidth,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .offset(y = -(crownWidth * 0.46f)),
            )
        }
        if (isOnline || isSpeaking) {
            Box(
                modifier = Modifier
                    .size(size * 0.28f)
                    .align(Alignment.BottomEnd)
                    .clip(CircleShape)
                    .background(if (isSpeaking) MicGreen else ElectricCyan)
                    .border(2.dp, MaterialTheme.colorScheme.surface, CircleShape),
            )
        }
    }
}

@Composable
private fun HostCrownBadge(
    width: Dp,
    modifier: Modifier = Modifier,
) {
    val height = width * 0.72f
    Canvas(modifier = modifier.size(width = width, height = height)) {
        val w = size.width
        val h = size.height
        val path = Path().apply {
            moveTo(w * 0.12f, h * 0.88f)
            lineTo(w * 0.04f, h * 0.28f)
            lineTo(w * 0.30f, h * 0.56f)
            lineTo(w * 0.50f, h * 0.08f)
            lineTo(w * 0.70f, h * 0.56f)
            lineTo(w * 0.96f, h * 0.28f)
            lineTo(w * 0.88f, h * 0.88f)
            close()
        }
        drawPath(
            path = path,
            brush = Brush.verticalGradient(
                colors = listOf(Color(0xFFFFF3B0), GoldBadge, Color(0xFFD97706)),
            ),
        )
        drawPath(
            path = path,
            color = Color(0xFF0A1426).copy(alpha = 0.88f),
            style = Stroke(width = (w * 0.08f).coerceAtLeast(1.2f), join = StrokeJoin.Round),
        )
    }
}

@Composable
fun PrivacyPill(isPrivate: Boolean) {
    val bg = if (isPrivate) PrivatePurple.copy(alpha = 0.2f) else ElectricCyan.copy(alpha = 0.18f)
    val fg = if (isPrivate) PrivatePurple else ElectricCyan
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(bg)
            .border(0.8.dp, fg.copy(alpha = 0.6f), RoundedCornerShape(50))
            .padding(horizontal = 8.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        Text(
            text = if (isPrivate) "PRIVATE" else "PUBLIC",
            style = MaterialTheme.typography.labelSmall,
            color = fg,
            fontWeight = FontWeight.ExtraBold,
        )
    }
}
