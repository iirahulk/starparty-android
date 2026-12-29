package com.starparty.app.ui.room

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AlternateEmail
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.starparty.app.core.common.HandleRules
import com.starparty.app.core.ui.ElectricBlue
import com.starparty.app.core.ui.ElectricCyan
import com.starparty.app.core.ui.GlossyAvatar
import com.starparty.app.core.ui.GlossyCard
import com.starparty.app.core.ui.LiveRed
import com.starparty.app.core.ui.LocalStarPartyColors
import com.starparty.app.core.ui.MicGreen
import com.starparty.app.core.ui.UserIdentityLabel
import com.starparty.app.ui.MainViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InviteByHandleSheet(
    roomId: String,
    roomName: String,
    viewModel: MainViewModel,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val ext = LocalStarPartyColors.current

    var query by remember { mutableStateOf("") }
    var invitedHandles by remember { mutableStateOf(setOf<String>()) }
    var feedbackError by remember { mutableStateOf<String?>(null) }
    var feedbackOk by remember { mutableStateOf<String?>(null) }

    val results by viewModel.searchUsersByHandle(query).collectAsState(initial = emptyList())
    val normalizedQuery = HandleRules.normalize(query)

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
                .padding(horizontal = 20.dp, vertical = 8.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Filled.PersonAdd,
                    contentDescription = null,
                    tint = ElectricCyan,
                    modifier = Modifier.size(24.dp),
                )
                Spacer(Modifier.width(10.dp))
                Column {
                    Text(
                        text = "Invite Friends by @handle",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    )
                    Text(
                        text = "Room: $roomName",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            Spacer(Modifier.height(14.dp))

            OutlinedTextField(
                value = query,
                onValueChange = {
                    query = it.replace(" ", "")
                    feedbackError = null
                    feedbackOk = null
                },
                placeholder = { Text("Search @handle (e.g. priya_v)") },
                prefix = { Text("@", color = ElectricCyan, fontWeight = FontWeight.Bold) },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null, tint = ElectricCyan) },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = ElectricCyan,
                    unfocusedBorderColor = ext.glassBorder,
                ),
                modifier = Modifier.fillMaxWidth(),
            )

            if (!feedbackError.isNullOrBlank()) {
                Spacer(Modifier.height(8.dp))
                Text(feedbackError.orEmpty(), color = LiveRed, style = MaterialTheme.typography.bodySmall)
            }
            if (!feedbackOk.isNullOrBlank()) {
                Spacer(Modifier.height(8.dp))
                Text(feedbackOk.orEmpty(), color = MicGreen, style = MaterialTheme.typography.bodySmall)
            }

            Spacer(Modifier.height(12.dp))

            if (results.isEmpty()) {
                GlossyCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Icon(Icons.Filled.AlternateEmail, contentDescription = null, tint = ElectricCyan)
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = if (normalizedQuery.isBlank()) "No other users found yet" else "No exact match for @$normalizedQuery",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        if (HandleRules.isValidFormat(normalizedQuery)) {
                            Spacer(Modifier.height(8.dp))
                            Button(
                                onClick = {
                                    viewModel.inviteByHandle(roomId, normalizedQuery) { err ->
                                        if (err != null) feedbackError = err
                                        else {
                                            invitedHandles = invitedHandles + normalizedQuery
                                            feedbackOk = "Invited @$normalizedQuery!"
                                        }
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = ElectricBlue),
                                shape = RoundedCornerShape(12.dp),
                            ) {
                                Text("Try inviting @$normalizedQuery")
                            }
                        }
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 320.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(vertical = 4.dp),
                ) {
                    items(results, key = { it.id }) { user ->
                        val alreadyInvited = user.handle in invitedHandles
                        GlossyCard(
                            modifier = Modifier.fillMaxWidth(),
                            cornerRadius = 16.dp,
                            contentPadding = PaddingValues(12.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                GlossyAvatar(
                                    nickname = user.nickname,
                                    accentHex = user.accentHex,
                                    size = 40.dp,
                                    isOnline = user.isOnline,
                                )
                                Spacer(Modifier.width(10.dp))
                                // Always show @handle directly below nickname
                                UserIdentityLabel(
                                    nickname = user.nickname,
                                    handle = user.handle,
                                    compact = true,
                                    modifier = Modifier.weight(1f),
                                )
                                Button(
                                    onClick = {
                                        viewModel.inviteByHandle(roomId, user.handle) { err ->
                                            if (err != null) {
                                                feedbackError = err
                                            } else {
                                                invitedHandles = invitedHandles + user.handle
                                                feedbackOk = "Invite sent to @${user.handle}"
                                            }
                                        }
                                    },
                                    enabled = !alreadyInvited,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = if (alreadyInvited) MicGreen.copy(alpha = 0.25f) else ElectricBlue,
                                    ),
                                    shape = RoundedCornerShape(12.dp),
                                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                                ) {
                                    Text(
                                        text = if (alreadyInvited) "Invited" else "Invite",
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(14.dp))
        }
    }
}
