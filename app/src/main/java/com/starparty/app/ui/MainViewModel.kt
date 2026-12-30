package com.starparty.app.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.starparty.app.domain.model.AppThemeMode
import com.starparty.app.domain.model.AppUser
import com.starparty.app.domain.model.RoomInvite
import com.starparty.app.domain.model.RoomMessage
import com.starparty.app.domain.model.VoiceParticipant
import com.starparty.app.domain.model.WatchRoom
import com.starparty.app.domain.repository.AuthRepository
import com.starparty.app.domain.repository.StarPartyRepository
import com.starparty.app.domain.repository.VoiceChatRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class AuthUiState(
    val emailInput: String = "",
    val passwordInput: String = "",
    val isSignUpMode: Boolean = false,
    val verificationEmailSent: Boolean = false,
    val isLoading: Boolean = false,
    val error: String? = null,
)

class MainViewModel(
    private val repository: StarPartyRepository,
    private val authRepository: AuthRepository,
    private val voiceRepository: VoiceChatRepository,
) : ViewModel() {

    val currentUser: StateFlow<AppUser?> = repository.observeCurrentUser()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val rooms: StateFlow<List<WatchRoom>> = repository.observeAllRooms()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val pendingInvites: StateFlow<List<RoomInvite>> = repository.observePendingInvites()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val voiceStatusMessage: StateFlow<String?> = voiceRepository.voiceStatusMessage
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val activeSpeakerIds: StateFlow<Set<String>> = voiceRepository.activeSpeakerIds
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptySet())

    private val _authState = MutableStateFlow(AuthUiState())
    val authState: StateFlow<AuthUiState> = _authState.asStateFlow()

    private val _themeMode = MutableStateFlow(AppThemeMode.DARK)
    val themeMode: StateFlow<AppThemeMode> = _themeMode.asStateFlow()

    private val _isReady = MutableStateFlow(false)
    val isReady: StateFlow<Boolean> = _isReady.asStateFlow()

    private val _nowMs = MutableStateFlow(System.currentTimeMillis())
    val nowMs: StateFlow<Long> = _nowMs.asStateFlow()

    private val _toast = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val toast = _toast.asSharedFlow()

    init {
        viewModelScope.launch {
            repository.ensureSeeded()
            _isReady.value = true
            while (true) {
                val now = System.currentTimeMillis()
                _nowMs.value = now
                val closed = repository.closeExpiredEmptyRooms(now)
                if (closed.isNotEmpty()) {
                    _toast.tryEmit(
                        if (closed.size == 1) "An empty room auto-closed after 4 minutes."
                        else "${closed.size} empty rooms auto-closed after 4 minutes."
                    )
                }
                kotlinx.coroutines.delay(1_000L)
            }
        }
    }

    private fun currentUid(): String = authRepository.currentUid() ?: currentUser.value?.id.orEmpty()

    fun observeRoomMessages(roomId: String): Flow<List<RoomMessage>> =
        repository.observeRoomMessages(roomId)

    fun observeRoomVoiceParticipants(roomId: String): Flow<List<VoiceParticipant>> =
        repository.observeRoomVoiceParticipants(roomId)

    fun searchUsersByHandle(query: String): Flow<List<AppUser>> =
        repository.searchUsersByHandle(query)

    fun toggleTheme() {
        _themeMode.value = if (_themeMode.value == AppThemeMode.DARK) AppThemeMode.LIGHT else AppThemeMode.DARK
    }

    fun onEmailChanged(email: String) {
        _authState.update { it.copy(emailInput = email, error = null) }
    }

    fun onPasswordChanged(password: String) {
        _authState.update { it.copy(passwordInput = password, error = null) }
    }

    fun toggleAuthMode() {
        _authState.update { it.copy(isSignUpMode = !it.isSignUpMode, error = null) }
    }

    fun submitEmailPassword(onSuccess: () -> Unit) {
        val st = _authState.value
        val email = st.emailInput.trim()
        val password = st.passwordInput
        viewModelScope.launch {
            _authState.update { it.copy(isLoading = true, error = null) }
            if (st.isSignUpMode) {
                authRepository.createAccountWithEmailPassword(email, password)
                    .onSuccess { createdEmail ->
                        repository.syncSignedInUser(
                            email = createdEmail,
                            displayName = createdEmail.substringBefore("@"),
                            authProvider = "EMAIL",
                            isEmailVerified = false,
                        )
                        _authState.update { it.copy(isLoading = false, verificationEmailSent = true) }
                        _toast.tryEmit("Account created! Check your inbox to verify your email.")
                        onSuccess()
                    }
                    .onFailure { err ->
                        _authState.update { it.copy(isLoading = false, error = err.message) }
                    }
            } else {
                authRepository.signInWithEmailPassword(email, password)
                    .onSuccess { (signedEmail, verified) ->
                        repository.syncSignedInUser(
                            email = signedEmail,
                            displayName = signedEmail.substringBefore("@"),
                            authProvider = "EMAIL",
                            isEmailVerified = verified,
                        )
                        _authState.update { it.copy(isLoading = false) }
                        onSuccess()
                    }
                    .onFailure { err ->
                        _authState.update { it.copy(isLoading = false, error = err.message) }
                    }
            }
        }
    }

    fun signInWithGoogleIdToken(idToken: String, onSuccess: () -> Unit) {
        viewModelScope.launch {
            _authState.update { it.copy(isLoading = true, error = null) }
            authRepository.signInWithGoogleIdToken(idToken)
                .onSuccess { (email, displayName) ->
                    repository.syncSignedInUser(
                        email = email,
                        displayName = displayName,
                        authProvider = "GOOGLE",
                        isEmailVerified = true,
                    )
                    _authState.update { it.copy(isLoading = false) }
                    _toast.tryEmit("Signed in with Google ($email)")
                    onSuccess()
                }
                .onFailure { err ->
                    _authState.update { it.copy(isLoading = false, error = err.message ?: "Google Sign-In failed.") }
                }
        }
    }

    fun setAuthError(message: String) {
        _authState.update { it.copy(isLoading = false, error = message) }
    }

    fun resendVerificationEmail() {
        viewModelScope.launch {
            authRepository.sendVerificationEmail()
                .onSuccess { _toast.tryEmit("Verification email sent!") }
                .onFailure { err -> _toast.tryEmit(err.message ?: "Could not send email.") }
        }
    }

    fun completeOnboarding(nickname: String, handle: String, onResult: (String?) -> Unit) {
        viewModelScope.launch {
            repository.completeOnboarding(nickname, handle)
                .onSuccess {
                    _toast.tryEmit("Welcome, $nickname!")
                    onResult(null)
                }
                .onFailure { err -> onResult(err.message) }
        }
    }

    fun updateNickname(nickname: String, onResult: (String?) -> Unit) {
        viewModelScope.launch {
            repository.updateNickname(nickname)
                .onSuccess {
                    _toast.tryEmit("Nickname updated!")
                    onResult(null)
                }
                .onFailure { err -> onResult(err.message) }
        }
    }

    fun updateHandle(newHandle: String, onResult: (String?) -> Unit) {
        viewModelScope.launch {
            repository.updateHandle(newHandle)
                .onSuccess {
                    _toast.tryEmit("Handle updated! Next change in 15 days.")
                    onResult(null)
                }
                .onFailure { err -> onResult(err.message) }
        }
    }

    fun createRoom(
        name: String,
        showTitle: String,
        hotstarUrl: String,
        isPrivate: Boolean,
        onCreated: (String) -> Unit,
    ) {
        viewModelScope.launch {
            runCatching {
                repository.createRoom(name, showTitle, hotstarUrl, isPrivate)
            }.onSuccess { room ->
                val kind = if (isPrivate) "Private" else "Public"
                _toast.tryEmit("$kind room '${room.name}' created!")
                voiceRepository.joinVoiceChannel(room.id, currentUid())
                onCreated(room.id)
            }.onFailure { err ->
                _toast.tryEmit(err.message ?: "Failed to create room.")
            }
        }
    }

    fun joinRoom(roomId: String) {
        viewModelScope.launch {
            repository.joinRoom(roomId)
            voiceRepository.joinVoiceChannel(roomId, currentUid())
        }
    }

    fun leaveRoom(roomId: String, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            val wasOnlyMember = rooms.value.find { it.id == roomId }?.memberCount ?: 0 <= 1
            voiceRepository.leaveVoiceChannel(roomId, currentUid())
            repository.leaveRoom(roomId)
            _toast.tryEmit(
                if (wasOnlyMember) "Left room — closes in 4 min if nobody joins"
                else "Left Watch Party"
            )
            onDone()
        }
    }

    fun closeRoom(roomId: String, onClosed: () -> Unit) {
        viewModelScope.launch {
            voiceRepository.leaveVoiceChannel(roomId, currentUid())
            repository.closeRoom(roomId)
                .onSuccess {
                    _toast.tryEmit("Room closed by Host.")
                    onClosed()
                }
                .onFailure { err ->
                    _toast.tryEmit(err.message ?: "Only the current host can close this room.")
                }
        }
    }

    fun inviteByHandle(roomId: String, handle: String, onResult: (String?) -> Unit) {
        viewModelScope.launch {
            repository.inviteUserByHandle(roomId, handle)
                .onSuccess { msg ->
                    _toast.tryEmit(msg)
                    onResult(null)
                }
                .onFailure { err -> onResult(err.message) }
        }
    }

    fun respondToInvite(invite: RoomInvite, accept: Boolean, onJoined: (String) -> Unit) {
        viewModelScope.launch {
            val targetRoomId = repository.respondToInvite(invite.id, accept)
            if (accept && targetRoomId != null) {
                voiceRepository.joinVoiceChannel(targetRoomId, currentUid())
                _toast.tryEmit("Joined ${invite.roomName}!")
                onJoined(targetRoomId)
            } else if (accept) {
                _toast.tryEmit("That room has already been closed.")
            } else {
                _toast.tryEmit("Invite declined")
            }
        }
    }

    fun sendRoomMessage(roomId: String, text: String) {
        viewModelScope.launch { repository.sendRoomMessage(roomId, text) }
    }

    fun setMicState(roomId: String, isMicOn: Boolean) {
        viewModelScope.launch {
            repository.setMicState(roomId, isMicOn)
            voiceRepository.setMuted(roomId, currentUid(), !isMicOn)
        }
    }

    fun updateRoomPlayback(roomId: String, isPlaying: Boolean, positionSeconds: Int) {
        viewModelScope.launch {
            repository.updateRoomPlayback(roomId, isPlaying, positionSeconds)
        }
    }

    fun updateRoomHotstarUrl(roomId: String, url: String, showTitle: String) {
        viewModelScope.launch {
            repository.updateRoomHotstarUrl(roomId, url, showTitle)
            _toast.tryEmit("Hotstar link updated for room!")
        }
    }

    fun signOut(onDone: () -> Unit) {
        viewModelScope.launch {
            repository.signOut()
            _authState.value = AuthUiState()
            onDone()
        }
    }

    class Factory(
        private val repository: StarPartyRepository,
        private val authRepository: AuthRepository,
        private val voiceRepository: VoiceChatRepository,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            MainViewModel(repository, authRepository, voiceRepository) as T
    }
}
