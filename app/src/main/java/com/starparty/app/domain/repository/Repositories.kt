package com.starparty.app.domain.repository

import com.starparty.app.domain.model.AppUser
import com.starparty.app.domain.model.RoomInvite
import com.starparty.app.domain.model.RoomMessage
import com.starparty.app.domain.model.VoiceParticipant
import com.starparty.app.domain.model.WatchRoom
import kotlinx.coroutines.flow.Flow

/**
 * Auth abstraction ready for Firebase Auth + Google Sign-In OAuth.
 */
interface AuthRepository {
    suspend fun sendEmailVerificationCode(email: String): Result<String>
    suspend fun verifyEmailCode(email: String, code: String): Result<String>
}

/**
 * Multi-device voice room abstraction ready for WebRTC / LiveKit / Agora.
 */
interface VoiceChatRepository {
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
