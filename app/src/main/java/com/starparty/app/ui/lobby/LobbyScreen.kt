package com.starparty.app.ui.lobby

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.MailOutline
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.starparty.app.core.ui.ElectricBlue
import com.starparty.app.core.ui.ElectricCyan
import com.starparty.app.core.ui.GlossyAvatar
import com.starparty.app.core.ui.GlossyCard
import com.starparty.app.core.ui.GlossyHeaderBar
import com.starparty.app.core.ui.LiveRed
import com.starparty.app.core.ui.LocalStarPartyColors
import com.starparty.app.core.ui.MicGreen
import com.starparty.app.core.ui.PrivacyPill
import com.starparty.app.core.common.RoomLifecycleRules
import com.starparty.app.core.ui.GoldBadge
import com.starparty.app.core.ui.SkySoft
import com.starparty.app.core.ui.UserIdentityLabel
import com.starparty.app.domain.model.AppThemeMode
import com.starparty.app.domain.model.RoomInvite
import com.starparty.app.domain.model.WatchRoom
import com.starparty.app.ui.MainViewModel

private enum class LobbyFilter { PUBLIC, MY_ROOMS }

@Composable
fun LobbyScreen(
    viewModel: MainViewModel,
    onOpenRoom: (String) -> Unit,
    onOpenProfile: () -> Unit,
) {
    val currentUser by viewModel.currentUser.collectAsState()
    val allRooms by viewModel.rooms.collectAsState()
    val invites by viewModel.pendingInvites.collectAsState()
    val themeMode by viewModel.themeMode.collectAsState()
    val nowMs by viewModel.nowMs.collectAsState()
    val ext = LocalStarPartyColors.current

    var searchQuery by remember { mutableStateOf("") }
    var activeFilter by remember { mutableStateOf(LobbyFilter.PUBLIC) }
    var showCreateSheet by remember { mutableStateOf(false) }

    val filteredRooms = remember(allRooms, searchQuery, activeFilter, currentUser?.id) {
        val myId = currentUser?.id
        val byTab = when (activeFilter) {
            LobbyFilter.PUBLIC -> allRooms.filter {
                !it.isPrivate || it.isJoined || it.hostId == myId || it.originalHostId == myId
            }
            LobbyFilter.MY_ROOMS -> allRooms.filter {
                it.isJoined || it.hostId == myId || it.originalHostId == myId
            }
        }
        val q = searchQuery.trim().lowercase()
        if (q.isEmpty()) byTab
        else byTab.filter {
            it.name.lowercase().contains(q) ||
                it.showTitle.lowercase().contains(q) ||
                it.hostNickname.lowercase().contains(q) ||
                it.hostHandle.lowercase().contains(q)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        // Glossy Header with top-right + Create Room icon
        GlossyHeaderBar {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(Brush.linearGradient(listOf(ElectricBlue, ElectricCyan))),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Filled.PlayArrow, contentDescription = null, tint = Color.White, modifier = Modifier.size(24.dp))
                }
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "StarParty Lobby",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold),
                        color = Color.White,
                    )
                    if (currentUser != null) {
                        Text(
                            text = "${currentUser?.nickname}  •  @${currentUser?.handle}",
                            style = MaterialTheme.typography.labelSmall,
                            color = SkySoft,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                IconButton(onClick = viewModel::toggleTheme) {
                    Icon(
                        imageVector = if (themeMode == AppThemeMode.DARK) Icons.Filled.LightMode else Icons.Filled.DarkMode,
                        contentDescription = "Toggle theme",
                        tint = SkySoft,
                    )
                }

                IconButton(onClick = onOpenProfile) {
                    Icon(
                        imageVector = Icons.Filled.Person,
                        contentDescription = "Profile",
                        tint = SkySoft,
                    )
                }

                // Required top-right '+' button to create a Hotstar Watch Party room (Public or Private)
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(Brush.linearGradient(listOf(ElectricBlue, ElectricCyan)))
                        .border(1.dp, Color.White.copy(alpha = 0.55f), CircleShape)
                        .clickable { showCreateSheet = true },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Filled.Add,
                        contentDescription = "Create Hotstar room",
                        tint = Color.White,
                        modifier = Modifier.size(22.dp),
                    )
                }
            }
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .navigationBarsPadding(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Search box
            item {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Search rooms, shows, or @host...") },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null, tint = ElectricCyan) },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(Icons.Filled.Close, contentDescription = "Clear", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = ElectricCyan,
                        unfocusedBorderColor = ext.glassBorder,
                        focusedContainerColor = MaterialTheme.colorScheme.surface,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            // Filter Chips
            item {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    FilterChip(
                        selected = activeFilter == LobbyFilter.PUBLIC,
                        onClick = { activeFilter = LobbyFilter.PUBLIC },
                        label = { Text("All Watch Parties") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = ElectricBlue.copy(alpha = 0.25f),
                            selectedLabelColor = ElectricCyan,
                        ),
                    )
                    FilterChip(
                        selected = activeFilter == LobbyFilter.MY_ROOMS,
                        onClick = { activeFilter = LobbyFilter.MY_ROOMS },
                        label = { Text("My Rooms") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = ElectricBlue.copy(alpha = 0.25f),
                            selectedLabelColor = ElectricCyan,
                        ),
                    )
                }
            }

            // Pending Room Invites
            if (invites.isNotEmpty()) {
                item {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Filled.MailOutline,
                            contentDescription = null,
                            tint = ElectricCyan,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "Room Invites (${invites.size})",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = ElectricCyan,
                        )
                    }
                }
                items(invites, key = { "invite_${it.id}" }) { invite ->
                    InviteCard(
                        invite = invite,
                        onAccept = {
                            viewModel.respondToInvite(invite, true) { joinedId ->
                                onOpenRoom(joinedId)
                            }
                        },
                        onDecline = { viewModel.respondToInvite(invite, false) {} },
                    )
                }
            }

            // Section Title
            item {
                Text(
                    text = if (activeFilter == LobbyFilter.PUBLIC) "Active Hotstar Rooms (${filteredRooms.size})" else "Joined & Hosted (${filteredRooms.size})",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }

            if (filteredRooms.isEmpty()) {
                item {
                    GlossyCard(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Icon(Icons.Filled.Tv, contentDescription = null, tint = ElectricCyan, modifier = Modifier.size(36.dp))
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = "No watch parties found",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "Tap the + button at the top right to host a Hotstar room!",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            } else {
                items(filteredRooms, key = { it.id }) { room ->
                    RoomLobbyCard(
                        room = room,
                        nowMs = nowMs,
                        onJoin = {
                            viewModel.joinRoom(room.id)
                            onOpenRoom(room.id)
                        },
                    )
                }
            }

            item { Spacer(Modifier.height(24.dp)) }
        }
    }

    if (showCreateSheet) {
        CreateRoomSheet(
            onDismiss = { showCreateSheet = false },
            onCreate = { name, showTitle, url, isPrivate ->
                showCreateSheet = false
                viewModel.createRoom(name, showTitle, url, isPrivate) { roomId ->
                    onOpenRoom(roomId)
                }
            },
        )
    }
}

@Composable
private fun InviteCard(
    invite: RoomInvite,
    onAccept: () -> Unit,
    onDecline: () -> Unit,
) {
    GlossyCard(
        modifier = Modifier.fillMaxWidth(),
        borderColor = ElectricCyan.copy(alpha = 0.5f),
        cornerRadius = 18.dp,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            GlossyAvatar(nickname = invite.inviterNickname, size = 42.dp, isOnline = true)
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = invite.roomName,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                UserIdentityLabel(
                    nickname = "Invited by ${invite.inviterNickname}",
                    handle = invite.inviterHandle,
                    compact = true,
                )
            }
        }
        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            OutlinedButton(
                onClick = onDecline,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.weight(1f),
            ) {
                Icon(Icons.Filled.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Decline")
            }
            Button(
                onClick = onAccept,
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = ElectricBlue),
                modifier = Modifier.weight(1f),
            ) {
                Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Join Room")
            }
        }
    }
}

@Composable
private fun RoomLobbyCard(
    room: WatchRoom,
    nowMs: Long,
    onJoin: () -> Unit,
) {
    val remainingCloseMs = RoomLifecycleRules.remainingMsUntilClose(room.emptySinceMs, nowMs)
    GlossyCard(
        modifier = Modifier.fillMaxWidth(),
        cornerRadius = 20.dp,
        borderColor = if (remainingCloseMs != null) GoldBadge.copy(alpha = 0.6f) else null,
        onClick = onJoin,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                PrivacyPill(isPrivate = room.isPrivate)
                if (remainingCloseMs != null) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(GoldBadge.copy(alpha = 0.2f))
                            .border(0.8.dp, GoldBadge.copy(alpha = 0.65f), RoundedCornerShape(50))
                            .padding(horizontal = 8.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Schedule,
                            contentDescription = null,
                            tint = GoldBadge,
                            modifier = Modifier.size(12.dp),
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = "Closes in ${RoomLifecycleRules.formatCountdown(remainingCloseMs)}",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold),
                            color = GoldBadge,
                        )
                    }
                } else if (room.isPlaying) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(LiveRed.copy(alpha = 0.2f))
                            .padding(horizontal = 8.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(LiveRed),
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = "LIVE",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold),
                            color = LiveRed,
                        )
                    }
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Filled.Group,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(Modifier.width(4.dp))
                Text(
                    text = "${room.memberCount}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (room.activeMicCount > 0) {
                    Spacer(Modifier.width(10.dp))
                    Icon(
                        imageVector = Icons.Filled.Mic,
                        contentDescription = null,
                        tint = MicGreen,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(Modifier.width(2.dp))
                    Text(
                        text = "${room.activeMicCount}",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = MicGreen,
                    )
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        Text(
            text = room.name,
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(2.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = Icons.Filled.Tv,
                contentDescription = null,
                tint = ElectricCyan,
                modifier = Modifier.size(15.dp),
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = room.showTitle,
                style = MaterialTheme.typography.bodySmall,
                color = SkySoft.copy(alpha = 0.9f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        Spacer(Modifier.height(12.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f),
            ) {
                GlossyAvatar(
                    nickname = room.hostNickname,
                    size = 36.dp,
                    isOnline = true,
                    isHost = room.hostId.isNotBlank(),
                )
                Spacer(Modifier.width(8.dp))
                // Always show @handle directly below nickname
                UserIdentityLabel(
                    nickname = room.hostNickname,
                    handle = room.hostHandle,
                    compact = true,
                )
            }

            Button(
                onClick = onJoin,
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = ElectricBlue),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            ) {
                Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(4.dp))
                Text(
                    text = if (room.isJoined) "Resume" else "Join",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                )
            }
        }
    }
}
