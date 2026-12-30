package com.starparty.app.ui.room

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.activity.compose.BackHandler
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.starparty.app.core.common.HotstarUrlParser
import com.starparty.app.core.common.TimeFormatter
import com.starparty.app.core.ui.ElectricBlue
import com.starparty.app.core.ui.ElectricCyan
import com.starparty.app.core.ui.GlossyAvatar
import com.starparty.app.core.ui.GlossyHeaderBar
import com.starparty.app.core.ui.GoldBadge
import com.starparty.app.core.ui.LiveRed
import com.starparty.app.core.ui.LocalStarPartyColors
import com.starparty.app.core.ui.MicGreen
import com.starparty.app.core.ui.NavyDeep
import com.starparty.app.core.ui.PrivacyPill
import com.starparty.app.core.ui.SkySoft
import com.starparty.app.core.ui.UserIdentityLabel
import com.starparty.app.domain.model.RoomMessage
import com.starparty.app.domain.model.VoiceParticipant
import com.starparty.app.ui.MainViewModel

@Composable
fun WatchRoomScreen(
    roomId: String,
    viewModel: MainViewModel,
    isInPipMode: Boolean,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val ext = LocalStarPartyColors.current

    val allRooms by viewModel.rooms.collectAsState()
    val room = allRooms.find { it.id == roomId }
    val currentUser by viewModel.currentUser.collectAsState()
    val voiceStatusMessage by viewModel.voiceStatusMessage.collectAsState()
    val activeSpeakerIds by viewModel.activeSpeakerIds.collectAsState()
    val messages by viewModel.observeRoomMessages(roomId).collectAsState(initial = emptyList())
    val voiceParticipants by viewModel.observeRoomVoiceParticipants(roomId).collectAsState(initial = emptyList())

    var draft by remember { mutableStateOf("") }
    var showInviteSheet by remember { mutableStateOf(false) }
    var showChangeUrlDialog by remember { mutableStateOf(false) }
    var showCloseRoomDialog by remember { mutableStateOf(false) }
    var isPlayerFullscreen by remember { mutableStateOf(false) }
    var isMicOn by remember { mutableStateOf(false) }
    val isLocalSpeaking = isMicOn && (currentUser?.id != null && currentUser?.id in activeSpeakerIds)

    val listState = rememberLazyListState()

    val audioPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            isMicOn = true
            viewModel.setMicState(roomId, true)
        }
    }

    DisposableEffect(roomId) {
        onDispose {
            viewModel.setMicState(roomId, false)
        }
    }

    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.lastIndex)
        }
    }

    if (room == null) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background),
            contentAlignment = Alignment.Center,
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("Room not found", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(8.dp))
                TextButton(onClick = onBack) { Text("Back to Lobby") }
            }
        }
        return
    }

    val toggleMic = {
        if (isMicOn) {
            isMicOn = false
            viewModel.setMicState(roomId, false)
        } else {
            val hasPerm = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.RECORD_AUDIO,
            ) == PackageManager.PERMISSION_GRANTED
            if (hasPerm) {
                isMicOn = true
                viewModel.setMicState(roomId, true)
            } else {
                audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
            }
        }
    }

    val isCurrentHost = room.hostId == currentUser?.id
    val leaveAndExit: () -> Unit = {
        viewModel.leaveRoom(roomId)
        onBack()
    }

    BackHandler(enabled = !isPlayerFullscreen) {
        leaveAndExit()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ext.chatBg),
    ) {
        val hideChrome = isInPipMode || isPlayerFullscreen
        // Hide header chrome while in system PiP or fullscreen mode
        if (!hideChrome) {
            GlossyHeaderBar {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 6.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = leaveAndExit) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Leave room",
                            tint = Color.White,
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                text = room.name,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false),
                            )
                            PrivacyPill(isPrivate = room.isPrivate)
                        }
                        val hostText = when {
                            isCurrentHost -> "You are Host"
                            room.hostHandle.isNotBlank() -> "Host: @${room.hostHandle}"
                            else -> "Waiting for Host"
                        }
                        Text(
                            text = "${room.memberCount} watching • ${room.activeMicCount} mic • $hostText",
                            style = MaterialTheme.typography.labelSmall,
                            color = SkySoft,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }

                    // Only the current active Host can manually close the room
                    if (isCurrentHost) {
                        IconButton(onClick = { showCloseRoomDialog = true }) {
                            Icon(
                                imageVector = Icons.Filled.PowerSettingsNew,
                                contentDescription = "Close room",
                                tint = LiveRed,
                            )
                        }
                    }

                    // Change Hotstar link icon
                    IconButton(onClick = { showChangeUrlDialog = true }) {
                        Icon(
                            imageVector = Icons.Filled.Link,
                            contentDescription = "Change Hotstar link",
                            tint = SkySoft,
                        )
                    }

                    // Required top-right icon inside room to search users by @handle & invite
                    Box(
                        modifier = Modifier
                            .padding(end = 6.dp)
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(Brush.linearGradient(listOf(ElectricBlue, ElectricCyan)))
                            .border(1.dp, Color.White.copy(alpha = 0.5f), CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        IconButton(onClick = { showInviteSheet = true }) {
                            Icon(
                                imageVector = Icons.Filled.PersonAdd,
                                contentDescription = "Invite by @handle",
                                tint = Color.White,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                }
            }
        }

        // Pinned Hotstar Player (fills entire screen during PiP or fullscreen)
        HotstarPlayerPanel(
            room = room,
            isInPipMode = isInPipMode,
            onTogglePlayback = { playing, sec -> viewModel.updateRoomPlayback(roomId, playing, sec) },
            onSyncRequested = { sec -> viewModel.updateRoomPlayback(roomId, room.isPlaying, sec) },
            onFullscreenChanged = { isPlayerFullscreen = it },
            modifier = if (hideChrome) Modifier.fillMaxSize() else Modifier.fillMaxWidth(),
        )

        if (!hideChrome) {
            // Compact Live Voice Strip
            if (voiceParticipants.isNotEmpty()) {
                VoiceParticipantsStrip(
                    participants = voiceParticipants,
                    hostUserId = room.hostId,
                    isLocalMicOn = isMicOn,
                    isLocalSpeaking = isLocalSpeaking,
                )
            }

            // Text Chat Stream (every bubble shows nickname with @handle directly underneath!)
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(messages, key = { it.id }) { msg ->
                    ChatBubble(
                        message = msg,
                        isMine = currentUser?.id != null && msg.senderId == currentUser?.id,
                        isCurrentHost = room.hostId.isNotBlank() && msg.senderId == room.hostId,
                    )
                }
            }

            // Bottom Composer Bar with MIC ICON ON THE LEFT of the chat input line!
            val micScale by animateFloatAsState(
                targetValue = when {
                    isLocalSpeaking -> 1.18f
                    isMicOn -> 1.06f
                    else -> 1f
                },
                label = "micPulse",
            )
            Surface(
                color = NavyDeep,
                shadowElevation = 10.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .imePadding(),
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    if (isMicOn || !voiceStatusMessage.isNullOrBlank()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(MicGreen.copy(alpha = 0.14f))
                                .padding(horizontal = 14.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(if (isMicOn) MicGreen else ElectricCyan),
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = when {
                                    isMicOn && !voiceStatusMessage.isNullOrBlank() -> "Mic LIVE • $voiceStatusMessage"
                                    isMicOn -> "Mic LIVE — speaking while watching Hotstar"
                                    else -> voiceStatusMessage.orEmpty()
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isMicOn) MicGreen else SkySoft,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        // Required MIC icon at the LEFT of the chat box line
                        Box(
                            modifier = Modifier
                                .size(46.dp)
                                .scale(micScale)
                                .clip(CircleShape)
                                .background(
                                    if (isMicOn) Brush.linearGradient(listOf(MicGreen, Color(0xFF0FB86A)))
                                    else Brush.linearGradient(listOf(Color(0xFF1A3159), Color(0xFF122340)))
                                )
                                .border(
                                    width = if (isMicOn) 2.dp else 1.dp,
                                    color = if (isMicOn) Color.White.copy(alpha = 0.7f) else ElectricCyan.copy(alpha = 0.4f),
                                    shape = CircleShape,
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            IconButton(onClick = toggleMic) {
                                Icon(
                                    imageVector = if (isMicOn) Icons.Filled.Mic else Icons.Filled.MicOff,
                                    contentDescription = if (isMicOn) "Mute mic" else "Turn mic on",
                                    tint = if (isMicOn) Color(0xFF032312) else SkySoft,
                                )
                            }
                        }

                        OutlinedTextField(
                            value = draft,
                            onValueChange = { draft = it },
                            placeholder = {
                                Text(
                                    if (isMicOn) "Chat while speaking..." else "Message the watch party...",
                                    maxLines = 1,
                                )
                            },
                            singleLine = true,
                            shape = RoundedCornerShape(24.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = ElectricCyan,
                                unfocusedBorderColor = ext.glassBorder,
                                focusedContainerColor = MaterialTheme.colorScheme.surface,
                                unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                            ),
                            modifier = Modifier.weight(1f),
                        )

                        Box(
                            modifier = Modifier
                                .size(46.dp)
                                .clip(CircleShape)
                                .background(
                                    if (draft.isNotBlank()) Brush.linearGradient(listOf(ElectricBlue, ElectricCyan))
                                    else Brush.linearGradient(listOf(Color(0xFF1A3159), Color(0xFF122340)))
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            IconButton(
                                enabled = draft.isNotBlank(),
                                onClick = {
                                    viewModel.sendRoomMessage(roomId, draft.trim())
                                    draft = ""
                                },
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.Send,
                                    contentDescription = "Send",
                                    tint = Color.White,
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showInviteSheet) {
        InviteByHandleSheet(
            roomId = room.id,
            roomName = room.name,
            viewModel = viewModel,
            onDismiss = { showInviteSheet = false },
        )
    }

    if (showChangeUrlDialog) {
        ChangeHotstarUrlDialog(
            currentUrl = room.hotstarUrl,
            currentTitle = room.showTitle,
            onDismiss = { showChangeUrlDialog = false },
            onSave = { url, title ->
                showChangeUrlDialog = false
                viewModel.updateRoomHotstarUrl(room.id, url, title)
            },
        )
    }

    if (showCloseRoomDialog && isCurrentHost) {
        AlertDialog(
            onDismissRequest = { showCloseRoomDialog = false },
            title = { Text("Close Room?") },
            text = {
                Text(
                    "As the current Host, closing \"${room.name}\" ends the watch party immediately for everyone and expires pending invites.\n\nIf you just want to step out, tap Back — the next viewer will become Host (and empty rooms auto-close after 4 minutes)."
                )
            },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = LiveRed),
                    onClick = {
                        showCloseRoomDialog = false
                        viewModel.closeRoom(room.id) { onBack() }
                    },
                ) {
                    Text("Close Room")
                }
            },
            dismissButton = {
                TextButton(onClick = { showCloseRoomDialog = false }) { Text("Cancel") }
            },
        )
    }
}

@Composable
private fun VoiceParticipantsStrip(
    participants: List<VoiceParticipant>,
    hostUserId: String,
    isLocalMicOn: Boolean,
    isLocalSpeaking: Boolean,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(Color(0xFF09162D))
            .padding(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = Icons.Filled.Mic,
            contentDescription = null,
            tint = MicGreen,
            modifier = Modifier.size(16.dp),
        )
        Spacer(Modifier.width(6.dp))
        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            items(participants, key = { it.user.id }) { p ->
                val speaking = if (p.user.isCurrentUser) isLocalSpeaking else p.isSpeaking
                val micActive = if (p.user.isCurrentUser) isLocalMicOn else p.isMicOn
                val isHost = hostUserId.isNotBlank() && p.user.id == hostUserId
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(if (speaking) MicGreen.copy(alpha = 0.18f) else Color.White.copy(alpha = 0.06f))
                        .border(
                            1.dp,
                            if (speaking) MicGreen
                            else if (isHost) GoldBadge.copy(alpha = 0.55f)
                            else if (micActive) ElectricCyan.copy(alpha = 0.4f)
                            else Color.Transparent,
                            RoundedCornerShape(50),
                        )
                        .padding(start = 4.dp, end = 10.dp, top = 5.dp, bottom = 3.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    GlossyAvatar(
                        nickname = p.user.nickname,
                        accentHex = p.user.accentHex,
                        size = 24.dp,
                        isSpeaking = speaking,
                        isHost = isHost,
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "@${p.user.handle}",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = if (speaking) MicGreen else if (isHost) GoldBadge else SkySoft,
                    )
                }
            }
        }
    }
}

@Composable
private fun ChatBubble(
    message: RoomMessage,
    isMine: Boolean,
    isCurrentHost: Boolean,
) {
    val ext = LocalStarPartyColors.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (isMine) Arrangement.End else Arrangement.Start,
        verticalAlignment = Alignment.Bottom,
    ) {
        if (!isMine) {
            GlossyAvatar(
                nickname = message.senderNickname,
                accentHex = message.senderAccentHex,
                size = 32.dp,
                isHost = isCurrentHost,
            )
            Spacer(Modifier.width(8.dp))
        }

        Column(
            modifier = Modifier
                .widthIn(max = 285.dp)
                .clip(
                    RoundedCornerShape(
                        topStart = 16.dp,
                        topEnd = 16.dp,
                        bottomStart = if (isMine) 16.dp else 4.dp,
                        bottomEnd = if (isMine) 4.dp else 16.dp,
                    )
                )
                .background(if (isMine) ext.outgoingBubble else ext.incomingBubble)
                .border(0.8.dp, ext.glassBorder, RoundedCornerShape(16.dp))
                .padding(horizontal = 12.dp, vertical = 8.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                // Always show @handle directly below nickname
                UserIdentityLabel(
                    nickname = message.senderNickname,
                    handle = message.senderHandle,
                    compact = true,
                )
                if (message.isHost) {
                    Text(
                        text = "HOST",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold),
                        color = GoldBadge,
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(GoldBadge.copy(alpha = 0.16f))
                            .padding(horizontal = 5.dp, vertical = 1.dp),
                    )
                }
            }
            Spacer(Modifier.height(4.dp))
            Text(
                text = message.text,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = TimeFormatter.formatChatTime(message.timestampMs),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.align(Alignment.End),
            )
        }
    }
}

@Composable
private fun ChangeHotstarUrlDialog(
    currentUrl: String,
    currentTitle: String,
    onDismiss: () -> Unit,
    onSave: (url: String, showTitle: String) -> Unit,
) {
    var url by remember { mutableStateOf(currentUrl) }
    var title by remember { mutableStateOf(currentTitle) }
    val valid = HotstarUrlParser.isValidHotstarUrl(url)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Change Hotstar Show / Link") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it.take(50) },
                    label = { Text("Show / Movie Title") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = url,
                    onValueChange = { url = it.trim() },
                    label = { Text("Hotstar / JioHotstar URL") },
                    isError = !valid,
                    supportingText = {
                        if (!valid) Text("Must be hotstar.com, jiohotstar.com, jiocinema.com, or disneyplus.com", color = LiveRed)
                    },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            Button(
                enabled = valid,
                onClick = { onSave(HotstarUrlParser.normalizeUrl(url), title.trim().ifBlank { "Hotstar Watch Party" }) },
            ) {
                Text("Update Room")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}
