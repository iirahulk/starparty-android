package com.starparty.app.ui.lobby

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.starparty.app.core.common.HotstarUrlParser
import com.starparty.app.core.ui.ElectricBlue
import com.starparty.app.core.ui.ElectricCyan
import com.starparty.app.core.ui.GlossyButton
import com.starparty.app.core.ui.LiveRed
import com.starparty.app.core.ui.LocalStarPartyColors
import com.starparty.app.core.ui.PrivatePurple

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CreateRoomSheet(
    onDismiss: () -> Unit,
    onCreate: (name: String, showTitle: String, hotstarUrl: String, isPrivate: Boolean) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val ext = LocalStarPartyColors.current

    var roomName by remember { mutableStateOf("") }
    var showTitle by remember { mutableStateOf("") }
    var hotstarUrl by remember { mutableStateOf("") }
    var isPrivate by remember { mutableStateOf(false) }

    val urlValid = HotstarUrlParser.isValidHotstarUrl(hotstarUrl)
    val canCreate = roomName.trim().length >= 2 && urlValid

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Filled.Tv,
                    contentDescription = null,
                    tint = ElectricCyan,
                    modifier = Modifier.size(26.dp),
                )
                Spacer(Modifier.width(10.dp))
                Column {
                    Text(
                        text = "Create Hotstar Watch Party",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = "Watch together in sync with text & live mic",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            Spacer(Modifier.height(18.dp))

            Text(
                text = "Room Privacy",
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                PrivacyOptionCard(
                    title = "Public Room",
                    subtitle = "Visible in lobby to all",
                    icon = Icons.Filled.Public,
                    accent = ElectricCyan,
                    selected = !isPrivate,
                    onClick = { isPrivate = false },
                    modifier = Modifier.weight(1f),
                )
                PrivacyOptionCard(
                    title = "Private Room",
                    subtitle = "Invite by @handle only",
                    icon = Icons.Filled.Lock,
                    accent = PrivatePurple,
                    selected = isPrivate,
                    onClick = { isPrivate = true },
                    modifier = Modifier.weight(1f),
                )
            }

            Spacer(Modifier.height(16.dp))

            OutlinedTextField(
                value = roomName,
                onValueChange = { roomName = it.take(40) },
                label = { Text("Room Name") },
                placeholder = { Text("e.g. Friday Night IPL Screening") },
                leadingIcon = { Icon(Icons.Filled.Tv, contentDescription = null, tint = ElectricCyan) },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = ElectricCyan,
                    unfocusedBorderColor = ext.glassBorder,
                    focusedLabelColor = ElectricCyan,
                ),
                modifier = Modifier.fillMaxWidth(),
            )

            Spacer(Modifier.height(12.dp))

            OutlinedTextField(
                value = showTitle,
                onValueChange = { showTitle = it.take(50) },
                label = { Text("Show / Movie Title (optional)") },
                placeholder = { Text("e.g. IND vs AUS Live / Loki S2") },
                leadingIcon = { Icon(Icons.Filled.Movie, contentDescription = null, tint = ElectricCyan) },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = ElectricCyan,
                    unfocusedBorderColor = ext.glassBorder,
                    focusedLabelColor = ElectricCyan,
                ),
                modifier = Modifier.fillMaxWidth(),
            )

            Spacer(Modifier.height(12.dp))

            OutlinedTextField(
                value = hotstarUrl,
                onValueChange = { hotstarUrl = it.trim() },
                label = { Text("Hotstar / JioHotstar Link (optional)") },
                placeholder = { Text("https://www.hotstar.com/in/...") },
                leadingIcon = { Icon(Icons.Filled.Link, contentDescription = null, tint = ElectricCyan) },
                isError = !urlValid,
                supportingText = {
                    if (!urlValid) {
                        Text(
                            "Enter a valid hotstar.com, jiohotstar.com, jiocinema.com, or disneyplus.com link.",
                            color = LiveRed,
                        )
                    } else {
                        Text("Leave blank to open Hotstar home & pick a show inside the room.")
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = ElectricCyan,
                    unfocusedBorderColor = ext.glassBorder,
                    focusedLabelColor = ElectricCyan,
                ),
                modifier = Modifier.fillMaxWidth(),
            )

            Spacer(Modifier.height(18.dp))

            GlossyButton(
                text = if (isPrivate) "Create Private Watch Party" else "Create Public Watch Party",
                onClick = {
                    onCreate(
                        roomName.trim(),
                        showTitle.trim().ifBlank { "Hotstar Watch Party" },
                        HotstarUrlParser.normalizeUrl(hotstarUrl),
                        isPrivate,
                    )
                },
                enabled = canCreate,
                cyanAccent = !isPrivate,
                modifier = Modifier.fillMaxWidth(),
            )

            Spacer(Modifier.height(14.dp))
        }
    }
}

@Composable
private fun PrivacyOptionCard(
    title: String,
    subtitle: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    accent: Color,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val bg = if (selected) accent.copy(alpha = 0.16f) else Color.Transparent
    val border = if (selected) accent else MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(bg)
            .border(if (selected) 1.6.dp else 1.dp, border, RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(12.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (selected) accent else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(20.dp),
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
            color = if (selected) accent else MaterialTheme.colorScheme.onSurface,
        )
        Text(
            text = subtitle,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
