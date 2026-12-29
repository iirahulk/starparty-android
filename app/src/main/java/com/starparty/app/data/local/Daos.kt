package com.starparty.app.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface UserDao {
    @Query("SELECT * FROM users WHERE isCurrentUser = 1 LIMIT 1")
    fun observeCurrentUser(): Flow<UserEntity?>

    @Query("SELECT * FROM users WHERE isCurrentUser = 1 LIMIT 1")
    suspend fun getCurrentUser(): UserEntity?

    @Query("SELECT * FROM users WHERE id = :userId LIMIT 1")
    suspend fun getUserById(userId: String): UserEntity?

    @Query("SELECT * FROM users WHERE isCurrentUser = 0 ORDER BY nickname ASC")
    fun observeOtherUsers(): Flow<List<UserEntity>>

    @Query("SELECT * FROM users WHERE isCurrentUser = 0 AND (handle LIKE '%' || :query || '%' OR nickname LIKE '%' || :query || '%') ORDER BY handle ASC")
    fun searchUsersByHandle(query: String): Flow<List<UserEntity>>

    @Query("SELECT * FROM users WHERE LOWER(handle) = LOWER(:handle) LIMIT 1")
    suspend fun getUserByHandle(handle: String): UserEntity?

    @Query("SELECT COUNT(*) FROM users WHERE isCurrentUser = 0")
    suspend fun countSeededUsers(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(user: UserEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAllIgnore(users: List<UserEntity>)
}

@Dao
interface WatchRoomDao {
    @Query("SELECT * FROM watch_rooms WHERE isClosed = 0 ORDER BY createdAtMs DESC")
    fun observeAllRooms(): Flow<List<WatchRoomEntity>>

    @Query("SELECT * FROM watch_rooms WHERE id = :roomId LIMIT 1")
    suspend fun getRoomById(roomId: String): WatchRoomEntity?

    @Query("SELECT * FROM watch_rooms WHERE isClosed = 0 AND emptySinceMs IS NOT NULL")
    suspend fun getEmptyOpenRooms(): List<WatchRoomEntity>

    @Query("SELECT * FROM room_members WHERE isActive = 1")
    fun observeAllMemberships(): Flow<List<RoomMemberEntity>>

    @Query(
        """
        SELECT u.* FROM users u
        INNER JOIN room_members m ON u.id = m.userId
        WHERE m.roomId = :roomId AND m.isActive = 1
        ORDER BY m.firstJoinedAtMs ASC
        """
    )
    fun observeRoomUsers(roomId: String): Flow<List<UserEntity>>

    @Query("SELECT * FROM room_members WHERE roomId = :roomId AND isActive = 1")
    fun observeMembersForRoom(roomId: String): Flow<List<RoomMemberEntity>>

    @Query("SELECT * FROM room_members WHERE roomId = :roomId AND isActive = 1 ORDER BY firstJoinedAtMs ASC")
    suspend fun getActiveMembersForRoom(roomId: String): List<RoomMemberEntity>

    @Query("SELECT * FROM room_members WHERE roomId = :roomId AND userId = :userId LIMIT 1")
    suspend fun getMember(roomId: String, userId: String): RoomMemberEntity?

    @Query("SELECT * FROM room_messages WHERE roomId = :roomId ORDER BY timestampMs ASC")
    fun observeMessages(roomId: String): Flow<List<RoomMessageEntity>>

    @Query("SELECT * FROM room_invites WHERE inviteeUserId = :userId AND status = 'PENDING' ORDER BY createdAtMs DESC")
    fun observePendingInvitesFor(userId: String): Flow<List<RoomInviteEntity>>

    @Query("SELECT * FROM room_invites WHERE id = :inviteId LIMIT 1")
    suspend fun getInviteById(inviteId: String): RoomInviteEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRoom(room: WatchRoomEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertRoomsIgnore(rooms: List<WatchRoomEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMember(member: RoomMemberEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertMembersIgnore(members: List<RoomMemberEntity>)

    @Query("UPDATE room_members SET isActive = 0, isMicOn = 0 WHERE roomId = :roomId AND userId = :userId")
    suspend fun markMemberInactive(roomId: String, userId: String)

    @Query("UPDATE room_members SET isActive = 0, isMicOn = 0 WHERE roomId = :roomId")
    suspend fun markAllMembersInactive(roomId: String)

    @Query("UPDATE watch_rooms SET isJoined = :joined WHERE id = :roomId")
    suspend fun updateJoined(roomId: String, joined: Boolean)

    @Query(
        """
        UPDATE watch_rooms
        SET hostId = :hostId,
            hostNickname = :hostNickname,
            hostHandle = :hostHandle
        WHERE id = :roomId
        """
    )
    suspend fun updateHost(roomId: String, hostId: String, hostNickname: String, hostHandle: String)

    @Query("UPDATE watch_rooms SET emptySinceMs = :emptySinceMs WHERE id = :roomId")
    suspend fun updateEmptySince(roomId: String, emptySinceMs: Long?)

    @Query(
        """
        UPDATE watch_rooms
        SET isClosed = 1,
            isJoined = 0,
            isPlaying = 0,
            emptySinceMs = NULL,
            hostId = '',
            hostNickname = 'Closed',
            hostHandle = 'closed'
        WHERE id = :roomId
        """
    )
    suspend fun closeRoom(roomId: String)

    @Query("UPDATE room_members SET isMicOn = :isMicOn WHERE roomId = :roomId AND userId = :userId AND isActive = 1")
    suspend fun updateMicState(roomId: String, userId: String, isMicOn: Boolean)

    @Query(
        """
        UPDATE watch_rooms
        SET isPlaying = :isPlaying,
            playbackPositionSeconds = :positionSeconds,
            playbackUpdatedAtMs = :updatedAtMs
        WHERE id = :roomId
        """
    )
    suspend fun updatePlayback(
        roomId: String,
        isPlaying: Boolean,
        positionSeconds: Int,
        updatedAtMs: Long,
    )

    @Query(
        """
        UPDATE watch_rooms
        SET hotstarUrl = :url,
            showTitle = :title,
            playbackPositionSeconds = 0,
            isPlaying = 1,
            playbackUpdatedAtMs = :updatedAtMs
        WHERE id = :roomId
        """
    )
    suspend fun updateHotstarLink(roomId: String, url: String, title: String, updatedAtMs: Long)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMessage(message: RoomMessageEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertMessagesIgnore(messages: List<RoomMessageEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertInvite(invite: RoomInviteEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertInvitesIgnore(invites: List<RoomInviteEntity>)

    @Query("UPDATE room_invites SET status = :status WHERE id = :inviteId")
    suspend fun updateInviteStatus(inviteId: String, status: String)

    @Query("UPDATE room_invites SET status = 'EXPIRED' WHERE roomId = :roomId AND status = 'PENDING'")
    suspend fun expirePendingInvitesForRoom(roomId: String)
}
