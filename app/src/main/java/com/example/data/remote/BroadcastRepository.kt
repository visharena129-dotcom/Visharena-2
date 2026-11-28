package com.example.data.remote

import android.content.Context
import com.example.R
import com.example.data.local.ArenaPreferences
import com.example.data.model.Broadcast
import com.example.data.model.BroadcastMode
import com.example.data.model.BroadcastStatus
import com.example.data.model.ContentVisibility
import com.example.data.model.Game
import com.example.data.model.LiveChatMessage
import com.example.data.model.NotificationType
import com.example.data.model.PrivateCode
import com.example.util.QrCodeUtils
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

sealed class PrivateUnlockResult {
    data class BroadcastUnlocked(val broadcastId: String, val title: String) : PrivateUnlockResult()
    data class TournamentUnlocked(val tournamentId: String, val title: String) : PrivateUnlockResult()
}

class BroadcastRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
    private val prefs: ArenaPreferences? = null
) {
    constructor(context: Context) : this(
        db = FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        ),
        prefs = ArenaPreferences(context.applicationContext)
    )

    private fun requireUserId(): String =
        auth.currentUser?.uid ?: throw IllegalStateException("User must be signed in with Google.")

    fun observePublicBroadcasts(): Flow<List<Broadcast>> = flow {
        requireUserId()
        emitAll(
            db.collection("broadcasts")
                .whereEqualTo("visibility", ContentVisibility.PUBLIC.name)
                .snapshots()
                .map { snap ->
                    snap.toObjects(Broadcast::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
        )
    }

    fun observeMyBroadcasts(userId: String): Flow<List<Broadcast>> =
        db.collection("broadcasts")
            .whereEqualTo("hostUid", userId)
            .snapshots()
            .map { snap ->
                snap.toObjects(Broadcast::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
            }

    fun observeAuthorizedPrivateBroadcasts(userId: String): Flow<List<Broadcast>> =
        db.collection("broadcasts")
            .whereArrayContains("authorizedUids", userId)
            .snapshots()
            .map { snap ->
                snap.toObjects(Broadcast::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .filter { it.visibility == ContentVisibility.PRIVATE.name }
                    .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
            }

    fun observeAllBroadcastsForAdmin(): Flow<List<Broadcast>> = flow {
        requireUserId()
        emitAll(
            db.collection("broadcasts")
                .snapshots()
                .map { snap ->
                    snap.toObjects(Broadcast::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
        )
    }

    fun observeBroadcast(broadcastId: String): Flow<Broadcast?> =
        db.collection("broadcasts").document(broadcastId)
            .snapshots()
            .map { snap ->
                if (snap.exists()) snap.toObject(Broadcast::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                else null
            }

    suspend fun startOrScheduleBroadcast(
        hostUsername: String,
        hostAvatarKey: String,
        title: String,
        description: String,
        game: Game,
        visibility: ContentVisibility,
        mode: BroadcastMode,
        micEnabled: Boolean,
        facecamEnabled: Boolean,
        coverKey: String,
        status: BroadcastStatus = BroadcastStatus.LIVE,
        tournamentId: String = "",
        matchId: String = "",
        followerUids: List<String> = emptyList(),
        videoUrl: String? = null,
        recordingDurationSec: Long = 0L
    ): Result<Pair<String, String?>> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val cleanTitle = title.trim().take(100)
        if (cleanTitle.length < 3) {
            return Result.failure(IllegalArgumentException("Broadcast title must be at least 3 characters."))
        }
        val ref = db.collection("broadcasts").document()
        return try {
            val agoraChannel = "vish_${ref.id.take(16)}"
            val broadcast = Broadcast(
                hostUid = uid,
                hostUsername = hostUsername.ifBlank { "Streamer" },
                hostAvatarKey = hostAvatarKey,
                title = cleanTitle,
                description = description.trim().take(500),
                gameId = game.id,
                gameName = game.name,
                tournamentId = tournamentId,
                matchId = matchId,
                visibility = visibility.name,
                broadcastMode = mode.name,
                micEnabled = micEnabled,
                facecamEnabled = facecamEnabled,
                coverKey = coverKey,
                status = status.name,
                agoraChannel = agoraChannel,
                viewerCount = if (status == BroadcastStatus.LIVE) 1L else 0L,
                likesCount = 0L,
                authorizedUids = listOf(uid),
                recordingDurationSec = recordingDurationSec.coerceAtLeast(0L),
                videoUrl = videoUrl?.trim()?.take(500)
            )
            ref.set(broadcast.toCreateMap()).await()

            // Increment user's totalBroadcasts count
            runCatching {
                db.collection("users").document(uid).update(
                    mapOf(
                        "totalBroadcasts" to FieldValue.increment(1L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }

            var streamCode: String? = null
            if (visibility == ContentVisibility.PRIVATE) {
                val code = QrCodeUtils.derivePrivateCode("LIVE", ref.id, uid)
                val privateCode = PrivateCode(
                    targetType = "BROADCAST",
                    targetId = ref.id,
                    hostUid = uid,
                    title = cleanTitle
                )
                db.collection("private_codes").document(code).set(privateCode.toCreateMap()).await()
                prefs?.savePrivateAccessCode(ref.id, code)
                streamCode = code
            } else if (status == BroadcastStatus.LIVE) {
                // Notify followers that streamer went live
                followerUids.take(20).forEach { followerUid ->
                    runCatching {
                        val notifRef = db.collection("users").document(followerUid).collection("notifications").document()
                        notifRef.set(
                            mapOf(
                                "userId" to followerUid,
                                "senderUid" to uid,
                                "type" to NotificationType.LIVE.name,
                                "title" to "$hostUsername is LIVE!",
                                "message" to "Playing ${game.name}: $cleanTitle",
                                "readStatus" to false,
                                "refId" to ref.id,
                                "createdAt" to FieldValue.serverTimestamp(),
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        ).await()
                    }
                }
            }
            Result.success(ref.id to streamCode)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, ref.path)
            Result.failure(e)
        }
    }

    suspend fun updateBroadcastStatus(
        broadcastId: String,
        status: BroadcastStatus,
        recordingDurationSec: Long = 0L
    ): Result<Unit> {
        requireUserId()
        val ref = db.collection("broadcasts").document(broadcastId)
        return try {
            val updates = mutableMapOf<String, Any>(
                "status" to status.name,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (recordingDurationSec > 0L) {
                updates["recordingDurationSec"] = recordingDurationSec
            }
            if (status == BroadcastStatus.ENDED || status == BroadcastStatus.RECORDED) {
                updates["viewerCount"] = 0L
            }
            ref.update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, ref.path)
            Result.failure(e)
        }
    }

    suspend fun attachRecordedVideo(
        broadcastId: String,
        videoUrl: String,
        durationSec: Long
    ): Result<Unit> {
        requireUserId()
        val cleanUrl = videoUrl.trim().take(500)
        if (cleanUrl.isBlank()) {
            return Result.failure(IllegalArgumentException("Video URL cannot be empty"))
        }
        val ref = db.collection("broadcasts").document(broadcastId)
        return try {
            ref.update(
                mapOf(
                    "videoUrl" to cleanUrl,
                    "status" to BroadcastStatus.RECORDED.name,
                    "recordingDurationSec" to durationSec.coerceAtLeast(1L),
                    "viewerCount" to 0L,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, ref.path)
            Result.failure(e)
        }
    }

    suspend fun updateBroadcastControls(
        broadcastId: String,
        micEnabled: Boolean? = null,
        facecamEnabled: Boolean? = null,
        description: String? = null,
        visibility: ContentVisibility? = null
    ): Result<Unit> {
        requireUserId()
        val ref = db.collection("broadcasts").document(broadcastId)
        return try {
            val updates = mutableMapOf<String, Any>("updatedAt" to FieldValue.serverTimestamp())
            if (micEnabled != null) updates["micEnabled"] = micEnabled
            if (facecamEnabled != null) updates["facecamEnabled"] = facecamEnabled
            if (description != null) updates["description"] = description.trim().take(500)
            if (visibility != null) updates["visibility"] = visibility.name
            ref.update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, ref.path)
            Result.failure(e)
        }
    }

    suspend fun incrementViewer(broadcastId: String, delta: Long): Result<Unit> {
        requireUserId()
        val ref = db.collection("broadcasts").document(broadcastId)
        return try {
            val snap = ref.get().await()
            val current = snap.getLong("viewerCount") ?: 0L
            val next = (current + delta).coerceAtLeast(0L)
            ref.update(
                mapOf(
                    "viewerCount" to next,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, ref.path)
            Result.failure(e)
        }
    }

    suspend fun likeBroadcast(broadcastId: String): Result<Unit> {
        requireUserId()
        val ref = db.collection("broadcasts").document(broadcastId)
        return try {
            ref.update(
                mapOf(
                    "likesCount" to FieldValue.increment(1L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, ref.path)
            Result.failure(e)
        }
    }

    suspend fun unlockByPrivateCode(rawCode: String): Result<PrivateUnlockResult> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val code = QrCodeUtils.extractAccessCode(rawCode)
            ?: return Result.failure(IllegalArgumentException("Enter a valid private access code."))
        val codeRef = db.collection("private_codes").document(code)
        return try {
            val snap = codeRef.get().await()
            if (!snap.exists()) {
                return Result.failure(IllegalArgumentException("Invalid or expired private access code."))
            }
            val parsed = snap.toObject(PrivateCode::class.java)
                ?: return Result.failure(IllegalStateException("Unable to verify access code."))
            if (parsed.revoked) {
                return Result.failure(IllegalStateException("This private access code has been revoked by the organizer."))
            }
            if (parsed.expiresAtMillis > 0L && System.currentTimeMillis() > parsed.expiresAtMillis) {
                return Result.failure(IllegalStateException("This private access code has expired."))
            }
            when (parsed.targetType) {
                "BROADCAST" -> {
                    db.collection("broadcasts").document(parsed.targetId).update(
                        mapOf(
                            "authorizedUids" to FieldValue.arrayUnion(uid),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                    Result.success(PrivateUnlockResult.BroadcastUnlocked(parsed.targetId, parsed.title))
                }
                "TOURNAMENT" -> {
                    db.collection("tournaments").document(parsed.targetId).update(
                        mapOf(
                            "authorizedUids" to FieldValue.arrayUnion(uid),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                    Result.success(PrivateUnlockResult.TournamentUnlocked(parsed.targetId, parsed.title))
                }
                "MATCH_ROOM" -> {
                    if (parsed.tournamentId.isBlank()) {
                        return Result.failure(IllegalStateException("Match room is missing tournament reference."))
                    }
                    runCatching {
                        val tRef = db.collection("tournaments").document(parsed.tournamentId)
                        val tSnap = tRef.get().await()
                        if (tSnap.exists() && tSnap.getString("visibility") == "PRIVATE") {
                            tRef.update(
                                mapOf(
                                    "authorizedUids" to FieldValue.arrayUnion(uid),
                                    "updatedAt" to FieldValue.serverTimestamp()
                                )
                            ).await()
                        }
                    }
                    db.collection("tournaments").document(parsed.tournamentId)
                        .collection("matches").document(parsed.targetId)
                        .update(
                            mapOf(
                                "roomAuthorizedUids" to FieldValue.arrayUnion(uid),
                                "authorizedUids" to FieldValue.arrayUnion(uid),
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        ).await()
                    Result.success(PrivateUnlockResult.TournamentUnlocked(parsed.tournamentId, parsed.title))
                }
                else -> Result.failure(IllegalStateException("Unknown private code type."))
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, codeRef.path)
            Result.failure(e)
        }
    }

    fun observeLiveChat(
        broadcast: Broadcast,
        currentUserId: String,
        isAdmin: Boolean = false
    ): Flow<List<LiveChatMessage>> {
        val col = db.collection("broadcasts").document(broadcast.id).collection("chat")
        val query = when {
            isAdmin -> col
            broadcast.visibility == ContentVisibility.PUBLIC.name -> col.whereEqualTo("visibility", ContentVisibility.PUBLIC.name)
            broadcast.hostUid == currentUserId -> col.whereEqualTo("hostUid", currentUserId)
            else -> col.whereArrayContains("authorizedUids", currentUserId)
        }
        return query.snapshots().map { snap ->
            snap.toObjects(LiveChatMessage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                .sortedBy { it.createdAt ?: Timestamp(0, 0) }
        }
    }

    suspend fun sendLiveChatMessage(
        broadcast: Broadcast,
        senderUsername: String,
        senderAvatarKey: String,
        text: String
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val clean = text.trim().take(300)
        if (clean.isEmpty()) return Result.failure(IllegalArgumentException("Message cannot be empty"))
        val msgRef = db.collection("broadcasts").document(broadcast.id).collection("chat").document()
        return try {
            val authUids = (broadcast.authorizedUids + uid).distinct().take(100)
            val msg = LiveChatMessage(
                broadcastId = broadcast.id,
                hostUid = broadcast.hostUid,
                visibility = broadcast.visibility,
                authorizedUids = authUids,
                senderUid = uid,
                senderUsername = senderUsername.ifBlank { "Viewer" },
                senderAvatarKey = senderAvatarKey,
                text = clean
            )
            msgRef.set(msg.toCreateMap()).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, msgRef.path)
            Result.failure(e)
        }
    }

    suspend fun getOrCreatePrivateCode(broadcast: Broadcast): Result<String> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val isAuthorizedManager = broadcast.hostUid == uid || runCatching {
            db.collection("admins").document(uid).get().await().exists()
        }.getOrDefault(false)
        if (!isAuthorizedManager) {
            return Result.failure(IllegalStateException("Only the host can view or manage the invite QR."))
        }
        val savedCode = prefs?.getPrivateAccessCode(broadcast.id)
        val candidates = listOfNotNull(
            savedCode,
            QrCodeUtils.derivePrivateCode("LIVE", broadcast.id, broadcast.hostUid)
        ).distinct()

        return try {
            for (candidate in candidates) {
                val snap = db.collection("private_codes").document(candidate).get().await()
                if (snap.exists() && (snap.getString("hostUid") == broadcast.hostUid || isAuthorizedManager)) {
                    prefs?.savePrivateAccessCode(broadcast.id, candidate)
                    return Result.success(candidate)
                }
            }
            val code = candidates.firstOrNull() ?: QrCodeUtils.derivePrivateCode("LIVE", broadcast.id, broadcast.hostUid)
            val privateCode = PrivateCode(
                targetType = "BROADCAST",
                targetId = broadcast.id,
                hostUid = broadcast.hostUid.ifBlank { uid },
                title = broadcast.title.ifBlank { "Private Stream" }
            )
            db.collection("private_codes").document(code).set(privateCode.toCreateMap()).await()
            prefs?.savePrivateAccessCode(broadcast.id, code)
            Result.success(code)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "private_codes")
            Result.failure(e)
        }
    }

    suspend fun regeneratePrivateCode(broadcast: Broadcast): Result<String> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val isAuthorizedManager = broadcast.hostUid == uid || runCatching {
            db.collection("admins").document(uid).get().await().exists()
        }.getOrDefault(false)
        if (!isAuthorizedManager) {
            return Result.failure(IllegalStateException("Only the host can regenerate the invite code."))
        }
        val oldCodes = listOfNotNull(
            prefs?.getPrivateAccessCode(broadcast.id),
            QrCodeUtils.derivePrivateCode("LIVE", broadcast.id, broadcast.hostUid)
        ).distinct()
        return try {
            oldCodes.forEach { oldCode ->
                runCatching {
                    val snap = db.collection("private_codes").document(oldCode).get().await()
                    if (snap.exists() && (snap.getString("hostUid") == broadcast.hostUid || isAuthorizedManager)) {
                        db.collection("private_codes").document(oldCode).delete().await()
                    }
                }
            }
            var newCode = QrCodeUtils.generateRandomCode("LIVE")
            repeat(3) {
                val existing = db.collection("private_codes").document(newCode).get().await()
                if (!existing.exists()) return@repeat
                newCode = QrCodeUtils.generateRandomCode("LIVE")
            }
            val privateCode = PrivateCode(
                targetType = "BROADCAST",
                targetId = broadcast.id,
                hostUid = broadcast.hostUid.ifBlank { uid },
                title = broadcast.title.ifBlank { "Private Stream" }
            )
            db.collection("private_codes").document(newCode).set(privateCode.toCreateMap()).await()
            prefs?.savePrivateAccessCode(broadcast.id, newCode)
            Result.success(newCode)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "private_codes")
            Result.failure(e)
        }
    }
}
