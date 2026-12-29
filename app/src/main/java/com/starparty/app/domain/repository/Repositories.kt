package com.starparty.app.domain.repository

import com.starparty.app.domain.model.AppUser
import com.starparty.app.domain.model.RoomInvite
import com.starparty.app.domain.model.RoomMessage
import com.starparty.app.domain.model.VoiceParticipant
import com.starparty.app.domain.model.WatchRoom
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow

/**
 * Auth abstraction backed by Firebase Auth (Google Sign-In + Email/Password verification).
 */
interface AuthRepository {
    suspend fun sendEmailVerificationCode(email: String): Result<String>
    suspend fun verifyEmailCode(email: String, code: String): Result<String>
    suspend fun signInWithEmailPassword(email: String, password: String): Result<Pair<String, Boolean>> =
        Result.failure(UnsupportedOperationException("Email/password sign-in requires Firebase Auth."))
    suspend fun createAccountWithEmailPassword(email: String, password: String): Result<String> =
        Result.failure(UnsupportedOperationException("Account creation requires Firebase Auth."))
    suspend fun signInWithGoogleIdToken(idToken: String): Result<Pair<String, String>> =
        Result.failure(UnsupportedOperationException("Google Sign-In requires Firebase Auth."))
    suspend fun sendVerificationEmail(): Result<Unit> = Result.success(Unit)
    suspend fun refreshEmailVerified(): Boolean = true
    fun currentUid(): String? = null
}

/**
 * Multi-device voice room abstraction backed by LiveKit Android SDK.
 */
interface VoiceChatRepository {
    val activeSpeakerIds: Flow<Set<String>>
        get() = MutableStateFlow(emptySet())
    val voiceStatusMessage: Flow<String?>
        get() = MutableStateFlow(null)

    suspend fun joinVoiceChannel(roomId: String, userId: String)
    suspend fun setMuted(roomId: String, userId: String, muted: Boolean)
    suspend fun leaveVoiceChannel(roomId: String, userId: String)
}

interface StarPartyRepository {
    fun observeCurrentUser(): Flow<AppUser?>
    fun observeAllRooms(): Flow<List<WatchRoom>>
    fun observeRoomMessages(roomId: String): Flow<List<RoomMessage>>
    fun observeRoomVoiceParticipants(roomId: String): Flow<List<VoiceParticipant>>
    fun observePendingInvites(): Flow<List<RoomInvite>>
    fun searchUsersByHandle(query: String): Flow<List<AppUser>>

    suspend fun ensureSeeded()
    suspend fun signInWithEmail(email: String)
    suspend fun signInWithGoogle(email: String, displayName: String)
    suspend fun syncSignedInUser(
        email: String,
        displayName: String,
        authProvider: String,
        isEmailVerified: Boolean,
    ) {
        if (authProvider == "GOOGLE") signInWithGoogle(email, displayName)
        else signInWithEmail(email)
    }

    suspend fun completeOnboarding(nickname: String, handle: String): Result<Unit>
    suspend fun updateNickname(nickname: String): Result<Unit>
    suspend fun updateHandle(newHandle: String): Result<Unit>
    suspend fun isHandleAvailable(handle: String): Boolean

    suspend fun createRoom(
        name: String,
        showTitle: String,
        hotstarUrl: String,
        isPrivate: Boolean,
    ): WatchRoom
    suspend fun joinRoom(roomId: String)
    suspend fun leaveRoom(roomId: String)
    suspend fun closeRoom(roomId: String): Result<Unit>
    suspend fun closeExpiredEmptyRooms(nowMs: Long = System.currentTimeMillis()): List<String>
    suspend fun inviteUserByHandle(roomId: String, handle: String): Result<String>
    suspend fun respondToInvite(inviteId: String, accept: Boolean): String?
    suspend fun sendRoomMessage(roomId: String, text: String)
    suspend fun setMicState(roomId: String, isMicOn: Boolean)
    suspend fun updateRoomPlayback(roomId: String, isPlaying: Boolean, positionSeconds: Int)
    suspend fun updateRoomHotstarUrl(roomId: String, url: String, showTitle: String)
    suspend fun signOut()
}
