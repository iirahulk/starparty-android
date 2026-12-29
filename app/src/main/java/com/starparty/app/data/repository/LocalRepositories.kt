package com.starparty.app.data.repository

import com.starparty.app.core.common.EmailValidator
import com.starparty.app.core.common.HandleRules
import com.starparty.app.core.common.HotstarUrlParser
import com.starparty.app.core.common.RoomLifecycleRules
import com.starparty.app.data.local.RoomInviteEntity
import com.starparty.app.data.local.RoomMemberEntity
import com.starparty.app.data.local.RoomMessageEntity
import com.starparty.app.data.local.SeedData
import com.starparty.app.data.local.StarPartyDatabase
import com.starparty.app.data.local.UserEntity
import com.starparty.app.data.local.WatchRoomEntity
import com.starparty.app.domain.model.AppUser
import com.starparty.app.domain.model.RoomInvite
import com.starparty.app.domain.model.RoomMessage
import com.starparty.app.domain.model.VoiceParticipant
import com.starparty.app.domain.model.WatchRoom
import com.starparty.app.domain.repository.AuthRepository
import com.starparty.app.domain.repository.StarPartyRepository
import com.starparty.app.domain.repository.VoiceChatRepository
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import java.util.UUID

private fun UserEntity.toDomain(): AppUser = AppUser(
    id = id,
    email = email,
    authProvider = authProvider,
    isEmailVerified = isEmailVerified,
    nickname = nickname,
    handle = handle,
    handleLastChangedAtMs = handleLastChangedAtMs,
    accentHex = accentHex,
    isOnline = isOnline,
    isCurrentUser = isCurrentUser,
)

class LocalAuthRepository : AuthRepository {
    override suspend fun sendEmailVerificationCode(email: String): Result<String> {
        if (!EmailValidator.isValid(email)) {
            return Result.failure(IllegalArgumentException("Please enter a valid email address."))
        }
        delay(350)
        return Result.success("123456")
    }

    override suspend fun verifyEmailCode(email: String, code: String): Result<String> {
        delay(350)
        if (code.trim() != "123456") {
            return Result.failure(IllegalArgumentException("Invalid verification code. Demo code is 123456."))
        }
        return Result.success(email.trim().lowercase())
    }
}

class LocalVoiceChatRepository : VoiceChatRepository {
    override suspend fun joinVoiceChannel(roomId: String, userId: String) = Unit
    override suspend fun setMuted(roomId: String, userId: String, muted: Boolean) = Unit
    override suspend fun leaveVoiceChannel(roomId: String, userId: String) = Unit
}

class LocalStarPartyRepository(
    private val db: StarPartyDatabase,
) : StarPartyRepository {

    override fun observeCurrentUser(): Flow<AppUser?> =
        db.userDao().observeCurrentUser().map { it?.toDomain() }

    override fun observeAllRooms(): Flow<List<WatchRoom>> = combine(
        db.watchRoomDao().observeAllRooms(),
        db.watchRoomDao().observeAllMemberships(),
    ) { rooms, memberships ->
        val countMap = memberships.groupingBy { it.roomId }.eachCount()
        val micMap = memberships.filter { it.isMicOn }.groupingBy { it.roomId }.eachCount()
        rooms.map { r ->
            WatchRoom(
                id = r.id,
                name = r.name,
                hotstarUrl = r.hotstarUrl,
                showTitle = r.showTitle,
                isPrivate = r.isPrivate,
                hostId = r.hostId,
                hostNickname = r.hostNickname,
                hostHandle = r.hostHandle,
                memberCount = countMap[r.id] ?: 0,
                isPlaying = r.isPlaying,
                playbackPositionSeconds = r.playbackPositionSeconds,
                playbackUpdatedAtMs = r.playbackUpdatedAtMs,
                createdAtMs = r.createdAtMs,
                isJoined = r.isJoined,
                activeMicCount = micMap[r.id] ?: 0,
                originalHostId = r.originalHostId.ifBlank { r.hostId },
                emptySinceMs = r.emptySinceMs,
                isClosed = r.isClosed,
            )
        }
    }

    override fun observeRoomMessages(roomId: String): Flow<List<RoomMessage>> =
        db.watchRoomDao().observeMessages(roomId).map { list ->
            list.map {
                RoomMessage(
                    id = it.id,
                    roomId = it.roomId,
                    senderId = it.senderId,
                    senderNickname = it.senderNickname,
                    senderHandle = it.senderHandle,
                    senderAccentHex = it.senderAccentHex,
                    isHost = it.isHost,
                    text = it.text,
                    timestampMs = it.timestampMs,
                )
            }
        }

    override fun observeRoomVoiceParticipants(roomId: String): Flow<List<VoiceParticipant>> = combine(
        db.watchRoomDao().observeRoomUsers(roomId),
        db.watchRoomDao().observeMembersForRoom(roomId),
    ) { users, members ->
        val micStateMap = members.associateBy({ it.userId }, { it.isMicOn })
        users.map { u ->
            val micOn = micStateMap[u.id] ?: false
            VoiceParticipant(
                user = u.toDomain(),
                isMicOn = micOn,
                isSpeaking = micOn && u.isOnline,
            )
        }
    }

    override fun observePendingInvites(): Flow<List<RoomInvite>> =
        db.watchRoomDao().observePendingInvitesFor(SeedData.CURRENT_USER_ID).map { list ->
            list.map {
                RoomInvite(
                    id = it.id,
                    roomId = it.roomId,
                    roomName = it.roomName,
                    inviterNickname = it.inviterNickname,
                    inviterHandle = it.inviterHandle,
                    inviteeUserId = it.inviteeUserId,
                    status = it.status,
                    createdAtMs = it.createdAtMs,
                )
            }
        }

    override fun searchUsersByHandle(query: String): Flow<List<AppUser>> {
        val cleaned = query.trim().removePrefix("@").lowercase()
        val source = if (cleaned.isEmpty()) {
            db.userDao().observeOtherUsers()
        } else {
            db.userDao().searchUsersByHandle(cleaned)
        }
        return source.map { list -> list.map { it.toDomain() } }
    }

    override suspend fun ensureSeeded() {
        if (db.userDao().countSeededUsers() == 0) {
            val now = System.currentTimeMillis()
            db.userDao().insertAllIgnore(SeedData.users())
            db.watchRoomDao().insertRoomsIgnore(SeedData.rooms(now))
            db.watchRoomDao().insertMembersIgnore(SeedData.members(now))
            db.watchRoomDao().insertMessagesIgnore(SeedData.messages(now))
            db.watchRoomDao().insertInvitesIgnore(SeedData.invites(now))
        }
        closeExpiredEmptyRooms(System.currentTimeMillis())
    }

    override suspend fun signInWithEmail(email: String) {
        val existing = db.userDao().getCurrentUser()
        if (existing != null) {
            db.userDao().upsert(existing.copy(email = email.trim().lowercase(), isEmailVerified = true, authProvider = "EMAIL"))
            return
        }
        db.userDao().upsert(
            UserEntity(
                id = SeedData.CURRENT_USER_ID,
                email = email.trim().lowercase(),
                authProvider = "EMAIL",
                isEmailVerified = true,
                nickname = "",
                handle = "pending_${System.currentTimeMillis().toString().takeLast(6)}",
                handleLastChangedAtMs = null,
                accentHex = 0xFF00D2FF,
                isOnline = true,
                isCurrentUser = true,
            )
        )
    }

    override suspend fun signInWithGoogle(email: String, displayName: String) {
        val existing = db.userDao().getCurrentUser()
        if (existing != null) {
            db.userDao().upsert(
                existing.copy(
                    email = email.trim().lowercase(),
                    authProvider = "GOOGLE",
                    isEmailVerified = true,
                    nickname = existing.nickname.ifBlank { displayName },
                )
            )
            return
        }
        db.userDao().upsert(
            UserEntity(
                id = SeedData.CURRENT_USER_ID,
                email = email.trim().lowercase(),
                authProvider = "GOOGLE",
                isEmailVerified = true,
                nickname = displayName.ifBlank { email.substringBefore("@") },
                handle = "pending_${System.currentTimeMillis().toString().takeLast(6)}",
                handleLastChangedAtMs = null,
                accentHex = 0xFF1F80E0,
                isOnline = true,
                isCurrentUser = true,
            )
        )
    }

    override suspend fun isHandleAvailable(handle: String): Boolean {
        val normalized = HandleRules.normalize(handle)
        if (!HandleRules.isValidFormat(normalized)) return false
        val owner = db.userDao().getUserByHandle(normalized)
        return owner == null || owner.id == SeedData.CURRENT_USER_ID
    }

    override suspend fun completeOnboarding(nickname: String, handle: String): Result<Unit> {
        val cleanNick = nickname.trim()
        if (cleanNick.length < 2) {
            return Result.failure(IllegalArgumentException("Nickname must be at least 2 characters."))
        }
        val cleanHandle = HandleRules.normalize(handle)
        HandleRules.validationError(cleanHandle)?.let {
            return Result.failure(IllegalArgumentException(it))
        }
        if (!isHandleAvailable(cleanHandle)) {
            return Result.failure(IllegalArgumentException("@$cleanHandle is already taken. Try another unique handle."))
        }
        val current = db.userDao().getCurrentUser()
            ?: return Result.failure(IllegalStateException("Sign in first."))
        db.userDao().upsert(
            current.copy(
                nickname = cleanNick,
                handle = cleanHandle,
                handleLastChangedAtMs = System.currentTimeMillis(),
            )
        )
        return Result.success(Unit)
    }

    override suspend fun updateNickname(nickname: String): Result<Unit> {
        val cleanNick = nickname.trim()
        if (cleanNick.length < 2) {
            return Result.failure(IllegalArgumentException("Nickname must be at least 2 characters."))
        }
        val current = db.userDao().getCurrentUser()
            ?: return Result.failure(IllegalStateException("Not signed in."))
        db.userDao().upsert(current.copy(nickname = cleanNick))
        return Result.success(Unit)
    }

    override suspend fun updateHandle(newHandle: String): Result<Unit> {
        val current = db.userDao().getCurrentUser()
            ?: return Result.failure(IllegalStateException("Not signed in."))
        val cleanHandle = HandleRules.normalize(newHandle)
        if (cleanHandle == current.handle) {
            return Result.success(Unit)
        }
        HandleRules.validationError(cleanHandle)?.let {
            return Result.failure(IllegalArgumentException(it))
        }
        val now = System.currentTimeMillis()
        if (!HandleRules.canChangeHandle(current.handleLastChangedAtMs, now)) {
            val daysLeft = HandleRules.remainingCooldownDays(current.handleLastChangedAtMs, now)
            return Result.failure(
                IllegalStateException("You can change your @handle again in $daysLeft day(s) (15-day cooldown).")
            )
        }
        if (!isHandleAvailable(cleanHandle)) {
            return Result.failure(IllegalArgumentException("@$cleanHandle is already taken."))
        }
        db.userDao().upsert(current.copy(handle = cleanHandle, handleLastChangedAtMs = now))
        return Result.success(Unit)
    }

    override suspend fun createRoom(
        name: String,
        showTitle: String,
        hotstarUrl: String,
        isPrivate: Boolean,
    ): WatchRoom {
        val me = db.userDao().getCurrentUser()
        val now = System.currentTimeMillis()
        val id = "r_${UUID.randomUUID().toString().take(8)}"
        val safeUrl = HotstarUrlParser.normalizeUrl(hotstarUrl)
        val nick = me?.nickname?.ifBlank { "Host" } ?: "Host"
        val handle = me?.handle ?: "host"
        val entity = WatchRoomEntity(
            id = id,
            name = name.trim(),
            hotstarUrl = safeUrl,
            showTitle = showTitle.trim().ifBlank { "JioHotstar Watch Party" },
            isPrivate = isPrivate,
            hostId = SeedData.CURRENT_USER_ID,
            hostNickname = nick,
            hostHandle = handle,
            isPlaying = false,
            playbackPositionSeconds = 0,
            playbackUpdatedAtMs = now,
            createdAtMs = now,
            isJoined = true,
            originalHostId = SeedData.CURRENT_USER_ID,
            emptySinceMs = null,
            isClosed = false,
        )
        db.watchRoomDao().upsertRoom(entity)
        db.watchRoomDao().upsertMember(
            RoomMemberEntity(
                roomId = id,
                userId = SeedData.CURRENT_USER_ID,
                isMicOn = false,
                joinedAtMs = now,
                isActive = true,
                firstJoinedAtMs = now,
            )
        )
        db.watchRoomDao().insertMessage(
            RoomMessageEntity(
                id = "sm_${UUID.randomUUID()}",
                roomId = id,
                senderId = SeedData.CURRENT_USER_ID,
                senderNickname = nick,
                senderHandle = handle,
                senderAccentHex = me?.accentHex ?: 0xFF1F80E0,
                isHost = true,
                text = "Welcome to ${entity.name}! Sign into your own Hotstar account above, then tap Sync so we watch together. Empty rooms auto-close 4 min after the last viewer leaves.",
                timestampMs = now,
            )
        )
        return WatchRoom(
            id = id,
            name = entity.name,
            hotstarUrl = entity.hotstarUrl,
            showTitle = entity.showTitle,
            isPrivate = entity.isPrivate,
            hostId = entity.hostId,
            hostNickname = entity.hostNickname,
            hostHandle = entity.hostHandle,
            memberCount = 1,
            isPlaying = false,
            playbackPositionSeconds = 0,
            playbackUpdatedAtMs = now,
            createdAtMs = now,
            isJoined = true,
            activeMicCount = 0,
            originalHostId = SeedData.CURRENT_USER_ID,
            emptySinceMs = null,
            isClosed = false,
        )
    }

    override suspend fun joinRoom(roomId: String) {
        val now = System.currentTimeMillis()
        closeExpiredEmptyRooms(now)
        val room = db.watchRoomDao().getRoomById(roomId) ?: return
        if (room.isClosed) return

        val existing = db.watchRoomDao().getMember(roomId, SeedData.CURRENT_USER_ID)
        val priorityAt = existing?.firstJoinedAtMs ?: now
        val wasAlreadyActive = existing?.isActive == true
        db.watchRoomDao().upsertMember(
            RoomMemberEntity(
                roomId = roomId,
                userId = SeedData.CURRENT_USER_ID,
                isMicOn = existing?.isMicOn ?: false,
                joinedAtMs = now,
                isActive = true,
                firstJoinedAtMs = priorityAt,
            )
        )
        db.watchRoomDao().updateJoined(roomId, true)

        // Cancel empty-room 4-minute auto-close timer immediately when anyone joins/rejoins
        val hadTimer = room.emptySinceMs != null
        if (hadTimer) {
            db.watchRoomDao().updateEmptySince(roomId, null)
        }
        reconcileRoomHostAndTimer(
            roomId = roomId,
            nowMs = now,
            announceJoinUserId = if (!wasAlreadyActive) SeedData.CURRENT_USER_ID else null,
            wasRejoin = existing != null && !wasAlreadyActive,
            timerCancelled = hadTimer,
        )
    }

    override suspend fun leaveRoom(roomId: String) {
        val now = System.currentTimeMillis()
        val room = db.watchRoomDao().getRoomById(roomId) ?: return
        if (room.isClosed) return

        val existing = db.watchRoomDao().getMember(roomId, SeedData.CURRENT_USER_ID)
        if (existing?.isActive != true) {
            db.watchRoomDao().updateJoined(roomId, false)
            return
        }

        // Preserve firstJoinedAtMs so if this user (host or guest) rejoins later,
        // they automatically reclaim host ahead of later joiners.
        db.watchRoomDao().markMemberInactive(roomId, SeedData.CURRENT_USER_ID)
        db.watchRoomDao().updateJoined(roomId, false)

        reconcileRoomHostAndTimer(
            roomId = roomId,
            nowMs = now,
            announceLeaveUserId = SeedData.CURRENT_USER_ID,
        )
    }

    override suspend fun closeRoom(roomId: String): Result<Unit> {
        val room = db.watchRoomDao().getRoomById(roomId)
            ?: return Result.failure(IllegalArgumentException("Room not found."))
        if (room.isClosed) return Result.success(Unit)
        if (room.hostId != SeedData.CURRENT_USER_ID) {
            return Result.failure(IllegalStateException("Only the current host can close this room."))
        }
        val me = db.userDao().getCurrentUser()
        val now = System.currentTimeMillis()
        db.watchRoomDao().insertMessage(
            RoomMessageEntity(
                id = "sm_${UUID.randomUUID()}",
                roomId = roomId,
                senderId = SeedData.CURRENT_USER_ID,
                senderNickname = me?.nickname ?: "Host",
                senderHandle = me?.handle ?: "host",
                senderAccentHex = me?.accentHex ?: 0xFF1F80E0,
                isHost = true,
                text = "Room was closed by the host.",
                timestampMs = now,
            )
        )
        db.watchRoomDao().markAllMembersInactive(roomId)
        db.watchRoomDao().expirePendingInvitesForRoom(roomId)
        db.watchRoomDao().closeRoom(roomId)
        return Result.success(Unit)
    }

    override suspend fun closeExpiredEmptyRooms(nowMs: Long): List<String> {
        val emptyRooms = db.watchRoomDao().getEmptyOpenRooms()
        val closedIds = mutableListOf<String>()
        for (room in emptyRooms) {
            if (RoomLifecycleRules.shouldAutoClose(room.emptySinceMs, nowMs)) {
                val active = db.watchRoomDao().getActiveMembersForRoom(room.id)
                if (active.isEmpty()) {
                    db.watchRoomDao().expirePendingInvitesForRoom(room.id)
                    db.watchRoomDao().closeRoom(room.id)
                    closedIds += room.id
                } else {
                    // Safety net: clear stale timer if someone is actually inside
                    db.watchRoomDao().updateEmptySince(room.id, null)
                }
            }
        }
        return closedIds
    }

    private suspend fun reconcileRoomHostAndTimer(
        roomId: String,
        nowMs: Long,
        announceJoinUserId: String? = null,
        announceLeaveUserId: String? = null,
        wasRejoin: Boolean = false,
        timerCancelled: Boolean = false,
    ) {
        val room = db.watchRoomDao().getRoomById(roomId) ?: return
        if (room.isClosed) return

        val origHost = room.originalHostId.ifBlank { room.hostId }
        val activeMembers = db.watchRoomDao().getActiveMembersForRoom(roomId)

        if (activeMembers.isEmpty()) {
            // Everyone left -> clear active host (next joiner becomes host) & start 4-min auto-close timer
            db.watchRoomDao().updateHost(roomId, "", "Waiting for Host", "open")
            val startedAt = room.emptySinceMs ?: nowMs
            db.watchRoomDao().updateEmptySince(roomId, startedAt)
            val leaver = announceLeaveUserId?.let { db.userDao().getUserById(it) }
            if (leaver != null) {
                db.watchRoomDao().insertMessage(
                    RoomMessageEntity(
                        id = "sm_${UUID.randomUUID()}",
                        roomId = roomId,
                        senderId = leaver.id,
                        senderNickname = leaver.nickname.ifBlank { "Member" },
                        senderHandle = leaver.handle,
                        senderAccentHex = leaver.accentHex,
                        isHost = false,
                        text = "Everyone left. This room will auto-close in 4 minutes unless someone joins.",
                        timestampMs = nowMs,
                    )
                )
            }
            return
        }

        // At least one active member -> ensure auto-close timer is cleared
        if (room.emptySinceMs != null) {
            db.watchRoomDao().updateEmptySince(roomId, null)
        }

        val elected = RoomLifecycleRules.electActiveHost(
            activeMembers = activeMembers,
            userIdOf = { it.userId },
            firstJoinedAtOf = { it.firstJoinedAtMs },
            originalHostId = origHost,
        ) ?: return

        val newHostUser = db.userDao().getUserById(elected.userId)
        val newNick = newHostUser?.nickname?.ifBlank { "Host" } ?: "Host"
        val newHandle = newHostUser?.handle ?: "host"
        val hostChanged = room.hostId != elected.userId

        if (hostChanged || room.hostNickname != newNick || room.hostHandle != newHandle) {
            db.watchRoomDao().updateHost(roomId, elected.userId, newNick, newHandle)
        }

        val note = when {
            hostChanged && announceJoinUserId == elected.userId && wasRejoin ->
                "👑 $newNick (@$newHandle) rejoined and regained Host!"
            hostChanged && announceJoinUserId == elected.userId && timerCancelled ->
                "👑 $newNick (@$newHandle) joined and became Host (auto-close canceled)."
            hostChanged && announceJoinUserId == elected.userId ->
                "👑 $newNick (@$newHandle) joined and became Host."
            hostChanged && announceLeaveUserId != null ->
                "👑 Host left — $newNick (@$newHandle) is now Host."
            timerCancelled ->
                "⏱ Auto-close timer canceled because someone rejoined."
            else -> null
        }

        if (note != null && newHostUser != null) {
            db.watchRoomDao().insertMessage(
                RoomMessageEntity(
                    id = "sm_${UUID.randomUUID()}",
                    roomId = roomId,
                    senderId = newHostUser.id,
                    senderNickname = newNick,
                    senderHandle = newHandle,
                    senderAccentHex = newHostUser.accentHex,
                    isHost = true,
                    text = note,
                    timestampMs = nowMs,
                )
            )
        }
    }

    override suspend fun inviteUserByHandle(roomId: String, handle: String): Result<String> {
        val clean = HandleRules.normalize(handle)
        val target = db.userDao().getUserByHandle(clean)
            ?: return Result.failure(IllegalArgumentException("No user found with @$clean."))
        val room = db.watchRoomDao().getRoomById(roomId)
            ?: return Result.failure(IllegalArgumentException("Room not found."))
        if (room.isClosed) {
            return Result.failure(IllegalStateException("This room has already been closed."))
        }
        val me = db.userDao().getCurrentUser()
        val now = System.currentTimeMillis()
        db.watchRoomDao().insertInvite(
            RoomInviteEntity(
                id = "inv_${UUID.randomUUID().toString().take(8)}",
                roomId = roomId,
                roomName = room.name,
                inviterNickname = me?.nickname ?: "Host",
                inviterHandle = me?.handle ?: "host",
                inviteeUserId = target.id,
                status = "PENDING",
                createdAtMs = now,
            )
        )
        // Also add as invited member preview message in room chat
        db.watchRoomDao().insertMessage(
            RoomMessageEntity(
                id = "sm_${UUID.randomUUID()}",
                roomId = roomId,
                senderId = SeedData.CURRENT_USER_ID,
                senderNickname = me?.nickname ?: "Host",
                senderHandle = me?.handle ?: "host",
                senderAccentHex = me?.accentHex ?: 0xFF1F80E0,
                isHost = room.hostId == SeedData.CURRENT_USER_ID,
                text = "📩 Invited ${target.nickname} (@${target.handle}) to this Watch Party!",
                timestampMs = now,
            )
        )
        return Result.success("Invite sent to ${target.nickname} (@${target.handle})!")
    }

    override suspend fun respondToInvite(inviteId: String, accept: Boolean): String? {
        val invite = db.watchRoomDao().getInviteById(inviteId)
        db.watchRoomDao().updateInviteStatus(inviteId, if (accept) "ACCEPTED" else "DECLINED")
        if (!accept || invite == null) return null
        val room = db.watchRoomDao().getRoomById(invite.roomId) ?: return null
        if (room.isClosed) return null
        return invite.roomId
    }

    override suspend fun sendRoomMessage(roomId: String, text: String) {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return
        val me = db.userDao().getCurrentUser()
        val room = db.watchRoomDao().getRoomById(roomId) ?: return
        if (room.isClosed) return
        val now = System.currentTimeMillis()
        val existing = db.watchRoomDao().getMember(roomId, SeedData.CURRENT_USER_ID)
        db.watchRoomDao().upsertMember(
            RoomMemberEntity(
                roomId = roomId,
                userId = SeedData.CURRENT_USER_ID,
                isMicOn = existing?.isMicOn ?: false,
                joinedAtMs = now,
                isActive = true,
                firstJoinedAtMs = existing?.firstJoinedAtMs ?: now,
            )
        )
        db.watchRoomDao().updateJoined(roomId, true)
        if (room.emptySinceMs != null) {
            db.watchRoomDao().updateEmptySince(roomId, null)
            reconcileRoomHostAndTimer(roomId = roomId, nowMs = now, timerCancelled = true)
        }
        val latestRoom = db.watchRoomDao().getRoomById(roomId)
        db.watchRoomDao().insertMessage(
            RoomMessageEntity(
                id = "sm_${UUID.randomUUID()}",
                roomId = roomId,
                senderId = SeedData.CURRENT_USER_ID,
                senderNickname = me?.nickname?.ifBlank { "You" } ?: "You",
                senderHandle = me?.handle ?: "you",
                senderAccentHex = me?.accentHex ?: 0xFF1F80E0,
                isHost = latestRoom?.hostId == SeedData.CURRENT_USER_ID,
                text = trimmed,
                timestampMs = now,
            )
        )
    }

    override suspend fun setMicState(roomId: String, isMicOn: Boolean) {
        db.watchRoomDao().updateMicState(roomId, SeedData.CURRENT_USER_ID, isMicOn)
    }

    override suspend fun updateRoomPlayback(roomId: String, isPlaying: Boolean, positionSeconds: Int) {
        db.watchRoomDao().updatePlayback(
            roomId = roomId,
            isPlaying = isPlaying,
            positionSeconds = positionSeconds.coerceAtLeast(0),
            updatedAtMs = System.currentTimeMillis(),
        )
    }

    override suspend fun updateRoomHotstarUrl(roomId: String, url: String, showTitle: String) {
        db.watchRoomDao().updateHotstarLink(
            roomId = roomId,
            url = HotstarUrlParser.normalizeUrl(url),
            title = showTitle.trim().ifBlank { "JioHotstar Watch Party" },
            updatedAtMs = System.currentTimeMillis(),
        )
    }

    override suspend fun signOut() {
        val current = db.userDao().getCurrentUser() ?: return
        db.userDao().upsert(current.copy(isCurrentUser = false, isOnline = false))
    }
}
