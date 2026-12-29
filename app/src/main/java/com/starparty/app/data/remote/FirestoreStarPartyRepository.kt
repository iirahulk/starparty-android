package com.starparty.app.data.remote

import com.google.firebase.FirebaseApp
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.Query
import com.starparty.app.BuildConfig
import com.starparty.app.core.common.HandleRules
import com.starparty.app.core.common.HotstarUrlParser
import com.starparty.app.core.common.RoomLifecycleRules
import com.starparty.app.domain.model.AppUser
import com.starparty.app.domain.model.RoomInvite
import com.starparty.app.domain.model.RoomMessage
import com.starparty.app.domain.model.VoiceParticipant
import com.starparty.app.domain.model.WatchRoom
import com.starparty.app.domain.repository.StarPartyRepository
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.tasks.await
import java.util.UUID

/**
 * Multi-device Cloud Firestore adapter connected to named Enterprise DB `starparty-db`.
 * Every write conforms strictly to the audited & deployed `firestore.rules`:
 *  - PII separation (`users_public` vs owner-only `users_private`)
 *  - Atomic `@handle` uniqueness + 15-day cooldown (`handles/{handle}`)
 *  - Server-timestamped `memberHistory`, `emptySince`, `playbackUpdatedAt`, and chat `createdAt`
 *  - Dynamic host transfer & creator-first reclaim via `RoomLifecycleRules.electActiveHost`
 *  - Deterministic invite IDs (`roomId_inviteeUid`) coupled atomically to `invitedUserIds`
 */
@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
class FirestoreStarPartyRepository(
    private val auth: FirebaseAuth = FirebaseAuth.getInstance(),
    private val activeSpeakerIdsFlow: Flow<Set<String>> = MutableStateFlow(emptySet()),
) : StarPartyRepository {

    private val db: FirebaseFirestore by lazy {
        FirebaseFirestore.getInstance(FirebaseApp.getInstance(), BuildConfig.FIRESTORE_DATABASE_ID)
    }

    private val authUidFlow: Flow<String?> = callbackFlow {
        val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
            trySend(firebaseAuth.currentUser?.uid)
        }
        auth.addAuthStateListener(listener)
        trySend(auth.currentUser?.uid)
        awaitClose { auth.removeAuthStateListener(listener) }
    }

    private fun DocumentSnapshot.toTimestampMs(field: String): Long? =
        (get(field) as? Timestamp)?.toDate()?.time
            ?: (get(field) as? Number)?.toLong()

    private fun DocumentSnapshot.toPublicUser(myUid: String?): AppUser? {
        val uid = getString("uid") ?: id
        val nick = getString("nickname").orEmpty()
        val handle = getString("handle").orEmpty()
        if (handle.isBlank()) return null
        return AppUser(
            id = uid,
            email = "",
            authProvider = "GOOGLE",
            isEmailVerified = true,
            nickname = nick,
            handle = handle,
            handleLastChangedAtMs = toTimestampMs("handleLastChangedAt"),
            accentHex = (getLong("accentHex") ?: 0xFF1F80E0L).coerceIn(0L, 0xFFFFFFFFL),
            isOnline = getBoolean("isOnline") ?: false,
            isCurrentUser = uid == myUid,
        )
    }

    private fun DocumentSnapshot.toWatchRoom(myUid: String?): WatchRoom? {
        if (getBoolean("isClosed") == true) return null
        val members = (get("memberIds") as? List<*>)?.filterIsInstance<String>().orEmpty()
        val mics = (get("activeMicIds") as? List<*>)?.filterIsInstance<String>().orEmpty()
        val hostId = getString("hostId").orEmpty()
        return WatchRoom(
            id = id,
            name = getString("name").orEmpty(),
            hotstarUrl = getString("hotstarUrl") ?: HotstarUrlParser.DEFAULT_HOTSTAR_HOME,
            showTitle = getString("showTitle") ?: "Hotstar Watch Party",
            isPrivate = getBoolean("isPrivate") ?: false,
            hostId = hostId,
            hostNickname = getString("hostNickname") ?: "Waiting for Host",
            hostHandle = getString("hostHandle") ?: "open",
            memberCount = members.size,
            isPlaying = getBoolean("isPlaying") ?: false,
            playbackPositionSeconds = (getLong("playbackPositionSeconds") ?: 0L).toInt(),
            playbackUpdatedAtMs = toTimestampMs("playbackUpdatedAt") ?: 0L,
            createdAtMs = toTimestampMs("createdAt") ?: 0L,
            isJoined = myUid != null && myUid in members,
            activeMicCount = mics.size,
            originalHostId = getString("originalHostId") ?: hostId,
            emptySinceMs = toTimestampMs("emptySince"),
            isClosed = false,
        )
    }

    private fun DocumentSnapshot.toInvite(): RoomInvite = RoomInvite(
        id = id,
        roomId = getString("roomId").orEmpty(),
        roomName = getString("roomName").orEmpty(),
        inviterNickname = getString("inviterNickname").orEmpty(),
        inviterHandle = getString("inviterHandle").orEmpty(),
        inviteeUserId = getString("inviteeUserId").orEmpty(),
        status = getString("status") ?: "PENDING",
        createdAtMs = toTimestampMs("createdAt") ?: 0L,
    )

    override fun observeCurrentUser(): Flow<AppUser?> = authUidFlow.flatMapLatest { uid ->
        if (uid == null) return@flatMapLatest flowOf(null)
        callbackFlow {
            var latestPublic: DocumentSnapshot? = null
            var latestPrivate: DocumentSnapshot? = null
            fun emitMerged() {
                val fbUser = auth.currentUser
                if (fbUser == null) {
                    trySend(null)
                    return
                }
                val pub = latestPublic
                val priv = latestPrivate
                if (pub == null || !pub.exists()) {
                    // Signed into Firebase Auth, waiting for nickname + @handle onboarding
                    trySend(
                        AppUser(
                            id = uid,
                            email = priv?.getString("email") ?: fbUser.email.orEmpty(),
                            authProvider = priv?.getString("authProvider") ?: "GOOGLE",
                            isEmailVerified = fbUser.isEmailVerified,
                            nickname = fbUser.displayName.orEmpty(),
                            handle = "pending_$uid",
                            handleLastChangedAtMs = null,
                            accentHex = 0xFF1F80E0L,
                            isOnline = true,
                            isCurrentUser = true,
                        )
                    )
                    return
                }
                trySend(
                    AppUser(
                        id = uid,
                        email = priv?.getString("email") ?: fbUser.email.orEmpty(),
                        authProvider = priv?.getString("authProvider") ?: "GOOGLE",
                        isEmailVerified = fbUser.isEmailVerified,
                        nickname = pub.getString("nickname").orEmpty(),
                        handle = pub.getString("handle").orEmpty(),
                        handleLastChangedAtMs = pub.toTimestampMs("handleLastChangedAt"),
                        accentHex = (pub.getLong("accentHex") ?: 0xFF1F80E0L).coerceIn(0L, 0xFFFFFFFFL),
                        isOnline = true,
                        isCurrentUser = true,
                    )
                )
            }

            val regPub = db.collection("users_public").document(uid)
                .addSnapshotListener { snap, _ ->
                    latestPublic = snap
                    emitMerged()
                }
            val regPriv = db.collection("users_private").document(uid)
                .addSnapshotListener { snap, _ ->
                    latestPrivate = snap
                    emitMerged()
                }
            awaitClose {
                regPub.remove()
                regPriv.remove()
            }
        }
    }

    /**
     * Combines 4 security-rule-aligned queries so private rooms never trigger PERMISSION_DENIED.
     */
    override fun observeAllRooms(): Flow<List<WatchRoom>> = authUidFlow.flatMapLatest { uid ->
        if (uid == null) return@flatMapLatest flowOf(emptyList())
        callbackFlow {
            val buckets = mutableMapOf<String, Map<String, WatchRoom>>()
            fun emitAll() {
                val merged = linkedMapOf<String, WatchRoom>()
                buckets.values.forEach { map -> merged.putAll(map) }
                trySend(merged.values.sortedByDescending { it.createdAtMs })
            }

            fun listen(key: String, query: Query): ListenerRegistration =
                query.addSnapshotListener { snap, _ ->
                    val map = snap?.documents
                        ?.mapNotNull { it.toWatchRoom(uid) }
                        ?.associateBy { it.id }
                        .orEmpty()
                    buckets[key] = map
                    emitAll()
                }

            val regs = listOf(
                listen("public", db.collection("rooms").whereEqualTo("isPrivate", false)),
                listen("host", db.collection("rooms").whereEqualTo("originalHostId", uid)),
                listen("member", db.collection("rooms").whereArrayContains("memberIds", uid)),
                listen("invited", db.collection("rooms").whereArrayContains("invitedUserIds", uid)),
            )
            awaitClose { regs.forEach { it.remove() } }
        }
    }

    override fun observeRoomMessages(roomId: String): Flow<List<RoomMessage>> = authUidFlow.flatMapLatest { uid ->
        if (uid == null) return@flatMapLatest flowOf(emptyList())
        callbackFlow {
            val reg = db.collection("rooms").document(roomId).collection("messages")
                .orderBy("createdAt", Query.Direction.ASCENDING)
                .addSnapshotListener { snap, _ ->
                    val list = snap?.documents?.map { d ->
                        RoomMessage(
                            id = d.id,
                            roomId = d.getString("roomId") ?: roomId,
                            senderId = d.getString("senderId").orEmpty(),
                            senderNickname = d.getString("senderNickname") ?: "Viewer",
                            senderHandle = d.getString("senderHandle") ?: "viewer",
                            senderAccentHex = (d.getLong("senderAccentHex") ?: 0xFF1F80E0L).coerceIn(0L, 0xFFFFFFFFL),
                            isHost = d.getBoolean("isHost") ?: false,
                            text = d.getString("text").orEmpty(),
                            timestampMs = d.toTimestampMs("createdAt") ?: System.currentTimeMillis(),
                        )
                    }.orEmpty()
                    trySend(list)
                }
            awaitClose { reg.remove() }
        }
    }

    private fun observeRoomDoc(roomId: String): Flow<DocumentSnapshot?> = callbackFlow {
        val reg = db.collection("rooms").document(roomId)
            .addSnapshotListener { snap, _ -> trySend(snap) }
        awaitClose { reg.remove() }
    }

    private fun observePublicUsers(): Flow<List<AppUser>> = authUidFlow.flatMapLatest { uid ->
        if (uid == null) return@flatMapLatest flowOf(emptyList())
        callbackFlow {
            val reg = db.collection("users_public")
                .addSnapshotListener { snap, _ ->
                    val list = snap?.documents?.mapNotNull { it.toPublicUser(uid) }.orEmpty()
                    trySend(list)
                }
            awaitClose { reg.remove() }
        }
    }

    override fun observeRoomVoiceParticipants(roomId: String): Flow<List<VoiceParticipant>> = combine(
        observeRoomDoc(roomId),
        observePublicUsers(),
        activeSpeakerIdsFlow,
    ) { roomSnap, users, speakerIds ->
        if (roomSnap == null || !roomSnap.exists()) return@combine emptyList()
        val members = (roomSnap.get("memberIds") as? List<*>)?.filterIsInstance<String>().orEmpty().toSet()
        val mics = (roomSnap.get("activeMicIds") as? List<*>)?.filterIsInstance<String>().orEmpty().toSet()
        val userMap = users.associateBy { it.id }
        members.mapNotNull { id ->
            val u = userMap[id] ?: return@mapNotNull null
            val micOn = id in mics
            VoiceParticipant(
                user = u,
                isMicOn = micOn,
                isSpeaking = micOn && id in speakerIds,
            )
        }
    }

    override fun observePendingInvites(): Flow<List<RoomInvite>> = authUidFlow.flatMapLatest { uid ->
        if (uid == null) return@flatMapLatest flowOf(emptyList())
        callbackFlow {
            val reg = db.collection("invites")
                .whereEqualTo("inviteeUserId", uid)
                .whereEqualTo("status", "PENDING")
                .addSnapshotListener { snap, _ ->
                    val list = snap?.documents?.map { it.toInvite() }?.sortedByDescending { it.createdAtMs }.orEmpty()
                    trySend(list)
                }
            awaitClose { reg.remove() }
        }
    }

    override fun searchUsersByHandle(query: String): Flow<List<AppUser>> = observePublicUsers().combine(authUidFlow) { users, uid ->
        val cleaned = HandleRules.normalize(query)
        users.filter { it.id != uid && (cleaned.isEmpty() || it.handle.contains(cleaned) || it.nickname.lowercase().contains(cleaned)) }
            .sortedBy { it.handle }
    }

    override suspend fun ensureSeeded() {
        // Real multi-device mode uses live Firestore data (no fake seeded users/rooms).
        val uid = auth.currentUser?.uid ?: return
        runCatching { closeExpiredEmptyRooms(System.currentTimeMillis()) }
        runCatching {
            val privRef = db.collection("users_private").document(uid)
            val snap = privRef.get().await()
            val fbUser = auth.currentUser ?: return@runCatching
            if (snap.exists()) {
                val curEmail = fbUser.email.orEmpty()
                if (curEmail.isNotBlank()) {
                    privRef.update(
                        mapOf(
                            "email" to curEmail.lowercase(),
                            "isEmailVerified" to fbUser.isEmailVerified,
                        )
                    ).await()
                }
            }
        }
    }

    override suspend fun signInWithEmail(email: String) {
        syncSignedInUser(email, email.substringBefore("@"), "EMAIL", auth.currentUser?.isEmailVerified == true)
    }

    override suspend fun signInWithGoogle(email: String, displayName: String) {
        syncSignedInUser(email, displayName, "GOOGLE", auth.currentUser?.isEmailVerified == true)
    }

    override suspend fun syncSignedInUser(
        email: String,
        displayName: String,
        authProvider: String,
        isEmailVerified: Boolean,
    ) {
        val fbUser = auth.currentUser ?: return
        val uid = fbUser.uid
        val privRef = db.collection("users_private").document(uid)
        val snap = privRef.get().await()
        val cleanEmail = (fbUser.email ?: email).trim().lowercase()
        val provider = if (fbUser.providerData.any { it.providerId == "google.com" }) "GOOGLE" else "EMAIL"
        if (!snap.exists()) {
            privRef.set(
                mapOf(
                    "uid" to uid,
                    "email" to cleanEmail,
                    "authProvider" to provider,
                    "isEmailVerified" to fbUser.isEmailVerified,
                    "createdAt" to FieldValue.serverTimestamp(),
                )
            ).await()
        } else {
            privRef.update(
                mapOf(
                    "email" to cleanEmail,
                    "isEmailVerified" to fbUser.isEmailVerified,
                )
            ).await()
        }
    }

    override suspend fun isHandleAvailable(handle: String): Boolean {
        val clean = HandleRules.normalize(handle)
        if (!HandleRules.isValidFormat(clean)) return false
        val snap = db.collection("handles").document(clean).get().await()
        return !snap.exists() || snap.getString("ownerUid") == auth.currentUser?.uid
    }

    override suspend fun completeOnboarding(nickname: String, handle: String): Result<Unit> = runCatching {
        val fbUser = auth.currentUser ?: error("Sign in first.")
        val uid = fbUser.uid
        val cleanNick = nickname.trim()
        require(cleanNick.length in 2..30) { "Nickname must be 2–30 characters." }
        val cleanHandle = HandleRules.normalize(handle)
        HandleRules.validationError(cleanHandle)?.let { throw IllegalArgumentException(it) }

        val handleRef = db.collection("handles").document(cleanHandle)
        val pubRef = db.collection("users_public").document(uid)
        val colors = listOf(0xFF1F80E0L, 0xFF00B4D8L, 0xFF7C3AEDL, 0xFF0EA5E9L, 0xFF2563EBL)
        val accent = colors[(uid.hashCode().toLong().let { if (it < 0) -it else it } % colors.size).toInt()]

        db.runTransaction { tx ->
            val hSnap = tx.get(handleRef)
            if (hSnap.exists() && hSnap.getString("ownerUid") != uid) {
                throw IllegalArgumentException("@$cleanHandle is already taken. Try another unique handle.")
            }
            if (!hSnap.exists()) {
                tx.set(
                    handleRef,
                    mapOf(
                        "ownerUid" to uid,
                        "claimedAt" to FieldValue.serverTimestamp(),
                    )
                )
            }
            tx.set(
                pubRef,
                mapOf(
                    "uid" to uid,
                    "nickname" to cleanNick,
                    "handle" to cleanHandle,
                    "handleLastChangedAt" to FieldValue.serverTimestamp(),
                    "accentHex" to accent,
                    "isOnline" to true,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )
        }.await()
    }

    override suspend fun updateNickname(nickname: String): Result<Unit> = runCatching {
        val uid = auth.currentUser?.uid ?: error("Not signed in.")
        val cleanNick = nickname.trim()
        require(cleanNick.length in 2..30) { "Nickname must be 2–30 characters." }
        db.collection("users_public").document(uid).update(
            mapOf(
                "nickname" to cleanNick,
                "updatedAt" to FieldValue.serverTimestamp(),
            )
        ).await()
    }

    override suspend fun updateHandle(newHandle: String): Result<Unit> = runCatching {
        val uid = auth.currentUser?.uid ?: error("Not signed in.")
        val cleanHandle = HandleRules.normalize(newHandle)
        HandleRules.validationError(cleanHandle)?.let { throw IllegalArgumentException(it) }

        val pubRef = db.collection("users_public").document(uid)
        val newHandleRef = db.collection("handles").document(cleanHandle)

        db.runTransaction { tx ->
            val pubSnap = tx.get(pubRef)
            val oldHandle = pubSnap.getString("handle").orEmpty()
            if (oldHandle == cleanHandle) return@runTransaction
            val lastChangedMs = pubSnap.toTimestampMs("handleLastChangedAt")
            val now = System.currentTimeMillis()
            if (!HandleRules.canChangeHandle(lastChangedMs, now)) {
                val days = HandleRules.remainingCooldownDays(lastChangedMs, now)
                throw IllegalStateException("You can change your @handle again in $days day(s) (15-day cooldown).")
            }
            val taken = tx.get(newHandleRef)
            if (taken.exists() && taken.getString("ownerUid") != uid) {
                throw IllegalArgumentException("@$cleanHandle is already taken.")
            }
            val oldHandleRef = db.collection("handles").document(oldHandle)
            tx.set(newHandleRef, mapOf("ownerUid" to uid, "claimedAt" to FieldValue.serverTimestamp()))
            if (oldHandle.isNotBlank()) tx.delete(oldHandleRef)
            tx.update(
                pubRef,
                mapOf(
                    "handle" to cleanHandle,
                    "handleLastChangedAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )
        }.await()
    }

    override suspend fun createRoom(
        name: String,
        showTitle: String,
        hotstarUrl: String,
        isPrivate: Boolean,
    ): WatchRoom {
        val uid = auth.currentUser?.uid ?: error("Sign in first.")
        val profile = db.collection("users_public").document(uid).get().await()
        val nick = profile.getString("nickname")?.ifBlank { "Host" } ?: "Host"
        val handle = profile.getString("handle") ?: "host"
        val accent = (profile.getLong("accentHex") ?: 0xFF1F80E0L).coerceIn(0L, 0xFFFFFFFFL)
        val roomId = "r_${UUID.randomUUID().toString().replace("-", "").take(12)}"
        val safeUrl = HotstarUrlParser.normalizeUrl(hotstarUrl)
        val safeTitle = showTitle.trim().ifBlank { "JioHotstar Watch Party" }.take(80)
        val safeName = name.trim().take(60)
        val now = System.currentTimeMillis()

        val roomRef = db.collection("rooms").document(roomId)
        val msgRef = roomRef.collection("messages").document("m_${UUID.randomUUID().toString().take(10)}")

        val batch = db.batch()
        batch.set(
            roomRef,
            mapOf(
                "name" to safeName,
                "hotstarUrl" to safeUrl,
                "showTitle" to safeTitle,
                "isPrivate" to isPrivate,
                "originalHostId" to uid,
                "hostId" to uid,
                "hostNickname" to nick,
                "hostHandle" to handle,
                "memberIds" to listOf(uid),
                "activeMicIds" to emptyList<String>(),
                "invitedUserIds" to emptyList<String>(),
                "memberHistory" to mapOf(uid to FieldValue.serverTimestamp()),
                "isPlaying" to false,
                "playbackPositionSeconds" to 0L,
                "playbackUpdatedAt" to FieldValue.serverTimestamp(),
                "emptySince" to null,
                "isClosed" to false,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
        )
        batch.set(
            msgRef,
            mapOf(
                "roomId" to roomId,
                "senderId" to uid,
                "senderNickname" to nick,
                "senderHandle" to handle,
                "senderAccentHex" to accent,
                "isHost" to true,
                "text" to "Welcome to $safeName! Sign into your own Hotstar account above, then tap Sync so we watch together. Empty rooms auto-close 4 min after the last viewer leaves.",
                "createdAt" to FieldValue.serverTimestamp(),
            )
        )
        batch.commit().await()

        return WatchRoom(
            id = roomId,
            name = safeName,
            hotstarUrl = safeUrl,
            showTitle = safeTitle,
            isPrivate = isPrivate,
            hostId = uid,
            hostNickname = nick,
            hostHandle = handle,
            memberCount = 1,
            isPlaying = false,
            playbackPositionSeconds = 0,
            playbackUpdatedAtMs = now,
            createdAtMs = now,
            isJoined = true,
            activeMicCount = 0,
            originalHostId = uid,
            emptySinceMs = null,
            isClosed = false,
        )
    }

    override suspend fun joinRoom(roomId: String) {
        val uid = auth.currentUser?.uid ?: return
        val roomRef = db.collection("rooms").document(roomId)
        val myPubRef = db.collection("users_public").document(uid)

        runCatching {
            db.runTransaction { tx ->
                val snap = tx.get(roomRef)
                if (!snap.exists() || snap.getBoolean("isClosed") == true) return@runTransaction
                val emptySinceMs = snap.toTimestampMs("emptySince")
                if (RoomLifecycleRules.shouldAutoClose(emptySinceMs, System.currentTimeMillis())) {
                    return@runTransaction
                }

                val prevMembers = (snap.get("memberIds") as? List<*>)?.filterIsInstance<String>().orEmpty()
                if (uid in prevMembers) return@runTransaction

                val mySnap = tx.get(myPubRef)
                val myNick = mySnap.getString("nickname") ?: "Viewer"
                val myHandle = mySnap.getString("handle") ?: "viewer"

                val originalHostId = snap.getString("originalHostId").orEmpty()
                val prevHostId = snap.getString("hostId").orEmpty()
                val rawHistory = (snap.get("memberHistory") as? Map<*, *>)?.entries
                    ?.mapNotNull { (k, v) ->
                        val key = k as? String ?: return@mapNotNull null
                        key to v
                    }?.toMap().orEmpty()

                val nextMembers = prevMembers + uid
                val nextHistory = rawHistory.toMutableMap()
                if (uid !in nextHistory) {
                    nextHistory[uid] = FieldValue.serverTimestamp()
                }

                val myFirstJoinMs = (rawHistory[uid] as? Timestamp)?.toDate()?.time
                val prevHostFirstJoinMs = (rawHistory[prevHostId] as? Timestamp)?.toDate()?.time
                val shouldClaimHost = prevMembers.isEmpty() ||
                    uid == originalHostId ||
                    (prevHostId != originalHostId &&
                        myFirstJoinMs != null &&
                        prevHostFirstJoinMs != null &&
                        myFirstJoinMs < prevHostFirstJoinMs)

                val updates = mutableMapOf<String, Any?>(
                    "memberIds" to nextMembers,
                    "memberHistory" to nextHistory,
                    "emptySince" to null,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                if (shouldClaimHost) {
                    updates["hostId"] = uid
                    updates["hostNickname"] = myNick
                    updates["hostHandle"] = myHandle
                }
                tx.update(roomRef, updates)
            }.await()
        }
    }

    override suspend fun leaveRoom(roomId: String) {
        val uid = auth.currentUser?.uid ?: return
        val roomRef = db.collection("rooms").document(roomId)

        runCatching {
            db.runTransaction { tx ->
                val snap = tx.get(roomRef)
                if (!snap.exists() || snap.getBoolean("isClosed") == true) return@runTransaction
                val prevMembers = (snap.get("memberIds") as? List<*>)?.filterIsInstance<String>().orEmpty()
                if (uid !in prevMembers) return@runTransaction

                val prevMics = (snap.get("activeMicIds") as? List<*>)?.filterIsInstance<String>().orEmpty()
                val nextMembers = prevMembers - uid
                val nextMics = prevMics - uid
                val originalHostId = snap.getString("originalHostId").orEmpty()
                val prevHostId = snap.getString("hostId").orEmpty()

                val updates = mutableMapOf<String, Any?>(
                    "memberIds" to nextMembers,
                    "activeMicIds" to nextMics,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )

                if (nextMembers.isEmpty()) {
                    updates["emptySince"] = FieldValue.serverTimestamp()
                    updates["isPlaying"] = false
                    updates["hostId"] = ""
                    updates["hostNickname"] = "Waiting for Host"
                    updates["hostHandle"] = "open"
                } else {
                    updates["emptySince"] = null
                    if (uid == prevHostId) {
                        val rawHistory = (snap.get("memberHistory") as? Map<*, *>).orEmpty()
                        val candidates = nextMembers.map { mId ->
                            val ts = (rawHistory[mId] as? Timestamp)?.toDate()?.time ?: Long.MAX_VALUE
                            mId to ts
                        }
                        val nextHost = RoomLifecycleRules.electActiveHost(
                            activeMembers = candidates,
                            userIdOf = { it.first },
                            firstJoinedAtOf = { it.second },
                            originalHostId = originalHostId,
                        )
                        val nextHostId = nextHost?.first ?: nextMembers.first()
                        val nextHostPub = tx.get(db.collection("users_public").document(nextHostId))
                        updates["hostId"] = nextHostId
                        updates["hostNickname"] = nextHostPub.getString("nickname") ?: "Host"
                        updates["hostHandle"] = nextHostPub.getString("handle") ?: "host"
                    }
                }
                tx.update(roomRef, updates)
            }.await()
        }
    }

    override suspend fun closeRoom(roomId: String): Result<Unit> = runCatching {
        val uid = auth.currentUser?.uid ?: error("Not signed in.")
        val roomRef = db.collection("rooms").document(roomId)
        val snap = roomRef.get().await()
        if (!snap.exists() || snap.getBoolean("isClosed") == true) return@runCatching
        if (snap.getString("hostId") != uid) {
            error("Only the current active host can close this room.")
        }
        val pendingInvites = db.collection("invites")
            .whereEqualTo("roomId", roomId)
            .whereEqualTo("status", "PENDING")
            .get()
            .await()

        val batch = db.batch()
        batch.update(
            roomRef,
            mapOf(
                "isClosed" to true,
                "isPlaying" to false,
                "emptySince" to null,
                "hostId" to "",
                "hostNickname" to "Closed",
                "hostHandle" to "closed",
                "memberIds" to emptyList<String>(),
                "activeMicIds" to emptyList<String>(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
        )
        pendingInvites.documents.forEach { doc ->
            batch.update(doc.reference, mapOf("status" to "EXPIRED"))
        }
        batch.commit().await()
    }

    override suspend fun closeExpiredEmptyRooms(nowMs: Long): List<String> {
        val uid = auth.currentUser?.uid ?: return emptyList()
        val closedIds = mutableListOf<String>()
        val queries = listOf(
            db.collection("rooms").whereEqualTo("isPrivate", false).whereEqualTo("isClosed", false),
            db.collection("rooms").whereEqualTo("originalHostId", uid).whereEqualTo("isClosed", false),
        )
        val seen = mutableSetOf<String>()
        for (q in queries) {
            val snap = runCatching { q.get().await() }.getOrNull() ?: continue
            for (doc in snap.documents) {
                if (!seen.add(doc.id)) continue
                val members = (doc.get("memberIds") as? List<*>).orEmpty()
                val emptySinceMs = doc.toTimestampMs("emptySince")
                if (members.isEmpty() && RoomLifecycleRules.shouldAutoClose(emptySinceMs, nowMs)) {
                    runCatching {
                        doc.reference.update(
                            mapOf(
                                "isClosed" to true,
                                "isPlaying" to false,
                                "emptySince" to null,
                                "activeMicIds" to emptyList<String>(),
                                "hostId" to "",
                                "hostNickname" to "Closed",
                                "hostHandle" to "closed",
                                "updatedAt" to FieldValue.serverTimestamp(),
                            )
                        ).await()
                        closedIds += doc.id
                    }
                }
            }
        }
        return closedIds
    }

    override suspend fun inviteUserByHandle(roomId: String, handle: String): Result<String> = runCatching {
        val uid = auth.currentUser?.uid ?: error("Sign in first.")
        val clean = HandleRules.normalize(handle)
        val handleSnap = db.collection("handles").document(clean).get().await()
        val targetUid = handleSnap.getString("ownerUid") ?: error("No user found with @$clean.")
        require(targetUid != uid) { "You are already in this room." }

        val targetPub = db.collection("users_public").document(targetUid).get().await()
        val myPub = db.collection("users_public").document(uid).get().await()
        val roomRef = db.collection("rooms").document(roomId)
        val roomSnap = roomRef.get().await()
        if (!roomSnap.exists() || roomSnap.getBoolean("isClosed") == true) error("Room is closed.")

        val prevInvited = (roomSnap.get("invitedUserIds") as? List<*>)?.filterIsInstance<String>().orEmpty()
        if (targetUid in prevInvited) error("@$clean is already invited to this room.")

        val inviteRef = db.collection("invites").document("${roomId}_$targetUid")
        val existingInvite = inviteRef.get().await()
        if (existingInvite.exists()) {
            val st = existingInvite.getString("status")
            if (st == "PENDING") error("@$clean already has a pending invite.")
            // Clean up stale non-PENDING invite so host can re-invite
            inviteRef.delete().await()
        }

        val myNick = myPub.getString("nickname") ?: "Host"
        val myHandle = myPub.getString("handle") ?: "host"
        val myAccent = (myPub.getLong("accentHex") ?: 0xFF1F80E0L).coerceIn(0L, 0xFFFFFFFFL)
        val roomName = roomSnap.getString("name") ?: "Watch Party"
        val isHost = roomSnap.getString("hostId") == uid
        val targetNick = targetPub.getString("nickname") ?: clean

        val batch = db.batch()
        batch.set(
            inviteRef,
            mapOf(
                "roomId" to roomId,
                "roomName" to roomName,
                "inviterUid" to uid,
                "inviterNickname" to myNick,
                "inviterHandle" to myHandle,
                "inviteeUserId" to targetUid,
                "status" to "PENDING",
                "createdAt" to FieldValue.serverTimestamp(),
            )
        )
        batch.update(
            roomRef,
            mapOf(
                "invitedUserIds" to (prevInvited + targetUid),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
        )
        val msgRef = roomRef.collection("messages").document("m_${UUID.randomUUID().toString().take(10)}")
        batch.set(
            msgRef,
            mapOf(
                "roomId" to roomId,
                "senderId" to uid,
                "senderNickname" to myNick,
                "senderHandle" to myHandle,
                "senderAccentHex" to myAccent,
                "isHost" to isHost,
                "text" to "Invited $targetNick (@$clean) to this Watch Party!",
                "createdAt" to FieldValue.serverTimestamp(),
            )
        )
        batch.commit().await()
        "Invite sent to $targetNick (@$clean)!"
    }

    override suspend fun respondToInvite(inviteId: String, accept: Boolean): String? {
        val uid = auth.currentUser?.uid ?: return null
        val inviteRef = db.collection("invites").document(inviteId)
        val inviteSnap = inviteRef.get().await()
        if (!inviteSnap.exists() || inviteSnap.getString("status") != "PENDING") return null
        val roomId = inviteSnap.getString("roomId") ?: return null
        val roomRef = db.collection("rooms").document(roomId)

        return runCatching {
            if (accept) {
                db.runTransaction { tx ->
                    val rSnap = tx.get(roomRef)
                    if (!rSnap.exists() || rSnap.getBoolean("isClosed") == true) {
                        error("Room closed")
                    }
                    val prevMembers = (rSnap.get("memberIds") as? List<*>)?.filterIsInstance<String>().orEmpty()
                    val myPub = tx.get(db.collection("users_public").document(uid))
                    val myNick = myPub.getString("nickname") ?: "Viewer"
                    val myHandle = myPub.getString("handle") ?: "viewer"
                    val rawHistory = (rSnap.get("memberHistory") as? Map<*, *>)?.entries
                        ?.mapNotNull { (k, v) -> (k as? String)?.let { it to v } }?.toMap().orEmpty()
                    val nextHistory = rawHistory.toMutableMap()
                    if (uid !in nextHistory) nextHistory[uid] = FieldValue.serverTimestamp()

                    val updates = mutableMapOf<String, Any?>(
                        "memberIds" to if (uid in prevMembers) prevMembers else prevMembers + uid,
                        "memberHistory" to nextHistory,
                        "emptySince" to null,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                    if (prevMembers.isEmpty() || uid == rSnap.getString("originalHostId")) {
                        updates["hostId"] = uid
                        updates["hostNickname"] = myNick
                        updates["hostHandle"] = myHandle
                    }
                    tx.update(roomRef, updates)
                    tx.update(inviteRef, mapOf("status" to "ACCEPTED"))
                }.await()
                roomId
            } else {
                db.runTransaction { tx ->
                    val rSnap = tx.get(roomRef)
                    val prevInv = (rSnap.get("invitedUserIds") as? List<*>)?.filterIsInstance<String>().orEmpty()
                    if (uid in prevInv) {
                        tx.update(
                            roomRef,
                            mapOf(
                                "invitedUserIds" to (prevInv - uid),
                                "updatedAt" to FieldValue.serverTimestamp(),
                            )
                        )
                    }
                    tx.update(inviteRef, mapOf("status" to "DECLINED"))
                }.await()
                null
            }
        }.getOrNull()
    }

    override suspend fun sendRoomMessage(roomId: String, text: String) {
        val uid = auth.currentUser?.uid ?: return
        val trimmed = text.trim().take(1000)
        if (trimmed.isEmpty()) return
        val roomSnap = db.collection("rooms").document(roomId).get().await()
        if (!roomSnap.exists() || roomSnap.getBoolean("isClosed") == true) return
        val myPub = db.collection("users_public").document(uid).get().await()
        val msgRef = db.collection("rooms").document(roomId).collection("messages")
            .document("m_${UUID.randomUUID().toString().take(12)}")
        msgRef.set(
            mapOf(
                "roomId" to roomId,
                "senderId" to uid,
                "senderNickname" to (myPub.getString("nickname") ?: "Viewer"),
                "senderHandle" to (myPub.getString("handle") ?: "viewer"),
                "senderAccentHex" to (myPub.getLong("accentHex") ?: 0xFF1F80E0L).coerceIn(0L, 0xFFFFFFFFL),
                "isHost" to (roomSnap.getString("hostId") == uid),
                "text" to trimmed,
                "createdAt" to FieldValue.serverTimestamp(),
            )
        ).await()
    }

    override suspend fun setMicState(roomId: String, isMicOn: Boolean) {
        val uid = auth.currentUser?.uid ?: return
        val roomRef = db.collection("rooms").document(roomId)
        runCatching {
            db.runTransaction { tx ->
                val snap = tx.get(roomRef)
                if (!snap.exists() || snap.getBoolean("isClosed") == true) return@runTransaction
                val members = (snap.get("memberIds") as? List<*>)?.filterIsInstance<String>().orEmpty()
                if (uid !in members) return@runTransaction
                val prevMics = (snap.get("activeMicIds") as? List<*>)?.filterIsInstance<String>().orEmpty()
                val nextMics = if (isMicOn) (prevMics + uid).distinct() else prevMics - uid
                if (nextMics != prevMics) {
                    tx.update(
                        roomRef,
                        mapOf(
                            "activeMicIds" to nextMics,
                            "updatedAt" to FieldValue.serverTimestamp(),
                        )
                    )
                }
            }.await()
        }
    }

    override suspend fun updateRoomPlayback(roomId: String, isPlaying: Boolean, positionSeconds: Int) {
        runCatching {
            db.collection("rooms").document(roomId).update(
                mapOf(
                    "isPlaying" to isPlaying,
                    "playbackPositionSeconds" to positionSeconds.coerceIn(0, 864000),
                    "playbackUpdatedAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
        }
    }

    override suspend fun updateRoomHotstarUrl(roomId: String, url: String, showTitle: String) {
        runCatching {
            db.collection("rooms").document(roomId).update(
                mapOf(
                    "hotstarUrl" to HotstarUrlParser.normalizeUrl(url),
                    "showTitle" to showTitle.trim().ifBlank { "JioHotstar Watch Party" }.take(80),
                    "playbackPositionSeconds" to 0L,
                    "isPlaying" to true,
                    "playbackUpdatedAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
        }
    }

    override suspend fun signOut() {
        auth.signOut()
    }
}
