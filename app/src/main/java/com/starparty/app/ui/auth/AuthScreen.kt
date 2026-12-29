package com.starparty.app.ui.auth

import android.accounts.AccountManager
import android.app.Activity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.starparty.app.core.ui.ElectricBlue
import com.starparty.app.core.ui.ElectricCyan
import com.starparty.app.core.ui.GlossyButton
import com.starparty.app.core.ui.GlossyCard
import com.starparty.app.core.ui.LiveRed
import com.starparty.app.core.ui.LocalStarPartyColors
import com.starparty.app.core.ui.MicGreen
import com.starparty.app.core.ui.NavyAbyss
import com.starparty.app.core.ui.NavyDeep
import com.starparty.app.core.ui.SkySoft
import com.starparty.app.ui.MainViewModel

@Composable
fun AuthScreen(
    viewModel: MainViewModel,
    onAuthenticated: () -> Unit,
) {
    val state by viewModel.authState.collectAsState()
    val ext = LocalStarPartyColors.current

    val googleAccountLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val accountName = result.data?.getStringExtra(AccountManager.KEY_ACCOUNT_NAME)
            if (!accountName.isNullOrBlank()) {
                val displayName = accountName.substringBefore("@")
                    .replace('.', ' ')
                    .replace('_', ' ')
                    .split(" ")
                    .filter { it.isNotBlank() }
                    .joinToString(" ") { part -> part.replaceFirstChar { it.uppercase() } }
                    .ifBlank { "StarParty Viewer" }
                viewModel.signInWithGoogle(accountName, displayName, onAuthenticated)
                return@rememberLauncherForActivityResult
            }
        }
        // If user canceled or no Google account chooser exists on emulator, offer clean demo sign-in
        if (result.resultCode != Activity.RESULT_CANCELED) {
            viewModel.signInWithGoogle("viewer.demo@gmail.com", "Alex Streamer", onAuthenticated)
        }
    }

    val launchGoogleSignIn: () -> Unit = {
        val intent = runCatching {
            AccountManager.newChooseAccountIntent(
                null,
                null,
                arrayOf("com.google"),
                null,
                null,
                null,
                null,
            )
        }.getOrNull()
        if (intent != null) {
            runCatching { googleAccountLauncher.launch(intent) }
                .onFailure {
                    viewModel.signInWithGoogle("viewer.demo@gmail.com", "Alex Streamer", onAuthenticated)
                }
        } else {
            viewModel.signInWithGoogle("viewer.demo@gmail.com", "Alex Streamer", onAuthenticated)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(
                        Color(0xFF040B1A),
                        NavyDeep,
                        Color(0xFF0A1D3D),
                        NavyAbyss,
                    )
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
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.height(16.dp))

            // Glossy StarParty Emblem
            Box(
                modifier = Modifier
                    .size(86.dp)
                    .shadow(24.dp, CircleShape, ambientColor = ElectricCyan, spotColor = ElectricBlue)
                    .clip(CircleShape)
                    .background(Brush.linearGradient(listOf(ElectricBlue, ElectricCyan)))
                    .border(2.dp, Color.White.copy(alpha = 0.55f), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Filled.PlayArrow,
                    contentDescription = "StarParty Logo",
                    tint = Color.White,
                    modifier = Modifier.size(48.dp),
                )
            }

            Spacer(Modifier.height(14.dp))

            Text(
                text = "StarParty",
                style = MaterialTheme.typography.headlineMedium.copy(
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 0.5.sp,
                ),
                color = Color.White,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "Watch Hotstar together in real-time sync",
                style = MaterialTheme.typography.bodyMedium,
                color = SkySoft.copy(alpha = 0.85f),
                textAlign = TextAlign.Center,
            )

            Spacer(Modifier.height(14.dp))

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                FeatureBadge("Synced Playback")
                FeatureBadge("Live Mic")
                FeatureBadge("@Handles")
            }

            Spacer(Modifier.height(24.dp))

            GlossyCard(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 24.dp,
            ) {
                AnimatedContent(
                    targetState = state.codeSent,
                    label = "authStep",
                ) { codeSent ->
                    if (!codeSent) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Text(
                                text = "Sign In or Create Account",
                                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "Enter any email ID to receive a verification code, or continue with Google.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Spacer(Modifier.height(16.dp))

                            OutlinedTextField(
                                value = state.emailInput,
                                onValueChange = viewModel::onEmailChanged,
                                label = { Text("Email address") },
                                placeholder = { Text("you@example.com") },
                                leadingIcon = {
                                    Icon(Icons.Filled.Email, contentDescription = null, tint = ElectricCyan)
                                },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                                shape = RoundedCornerShape(16.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = ElectricCyan,
                                    unfocusedBorderColor = ext.glassBorder,
                                    focusedLabelColor = ElectricCyan,
                                ),
                                modifier = Modifier.fillMaxWidth(),
                            )

                            if (!state.error.isNullOrBlank()) {
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    text = state.error.orEmpty(),
                                    color = LiveRed,
                                    style = MaterialTheme.typography.bodySmall,
                                )
                            }

                            Spacer(Modifier.height(16.dp))

                            GlossyButton(
                                text = if (state.isLoading) "Sending..." else "Send Verification Code",
                                onClick = viewModel::sendEmailCode,
                                enabled = !state.isLoading && state.emailInput.isNotBlank(),
                                cyanAccent = true,
                                modifier = Modifier.fillMaxWidth(),
                            )

                            Spacer(Modifier.height(18.dp))

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                HorizontalDivider(modifier = Modifier.weight(1f), color = ext.divider)
                                Text(
                                    text = "  OR  ",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                HorizontalDivider(modifier = Modifier.weight(1f), color = ext.divider)
                            }

                            Spacer(Modifier.height(18.dp))

                            OutlinedButton(
                                onClick = launchGoogleSignIn,
                                shape = RoundedCornerShape(16.dp),
                                border = BorderStroke(1.2.dp, ElectricCyan.copy(alpha = 0.65f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(50.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.AccountCircle,
                                    contentDescription = null,
                                    tint = ElectricCyan,
                                    modifier = Modifier.size(22.dp),
                                )
                                Spacer(Modifier.width(10.dp))
                                Text(
                                    text = "Sign in with Google",
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                            }

                            Spacer(Modifier.height(8.dp))

                            TextButton(
                                onClick = {
                                    viewModel.signInWithGoogle("guest.demo@gmail.com", "Demo Host", onAuthenticated)
                                },
                                modifier = Modifier.align(Alignment.CenterHorizontally),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.AutoAwesome,
                                    contentDescription = null,
                                    tint = ElectricCyan,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = "Quick Demo Google Sign-In",
                                    color = ElectricCyan,
                                    style = MaterialTheme.typography.labelMedium,
                                )
                            }
                        }
                    } else {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Filled.VerifiedUser,
                                    contentDescription = null,
                                    tint = MicGreen,
                                    modifier = Modifier.size(22.dp),
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = "Verify Your Email",
                                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = "Enter the 6-digit code sent to ${state.emailInput}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )

                            if (!state.demoCodeHint.isNullOrBlank()) {
                                Spacer(Modifier.height(10.dp))
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(ElectricBlue.copy(alpha = 0.16f))
                                        .border(1.dp, ElectricCyan.copy(alpha = 0.4f), RoundedCornerShape(12.dp))
                                        .padding(horizontal = 12.dp, vertical = 8.dp),
                                ) {
                                    Text(
                                        text = "Demo mode OTP code: ${state.demoCodeHint}",
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                        color = SkySoft,
                                    )
                                }
                            }

                            Spacer(Modifier.height(14.dp))

                            OutlinedTextField(
                                value = state.codeInput,
                                onValueChange = viewModel::onCodeChanged,
                                label = { Text("6-digit verification code") },
                                placeholder = { Text("123456") },
                                leadingIcon = {
                                    Icon(Icons.Filled.Lock, contentDescription = null, tint = ElectricCyan)
                                },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                                shape = RoundedCornerShape(16.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = ElectricCyan,
                                    unfocusedBorderColor = ext.glassBorder,
                                    focusedLabelColor = ElectricCyan,
                                ),
                                modifier = Modifier.fillMaxWidth(),
                            )

                            if (!state.error.isNullOrBlank()) {
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    text = state.error.orEmpty(),
                                    color = LiveRed,
                                    style = MaterialTheme.typography.bodySmall,
                                )
                            }

                            Spacer(Modifier.height(16.dp))

                            GlossyButton(
                                text = if (state.isLoading) "Verifying..." else "Verify & Continue",
                                onClick = { viewModel.verifyEmailAndSignIn(onAuthenticated) },
                                enabled = !state.isLoading && state.codeInput.length == 6,
                                cyanAccent = true,
                                modifier = Modifier.fillMaxWidth(),
                            )

                            Spacer(Modifier.height(8.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                TextButton(onClick = viewModel::resetEmailStep) {
                                    Text("Change email", color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                TextButton(onClick = viewModel::sendEmailCode, enabled = !state.isLoading) {
                                    Text("Resend code", color = ElectricCyan)
                                }
                            }

                            if (state.isLoading) {
                                Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(24.dp),
                                        color = ElectricCyan,
                                        strokeWidth = 2.dp,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(20.dp))

            Text(
                text = "Inside each watch party room, every viewer signs into their own Hotstar / JioHotstar account for legitimate playback.",
                style = MaterialTheme.typography.labelSmall,
                color = SkySoft.copy(alpha = 0.65f),
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 12.dp),
            )
            Spacer(Modifier.height(12.dp))
        }
    }
}

@Composable
private fun FeatureBadge(text: String) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(ElectricBlue.copy(alpha = 0.18f))
            .border(1.dp, ElectricCyan.copy(alpha = 0.38f), RoundedCornerShape(50))
            .padding(horizontal = 10.dp, vertical = 4.dp),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
            color = SkySoft,
        )
    }
}
