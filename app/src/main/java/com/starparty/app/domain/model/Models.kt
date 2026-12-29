package com.starparty.app.domain.model

data class AppUser(
    val id: String,
    val email: String,
    val authProvider: String, // "EMAIL" | "GOOGLE"
    val isEmailVerified: Boolean,
    val nickname: String,
    val handle: String, // Unique lowercase without '@'
    val handleLastChangedAtMs: Long? = null,
    val accentHex: Long = 0xFF1F80E0,
    val isOnline: Boolean = false,
    val isCurrentUser: Boolean = false,
)

data class WatchRoom(
    val id: String,
    val name: String,
    val hotstarUrl: String,
    val showTitle: String,
    val isPrivate: Boolean,
    val hostId: String,
    val hostNickname: String,
    val hostHandle: String,
    val memberCount: Int,
    val isPlaying: Boolean,
    val playbackPositionSeconds: Int,
    val playbackUpdatedAtMs: Long,
    val createdAtMs: Long,
    val isJoined: Boolean = false,
    val activeMicCount: Int = 0,
    val originalHostId: String = hostId,
    val emptySinceMs: Long? = null,
    val isClosed: Boolean = false,
)

data class RoomInvite(
    val id: String,
    val roomId: String,
    val roomName: String,
    val inviterNickname: String,
    val inviterHandle: String,
    val inviteeUserId: String,
    val status: String, // "PENDING" | "ACCEPTED" | "DECLINED"
    val createdAtMs: Long,
)

data class RoomMessage(
    val id: String,
    val roomId: String,
    val senderId: String,
    val senderNickname: String,
    val senderHandle: String,
    val senderAccentHex: Long,
    val isHost: Boolean,
    val text: String,
    val timestampMs: Long,
)

data class VoiceParticipant(
    val user: AppUser,
    val isMicOn: Boolean,
    val isSpeaking: Boolean,
)

enum class AppThemeMode { DARK, LIGHT }
