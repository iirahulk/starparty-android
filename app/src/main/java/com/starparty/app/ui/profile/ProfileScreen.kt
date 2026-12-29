package com.starparty.app.ui.profile

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import android.widget.Toast
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AlternateEmail
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.LockClock
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.starparty.app.core.common.HandleRules
import com.starparty.app.core.ui.ElectricBlue
import com.starparty.app.core.ui.ElectricCyan
import com.starparty.app.core.ui.GlossyAvatar
import com.starparty.app.core.ui.GlossyButton
import com.starparty.app.core.ui.GlossyCard
import com.starparty.app.core.ui.GlossyHeaderBar
import com.starparty.app.core.ui.GoldBadge
import com.starparty.app.core.ui.LiveRed
import com.starparty.app.core.ui.LocalStarPartyColors
import com.starparty.app.core.ui.MicGreen
import com.starparty.app.core.ui.SkySoft
import com.starparty.app.core.ui.UserIdentityLabel
import com.starparty.app.data.remote.LiveKitVoiceConfig
import com.starparty.app.domain.model.AppThemeMode
import com.starparty.app.ui.MainViewModel

@Composable
fun ProfileScreen(
    viewModel: MainViewModel,
    onBack: () -> Unit,
    onSignedOut: () -> Unit,
) {
    val user by viewModel.currentUser.collectAsState()
    val themeMode by viewModel.themeMode.collectAsState()
    val ext = LocalStarPartyColors.current
    val context = LocalContext.current

    var nicknameInput by remember(user?.nickname) { mutableStateOf(user?.nickname.orEmpty()) }
    var handleInput by remember(user?.handle) { mutableStateOf(user?.handle.orEmpty()) }
    var nicknameError by remember { mutableStateOf<String?>(null) }
    var handleError by remember { mutableStateOf<String?>(null) }
    var tokenEndpointInput by remember { mutableStateOf(LiveKitVoiceConfig.getTokenEndpoint(context)) }
    var directWssInput by remember { mutableStateOf(LiveKitVoiceConfig.getDirectWssUrl(context)) }
    var directTokenInput by remember { mutableStateOf(LiveKitVoiceConfig.getDirectRoomToken(context)) }

    val now = System.currentTimeMillis()
    val remainingDays = HandleRules.remainingCooldownDays(user?.handleLastChangedAtMs, now)
    val canEditHandle = remainingDays == 0
    val normalizedNewHandle = HandleRules.normalize(handleInput)
    val handleChanged = normalizedNewHandle != user?.handle.orEmpty()
    val handleFormatErr = if (handleChanged && handleInput.isNotBlank()) HandleRules.validationError(handleInput) else null

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        GlossyHeaderBar {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onBack) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back",
                        tint = Color.White,
                    )
                }
                Text(
                    text = "My Profile & Identity",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = Color.White,
                )
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .navigationBarsPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            if (user != null) {
                val u = user!!
                // Identity Header Card
                GlossyCard(
                    modifier = Modifier.fillMaxWidth(),
                    borderColor = ElectricCyan.copy(alpha = 0.45f),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        GlossyAvatar(
                            nickname = u.nickname,
                            accentHex = u.accentHex,
                            size = 64.dp,
                            isOnline = true,
                        )
                        Spacer(Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            UserIdentityLabel(nickname = u.nickname, handle = u.handle)
                            Spacer(Modifier.height(6.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Filled.VerifiedUser,
                                    contentDescription = null,
                                    tint = MicGreen,
                                    modifier = Modifier.size(14.dp),
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    text = "${u.email} • ${if (u.authProvider == "GOOGLE") "Google" else "Verified Email"}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }

                // Edit Nickname (always enabled — non-unique, changeable multiple times)
                GlossyCard(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "Nickname",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    )
                    Text(
                        text = "Not unique — you can change your nickname anytime without any cooldown.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = nicknameInput,
                        onValueChange = {
                            nicknameInput = it.take(30)
                            nicknameError = null
                        },
                        leadingIcon = { Icon(Icons.Filled.Badge, contentDescription = null, tint = ElectricCyan) },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = ElectricCyan,
                            unfocusedBorderColor = ext.glassBorder,
                        ),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    if (!nicknameError.isNullOrBlank()) {
                        Spacer(Modifier.height(6.dp))
                        Text(nicknameError.orEmpty(), color = LiveRed, style = MaterialTheme.typography.bodySmall)
                    }
                    Spacer(Modifier.height(10.dp))
                    GlossyButton(
                        text = "Save Nickname",
                        onClick = {
                            viewModel.updateNickname(nicknameInput.trim()) { err ->
                                nicknameError = err
                            }
                        },
                        enabled = nicknameInput.trim().length >= 2 && nicknameInput.trim() != u.nickname,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }

                // Edit Unique @handle (15-day cooldown enforced)
                GlossyCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Unique @handle",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        )
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(
                                    if (canEditHandle) MicGreen.copy(alpha = 0.16f)
                                    else GoldBadge.copy(alpha = 0.18f)
                                )
                                .padding(horizontal = 8.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.Filled.LockClock,
                                contentDescription = null,
                                tint = if (canEditHandle) MicGreen else GoldBadge,
                                modifier = Modifier.size(13.dp),
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = if (canEditHandle) "Ready to change" else "$remainingDays day(s) left",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = if (canEditHandle) MicGreen else GoldBadge,
                            )
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Always shown directly below your nickname. Can only be changed once every 15 days.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = handleInput,
                        onValueChange = {
                            handleInput = it.replace(" ", "").take(21)
                            handleError = null
                        },
                        enabled = canEditHandle,
                        prefix = { Text("@", color = ElectricCyan, fontWeight = FontWeight.Bold) },
                        leadingIcon = { Icon(Icons.Filled.AlternateEmail, contentDescription = null, tint = ElectricCyan) },
                        isError = handleFormatErr != null,
                        supportingText = {
                            when {
                                !canEditHandle -> Text(
                                    "Cooldown active — you can change @${u.handle} again in $remainingDays day(s).",
                                    color = GoldBadge,
                                )
                                handleFormatErr != null -> Text(handleFormatErr, color = LiveRed)
                                else -> Text("Must be unique across all StarParty users.")
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = ElectricCyan,
                            unfocusedBorderColor = ext.glassBorder,
                        ),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    if (!handleError.isNullOrBlank()) {
                        Spacer(Modifier.height(6.dp))
                        Text(handleError.orEmpty(), color = LiveRed, style = MaterialTheme.typography.bodySmall)
                    }
                    Spacer(Modifier.height(10.dp))
                    GlossyButton(
                        text = if (canEditHandle) "Update @handle (Starts 15-day Cooldown)" else "Locked for $remainingDays day(s)",
                        onClick = {
                            viewModel.updateHandle(normalizedNewHandle) { err ->
                                handleError = err
                            }
                        },
                        enabled = canEditHandle && handleChanged && HandleRules.isValidFormat(handleInput),
                        cyanAccent = canEditHandle,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }

                // LiveKit Voice Setup (100% Free — zero API secret stored on phone)
                GlossyCard(modifier = Modifier.fillMaxWidth()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Filled.Mic,
                            contentDescription = null,
                            tint = MicGreen,
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "LiveKit Voice Setup (Free)",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Option 1: Paste your free Render/Koyeb token server URL (auto-joins every room). Option 2: Paste your LiveKit Cloud wss:// URL + temporary room token for instant testing. Never paste your API secret.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = tokenEndpointInput,
                        onValueChange = { tokenEndpointInput = it.trim() },
                        label = { Text("Token Server URL (Optional)") },
                        placeholder = { Text("https://starparty-voice.onrender.com") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = ElectricCyan,
                            unfocusedBorderColor = ext.glassBorder,
                        ),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = directWssInput,
                        onValueChange = { directWssInput = it.trim() },
                        label = { Text("Direct LiveKit WSS URL (Optional)") },
                        placeholder = { Text("wss://your-project.livekit.cloud") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = ElectricCyan,
                            unfocusedBorderColor = ext.glassBorder,
                        ),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = directTokenInput,
                        onValueChange = { directTokenInput = it.trim() },
                        label = { Text("Temporary Room Token (Optional)") },
                        placeholder = { Text("Paste room JWT from cloud.livekit.io") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = ElectricCyan,
                            unfocusedBorderColor = ext.glassBorder,
                        ),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(10.dp))
                    GlossyButton(
                        text = "Save Voice Settings",
                        onClick = {
                            LiveKitVoiceConfig.save(
                                context = context,
                                tokenEndpoint = tokenEndpointInput,
                                directWssUrl = directWssInput,
                                directRoomToken = directTokenInput,
                            )
                            Toast.makeText(context, "LiveKit voice settings saved!", Toast.LENGTH_SHORT).show()
                        },
                        cyanAccent = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }

                // Theme Toggle
                GlossyCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = if (themeMode == AppThemeMode.DARK) Icons.Filled.DarkMode else Icons.Filled.LightMode,
                                contentDescription = null,
                                tint = ElectricCyan,
                            )
                            Spacer(Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = "Cinema Dark Theme",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                )
                                Text(
                                    text = if (themeMode == AppThemeMode.DARK) "Glossy Deep Navy active" else "Light Cinema active",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        Switch(
                            checked = themeMode == AppThemeMode.DARK,
                            onCheckedChange = { viewModel.toggleTheme() },
                        )
                    }
                }

                // Sign Out
                OutlinedButton(
                    onClick = { viewModel.signOut(onSignedOut) },
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = LiveRed),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .border(1.dp, LiveRed.copy(alpha = 0.5f), RoundedCornerShape(16.dp)),
                ) {
                    Text("Sign Out", fontWeight = FontWeight.Bold)
                }

                Spacer(Modifier.height(16.dp))
            }
        }
    }
}
