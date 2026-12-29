package com.starparty.app.ui.auth

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AlternateEmail
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.unit.dp
import com.starparty.app.core.common.HandleRules
import com.starparty.app.core.ui.ElectricBlue
import com.starparty.app.core.ui.ElectricCyan
import com.starparty.app.core.ui.GlossyAvatar
import com.starparty.app.core.ui.GlossyButton
import com.starparty.app.core.ui.GlossyCard
import com.starparty.app.core.ui.LiveRed
import com.starparty.app.core.ui.LocalStarPartyColors
import com.starparty.app.core.ui.MicGreen
import com.starparty.app.core.ui.NavyAbyss
import com.starparty.app.core.ui.NavyDeep
import com.starparty.app.core.ui.SkySoft
import com.starparty.app.core.ui.UserIdentityLabel
import com.starparty.app.ui.MainViewModel

@Composable
fun OnboardingHandleScreen(
    viewModel: MainViewModel,
    onCompleted: () -> Unit,
) {
    val currentUser by viewModel.currentUser.collectAsState()
    val ext = LocalStarPartyColors.current

    var nickname by remember(currentUser?.id) {
        mutableStateOf(currentUser?.nickname.orEmpty())
    }
    var handleInput by remember(currentUser?.id) {
        val existing = currentUser?.handle.orEmpty()
        mutableStateOf(if (existing.startsWith("pending_")) "" else existing)
    }
    var submitError by remember { mutableStateOf<String?>(null) }
    var isSaving by remember { mutableStateOf(false) }

    val normalizedHandle = HandleRules.normalize(handleInput)
    val formatError = if (handleInput.isNotBlank()) HandleRules.validationError(handleInput) else null
    val canSubmit = nickname.trim().length >= 2 && HandleRules.isValidFormat(handleInput) && !isSaving

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFF040B1A), NavyDeep, Color(0xFF0B1F42), NavyAbyss)
                )
            ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 20.dp),
        ) {
            Spacer(Modifier.height(12.dp))
            Text(
                text = "Create Your Identity",
                style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.ExtraBold),
                color = Color.White,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = "Pick a nickname for friends to see and claim your unique @handle so anyone can invite you to a Hotstar Watch Party.",
                style = MaterialTheme.typography.bodyMedium,
                color = SkySoft.copy(alpha = 0.85f),
            )

            Spacer(Modifier.height(20.dp))

            // Live Identity Preview showing @handle strictly underneath nickname
            GlossyCard(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 20.dp,
                borderColor = ElectricCyan.copy(alpha = 0.45f),
            ) {
                Text(
                    text = "LIVE PREVIEW",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = ElectricCyan,
                )
                Spacer(Modifier.height(10.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    GlossyAvatar(
                        nickname = nickname.ifBlank { "Your Name" },
                        accentHex = currentUser?.accentHex ?: 0xFF1F80E0,
                        size = 52.dp,
                        isOnline = true,
                    )
                    UserIdentityLabel(
                        nickname = nickname.ifBlank { "Your Nickname" },
                        handle = normalizedHandle.ifBlank { "your_handle" },
                    )
                }
            }

            Spacer(Modifier.height(18.dp))

            GlossyCard(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 24.dp,
            ) {
                OutlinedTextField(
                    value = nickname,
                    onValueChange = {
                        nickname = it.take(30)
                        submitError = null
                    },
                    label = { Text("Nickname") },
                    placeholder = { Text("e.g. Movie Buff Rahul") },
                    leadingIcon = {
                        Icon(Icons.Filled.Badge, contentDescription = null, tint = ElectricCyan)
                    },
                    supportingText = {
                        Text("Not unique — you can change your nickname anytime.")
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

                Spacer(Modifier.height(14.dp))

                OutlinedTextField(
                    value = handleInput,
                    onValueChange = { raw ->
                        handleInput = raw.replace(" ", "").take(21)
                        submitError = null
                    },
                    label = { Text("Unique Handle") },
                    placeholder = { Text("rahul_cinema") },
                    prefix = { Text("@", color = ElectricCyan, fontWeight = FontWeight.Bold) },
                    leadingIcon = {
                        Icon(Icons.Filled.AlternateEmail, contentDescription = null, tint = ElectricCyan)
                    },
                    trailingIcon = {
                        if (handleInput.isNotBlank() && formatError == null) {
                            Icon(Icons.Filled.CheckCircle, contentDescription = "Valid", tint = MicGreen)
                        }
                    },
                    isError = formatError != null,
                    supportingText = {
                        if (formatError != null) {
                            Text(formatError, color = LiveRed)
                        } else {
                            Text("3–20 chars: lowercase letters, numbers, and underscores.")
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

                Spacer(Modifier.height(12.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(ElectricBlue.copy(alpha = 0.14f))
                        .border(1.dp, ElectricCyan.copy(alpha = 0.3f), RoundedCornerShape(12.dp))
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Filled.Schedule,
                        contentDescription = null,
                        tint = ElectricCyan,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "Your @handle is unique and appears directly below your nickname. After saving, it can be changed once every 15 days.",
                        style = MaterialTheme.typography.labelSmall,
                        color = SkySoft,
                    )
                }

                if (!submitError.isNullOrBlank()) {
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = submitError.orEmpty(),
                        color = LiveRed,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }

                Spacer(Modifier.height(18.dp))

                GlossyButton(
                    text = if (isSaving) "Saving..." else "Enter StarParty Lobby",
                    onClick = {
                        isSaving = true
                        submitError = null
                        viewModel.completeOnboarding(nickname.trim(), normalizedHandle) { err ->
                            isSaving = false
                            if (err != null) {
                                submitError = err
                            } else {
                                onCompleted()
                            }
                        }
                    },
                    enabled = canSubmit,
                    cyanAccent = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}
