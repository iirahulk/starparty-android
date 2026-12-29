package com.starparty.app.ui.auth

import android.app.Activity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.google.android.gms.auth.api.signin.GoogleSignInOptions
import com.google.android.gms.common.api.ApiException
import com.starparty.app.R
import com.starparty.app.core.ui.ElectricBlue
import com.starparty.app.core.ui.ElectricCyan
import com.starparty.app.core.ui.GlossyButton
import com.starparty.app.core.ui.GlossyCard
import com.starparty.app.core.ui.LiveRed
import com.starparty.app.core.ui.LocalStarPartyColors
import com.starparty.app.core.ui.NavyAbyss
import com.starparty.app.core.ui.NavyDeep
import com.starparty.app.core.ui.SkySoft
import com.starparty.app.ui.MainViewModel

@Suppress("DEPRECATION")
@Composable
fun AuthScreen(
    viewModel: MainViewModel,
    onAuthenticated: () -> Unit,
) {
    val state by viewModel.authState.collectAsState()
    val ext = LocalStarPartyColors.current
    val context = LocalContext.current
    var showPassword by remember { mutableStateOf(false) }

    val googleSignInClient = remember(context) {
        val gso = GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
            .requestIdToken(context.getString(R.string.default_web_client_id))
            .requestEmail()
            .build()
        GoogleSignIn.getClient(context, gso)
    }

    val googleLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val task = GoogleSignIn.getSignedInAccountFromIntent(result.data)
            runCatching {
                val account = task.getResult(ApiException::class.java)
                val idToken = account.idToken ?: error("Google did not return an ID token. Check SHA-1 in Firebase Console.")
                viewModel.signInWithGoogleIdToken(idToken, onAuthenticated)
            }.onFailure { err ->
                viewModel.setAuthError(
                    err.message ?: "Google Sign-In failed. Ensure your SHA-1 fingerprint is registered in Firebase."
                )
            }
        }
    }

    val launchGoogleSignIn: () -> Unit = {
        runCatching { googleSignInClient.signOut() }
        googleLauncher.launch(googleSignInClient.signInIntent)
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
                text = "Watch Hotstar live with friends in sync",
                style = MaterialTheme.typography.bodyMedium,
                color = SkySoft.copy(alpha = 0.85f),
                textAlign = TextAlign.Center,
            )

            Spacer(Modifier.height(14.dp))

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                FeatureBadge("Live Sync")
                FeatureBadge("LiveKit Mic")
                FeatureBadge("@Handles")
            }

            Spacer(Modifier.height(24.dp))

            GlossyCard(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 24.dp,
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = if (state.isSignUpMode) "Create StarParty Account" else "Sign In to StarParty",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = if (state.isSignUpMode) {
                            "Create an account with email (we'll send a verification link) or sign in with Google."
                        } else {
                            "Sign in with your Google account or email & password to join friends live."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )

                    Spacer(Modifier.height(16.dp))

                    OutlinedButton(
                        onClick = launchGoogleSignIn,
                        enabled = !state.isLoading,
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.2.dp, ElectricCyan.copy(alpha = 0.75f)),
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
                            text = "Continue with Google",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }

                    Spacer(Modifier.height(16.dp))

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        HorizontalDivider(modifier = Modifier.weight(1f), color = ext.divider)
                        Text(
                            text = "  OR EMAIL  ",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        HorizontalDivider(modifier = Modifier.weight(1f), color = ext.divider)
                    }

                    Spacer(Modifier.height(16.dp))

                    OutlinedTextField(
                        value = state.emailInput,
                        onValueChange = viewModel::onEmailChanged,
                        label = { Text("Email address") },
                        placeholder = { Text("you@example.com") },
                        leadingIcon = { Icon(Icons.Filled.Email, contentDescription = null, tint = ElectricCyan) },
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

                    Spacer(Modifier.height(12.dp))

                    OutlinedTextField(
                        value = state.passwordInput,
                        onValueChange = viewModel::onPasswordChanged,
                        label = { Text("Password") },
                        placeholder = { Text("Minimum 6 characters") },
                        leadingIcon = { Icon(Icons.Filled.Lock, contentDescription = null, tint = ElectricCyan) },
                        trailingIcon = {
                            IconButton(onClick = { showPassword = !showPassword }) {
                                Icon(
                                    imageVector = if (showPassword) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                    contentDescription = "Toggle password visibility",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        },
                        singleLine = true,
                        visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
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
                        text = when {
                            state.isLoading -> "Please wait..."
                            state.isSignUpMode -> "Create Account & Verify Email"
                            else -> "Sign In"
                        },
                        onClick = { viewModel.submitEmailPassword(onAuthenticated) },
                        enabled = !state.isLoading && state.emailInput.isNotBlank() && state.passwordInput.length >= 6,
                        cyanAccent = true,
                        modifier = Modifier.fillMaxWidth(),
                    )

                    Spacer(Modifier.height(6.dp))

                    TextButton(
                        onClick = viewModel::toggleAuthMode,
                        modifier = Modifier.align(Alignment.CenterHorizontally),
                    ) {
                        Text(
                            text = if (state.isSignUpMode) "Already have an account? Sign In"
                            else "New here? Create an account",
                            color = ElectricCyan,
                            style = MaterialTheme.typography.labelLarge,
                        )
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

            Spacer(Modifier.height(18.dp))

            Text(
                text = "Every viewer logs into their own Hotstar / JioHotstar account inside the room for legitimate playback.",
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
