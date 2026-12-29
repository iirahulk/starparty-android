package com.starparty.app.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "users",
    indices = [Index(value = ["handle"], unique = true)],
)
data class UserEntity(
    @PrimaryKey val id: String,
    val email: String,
    val authProvider: String,
    val isEmailVerified: Boolean,
    val nickname: String,
    val handle: String,
    val handleLastChangedAtMs: Long?,
    val accentHex: Long,
    val isOnline: Boolean,
    val isCurrentUser: Boolean,
)

@Entity(
    tableName = "watch_rooms",
    indices = [Index("isPrivate"), Index("createdAtMs")],
)
data class WatchRoomEntity(
    @PrimaryKey val id: String,
    val name: String,
    val hotstarUrl: String,
    val showTitle: String,
    val isPrivate: Boolean,
    val hostId: String,
    val hostNickname: String,
    val hostHandle: String,
    val isPlaying: Boolean,
    val playbackPositionSeconds: Int,
    val playbackUpdatedAtMs: Long,
    val createdAtMs: Long,
    val isJoined: Boolean,
    val originalHostId: String = hostId,
    val emptySinceMs: Long? = null,
    val isClosed: Boolean = false,
)

@Entity(
    tableName = "room_members",
    primaryKeys = ["roomId", "userId"],
    indices = [Index("roomId"), Index("userId")],
)
data class RoomMemberEntity(
    val roomId: String,
    val userId: String,
    val isMicOn: Boolean = false,
    val joinedAtMs: Long,
    val isActive: Boolean = true,
    val firstJoinedAtMs: Long = joinedAtMs,
)

@Entity(
    tableName = "room_invites",
    indices = [Index("inviteeUserId"), Index("roomId")],
)
data class RoomInviteEntity(
    @PrimaryKey val id: String,
    val roomId: String,
    val roomName: String,
    val inviterNickname: String,
    val inviterHandle: String,
    val inviteeUserId: String,
    val status: String,
    val createdAtMs: Long,
)

@Entity(
    tableName = "room_messages",
    indices = [Index("roomId"), Index("timestampMs")],
)
data class RoomMessageEntity(
    @PrimaryKey val id: String,
    val roomId: String,
    val senderId: String,
    val senderNickname: String,
    val senderHandle: String,
    val senderAccentHex: Long,
    val isHost: Boolean,
    val text: String,
    val timestampMs: Long,
)
