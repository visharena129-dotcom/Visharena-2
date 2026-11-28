package com.example.data.remote

import android.content.Context
import com.example.R
import com.example.data.model.AdminAnnouncement
import com.example.data.model.ArenaNotification
import com.example.data.model.Conversation
import com.example.data.model.DirectMessage
import com.example.data.model.Follow
import com.example.data.model.NotificationType
import com.example.data.model.PrivateAccount
import com.example.data.model.ProfileVisibility
import com.example.data.model.Team
import com.example.data.model.UserProfile
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Source
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.UUID

class UserCommunityRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String =
        auth.currentUser?.uid ?: throw IllegalStateException("User must be signed in with Google.")

    private suspend fun getDocumentResilient(docRef: DocumentReference): DocumentSnapshot? {
        val backoffMs = longArrayOf(800L, 1600L)
        for (attempt in 0..backoffMs.size) {
            try {
                return docRef.get().await()
            } catch (e: CancellationException) {
                throw e
            } catch (e: FirebaseFirestoreException) {
                val isOffline = e.code == FirebaseFirestoreException.Code.UNAVAILABLE ||
                    e.message?.contains("client is offline", ignoreCase = true) == true
                if (!isOffline) throw e
                if (attempt < backoffMs.size) {
                    delay(backoffMs[attempt])
                } else {
                    return runCatching { docRef.get(Source.CACHE).await() }.getOrNull()
                }
            }
        }
        return null
    }

    suspend fun ensureUserProfileInitialized(): Result<UserProfile> {
        val currentUser = auth.currentUser
            ?: return Result.failure(IllegalStateException("Not signed in"))
        val uid = currentUser.uid
        val userRef = db.collection("users").document(uid)
        val privateRef = userRef.collection("private").document("account")
        return try {
            val snap = getDocumentResilient(userRef)
                ?: return Result.success(
                    UserProfile(
                        userId = uid,
                        displayName = currentUser.displayName?.takeIf { it.isNotBlank() }
                            ?: currentUser.email?.substringBefore("@")
                            ?: "ArenaPlayer"
                    )
                )
            val profile = if (snap.exists()) {
                snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    ?: UserProfile(userId = uid)
            } else {
                val fallbackEmailName = currentUser.email?.substringBefore("@")?.takeIf { it.isNotBlank() }
                val baseName = (currentUser.displayName ?: fallbackEmailName ?: "ArenaPlayer").trim().ifBlank { "ArenaPlayer" }
                val cleanUsername = baseName.lowercase()
                    .replace(Regex("[^a-z0-9_]"), "_")
                    .take(18)
                    .padEnd(4, '0') + "_" + uid.take(4).lowercase()
                val newProfile = UserProfile(
                    userId = uid,
                    username = cleanUsername.take(28),
                    displayName = baseName.take(50),
                    bio = "Competitor, streamer & organizer on Vish Arena.",
                    avatarAssetId = "avatar_cyber_1",
                    gamingInterests = listOf("Battle Royale", "FPS", "MOBA"),
                    visibility = ProfileVisibility.PUBLIC.name
                )
                userRef.set(newProfile.toCreateMap()).await()
                newProfile.copy(id = uid)
            }

            val privSnap = getDocumentResilient(privateRef)
            if (privSnap != null && !privSnap.exists()) {
                val priv = PrivateAccount(
                    userId = uid,
                    email = currentUser.email.orEmpty()
                )
                privateRef.set(priv.toCreateMap()).await()
            }
            Result.success(profile)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, userRef.path)
            Result.failure(e)
        }
    }

    fun observeUserProfile(userId: String): Flow<UserProfile?> =
        db.collection("users").document(userId)
            .snapshots()
            .map { snap ->
                if (snap.exists()) snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                else null
            }

    fun observePrivateAccount(userId: String): Flow<PrivateAccount?> =
        db.collection("users").document(userId).collection("private").document("account")
            .snapshots()
            .map { snap ->
                if (snap.exists()) snap.toObject(PrivateAccount::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                else null
            }

    fun observePublicUsers(): Flow<List<UserProfile>> = flow {
        requireUserId()
        emitAll(
            db.collection("users")
                .whereEqualTo("visibility", ProfileVisibility.PUBLIC.name)
                .snapshots()
                .map { snap ->
                    snap.toObjects(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.followersCount }
                }
        )
    }

    suspend fun updateUserProfile(
        username: String,
        displayName: String,
        bio: String,
        avatarAssetId: String,
        photoUrl: String?,
        gamingInterests: List<String>,
        visibility: ProfileVisibility
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val cleanUsername = username.trim().take(30)
        val cleanDisplay = displayName.trim().take(50)
        if (cleanUsername.length < 3 || cleanDisplay.isEmpty()) {
            return Result.failure(IllegalArgumentException("Username (min 3 chars) and Display Name are required."))
        }
        val docRef = db.collection("users").document(uid)
        return try {
            val updates = mutableMapOf<String, Any>(
                "username" to cleanUsername,
                "displayName" to cleanDisplay,
                "bio" to bio.trim().take(250),
                "avatarAssetId" to avatarAssetId,
                "gamingInterests" to gamingInterests.take(10),
                "visibility" to visibility.name,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            updates["photoUrl"] = photoUrl?.take(500) ?: ""
            docRef.update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun updateNotificationPreferences(
        notifyTournaments: Boolean,
        notifyLive: Boolean,
        notifyTeams: Boolean,
        notifyFollows: Boolean
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val docRef = db.collection("users").document(uid).collection("private").document("account")
        return try {
            docRef.update(
                mapOf(
                    "notifyTournaments" to notifyTournaments,
                    "notifyLive" to notifyLive,
                    "notifyTeams" to notifyTeams,
                    "notifyFollows" to notifyFollows,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun syncFcmToken(token: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val cleanToken = token.trim().take(512)
        if (cleanToken.isBlank()) return Result.success(Unit)
        val docRef = db.collection("users").document(uid).collection("private").document("account")
        return try {
            val snap = getDocumentResilient(docRef) ?: return Result.success(Unit)
            if (snap.exists()) {
                docRef.update(
                    mapOf(
                        "fcmToken" to cleanToken,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                val priv = PrivateAccount(
                    userId = uid,
                    email = auth.currentUser?.email.orEmpty(),
                    fcmToken = cleanToken
                )
                docRef.set(priv.toCreateMap()).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun toggleBlockUser(targetUid: String, block: Boolean): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val docRef = db.collection("users").document(uid).collection("private").document("account")
        return try {
            val op = if (block) FieldValue.arrayUnion(targetUid) else FieldValue.arrayRemove(targetUid)
            docRef.update(mapOf("blockedUids" to op, "updatedAt" to FieldValue.serverTimestamp())).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docRef.path)
            Result.failure(e)
        }
    }

    fun observeFollowing(userId: String): Flow<List<Follow>> =
        db.collection("follows")
            .whereEqualTo("followerUid", userId)
            .snapshots()
            .map { it.toObjects(Follow::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }

    fun observeFollowers(userId: String): Flow<List<Follow>> =
        db.collection("follows")
            .whereEqualTo("targetUid", userId)
            .snapshots()
            .map { it.toObjects(Follow::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }

    suspend fun followUser(
        followerUsername: String,
        targetUid: String,
        targetUsername: String
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        if (uid == targetUid) return Result.failure(IllegalArgumentException("Cannot follow yourself"))
        val followId = "${uid}_$targetUid"
        val ref = db.collection("follows").document(followId)
        return try {
            val follow = Follow(
                followerUid = uid,
                targetUid = targetUid,
                followerUsername = followerUsername.ifBlank { "Player" },
                targetUsername = targetUsername.ifBlank { "Player" }
            )
            ref.set(follow.toCreateMap()).await()
            sendNotification(
                recipientUid = targetUid,
                type = NotificationType.FOLLOW,
                title = "New Follower",
                message = "$followerUsername started following you on Vish Arena.",
                refId = uid
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, ref.path)
            Result.failure(e)
        }
    }

    suspend fun unfollowUser(targetUid: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val ref = db.collection("follows").document("${uid}_$targetUid")
        return try {
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, ref.path)
            Result.failure(e)
        }
    }

    fun observeNotifications(userId: String): Flow<List<ArenaNotification>> =
        db.collection("users").document(userId).collection("notifications")
            .snapshots()
            .map { snap ->
                snap.toObjects(ArenaNotification::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
            }

    fun observeAdminAnnouncements(userId: String): Flow<List<AdminAnnouncement>> = flow {
        requireUserId()
        emitAll(
            db.collection("announcements")
                .whereEqualTo("active", true)
                .snapshots()
                .map { snap ->
                    snap.toObjects(AdminAnnouncement::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .filter { it.targetUid.isNullOrBlank() || it.targetUid == userId }
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
        )
    }

    fun observeIsAdmin(userId: String): Flow<Boolean> =
        db.collection("admins").document(userId)
            .snapshots()
            .map { it.exists() }
            .catch { emit(false) }

    suspend fun publishAdminAnnouncement(
        title: String,
        message: String,
        category: String = "GENERAL",
        priority: String = "HIGH",
        senderName: String = "Vish Arena Admin",
        targetUid: String? = null,
        refId: String? = null
    ): Result<String> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val cleanTitle = title.trim().take(100)
        val cleanMsg = message.trim().take(500)
        if (cleanTitle.isEmpty() || cleanMsg.isEmpty()) {
            return Result.failure(IllegalArgumentException("Title and message are required."))
        }
        val docRef = db.collection("announcements").document()
        return try {
            val announcement = AdminAnnouncement(
                title = cleanTitle,
                message = cleanMsg,
                category = category,
                priority = priority,
                active = true,
                targetUid = targetUid?.takeIf { it.isNotBlank() },
                senderUid = uid,
                senderName = senderName.ifBlank { "Vish Arena Admin" },
                refId = refId?.takeIf { it.isNotBlank() }
            )
            docRef.set(announcement.toCreateMap()).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun deactivateAdminAnnouncement(announcementId: String): Result<Unit> {
        requireUserId()
        val docRef = db.collection("announcements").document(announcementId)
        return try {
            docRef.update(
                mapOf(
                    "active" to false,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun markAllNotificationsRead(userId: String, notificationIds: List<String>): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        if (uid != userId) return Result.failure(IllegalStateException("User mismatch"))
        return try {
            val batch = db.batch()
            val col = db.collection("users").document(uid).collection("notifications")
            notificationIds.take(40).forEach { nid ->
                batch.update(col.document(nid), mapOf("readStatus" to true, "updatedAt" to FieldValue.serverTimestamp()))
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "users/$uid/notifications")
            Result.failure(e)
        }
    }

    suspend fun sendNotification(
        recipientUid: String,
        type: NotificationType,
        title: String,
        message: String,
        refId: String? = null
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val notifRef = db.collection("users").document(recipientUid).collection("notifications").document()
        return try {
            val notif = ArenaNotification(
                userId = recipientUid,
                senderUid = uid,
                type = type.name,
                title = title,
                message = message,
                readStatus = false,
                refId = refId
            )
            notifRef.set(notif.toCreateMap()).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, notifRef.path)
            Result.failure(e)
        }
    }

    fun observePublicTeams(): Flow<List<Team>> = flow {
        requireUserId()
        emitAll(
            db.collection("teams")
                .whereEqualTo("visibility", "PUBLIC")
                .snapshots()
                .map { snap ->
                    snap.toObjects(Team::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.wins }
                }
        )
    }

    fun observeMyTeams(userId: String): Flow<List<Team>> =
        db.collection("teams")
            .whereArrayContains("memberUids", userId)
            .snapshots()
            .map { it.toObjects(Team::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }

    fun observeTeamInvites(userId: String): Flow<List<Team>> =
        db.collection("teams")
            .whereArrayContains("invitedUids", userId)
            .snapshots()
            .map { it.toObjects(Team::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }

    suspend fun createTeam(
        name: String,
        tag: String,
        description: String,
        logoKey: String,
        leaderName: String
    ): Result<String> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val cleanName = name.trim().take(50)
        val cleanTag = tag.trim().uppercase().take(6)
        if (cleanName.length < 2 || cleanTag.length < 2) {
            return Result.failure(IllegalArgumentException("Team name (min 2) and tag (2-6 chars) required."))
        }
        val ref = db.collection("teams").document()
        return try {
            val team = Team(
                name = cleanName,
                tag = cleanTag,
                description = description.trim().take(400),
                logoKey = logoKey,
                visibility = "PUBLIC",
                leaderUid = uid,
                leaderName = leaderName.ifBlank { "Leader" },
                memberUids = listOf(uid),
                memberNames = listOf(leaderName.ifBlank { "Leader" }),
                invitedUids = emptyList()
            )
            ref.set(team.toCreateMap()).await()
            Result.success(ref.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, ref.path)
            Result.failure(e)
        }
    }

    suspend fun invitePlayerToTeam(teamId: String, teamName: String, targetUid: String): Result<Unit> {
        requireUserId()
        val ref = db.collection("teams").document(teamId)
        return try {
            ref.update(
                mapOf(
                    "invitedUids" to FieldValue.arrayUnion(targetUid),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            sendNotification(
                recipientUid = targetUid,
                type = NotificationType.TEAM,
                title = "Team Invitation",
                message = "You were invited to join $teamName!",
                refId = teamId
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, ref.path)
            Result.failure(e)
        }
    }

    suspend fun respondToTeamInvite(team: Team, accept: Boolean, myDisplayName: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val ref = db.collection("teams").document(team.id)
        return try {
            val newInvited = team.invitedUids.filterNot { it == uid }
            val newMembers = if (accept && uid !in team.memberUids) team.memberUids + uid else team.memberUids
            val newNames = if (accept && uid !in team.memberUids) team.memberNames + myDisplayName else team.memberNames
            ref.update(
                mapOf(
                    "memberUids" to newMembers.take(25),
                    "memberNames" to newNames.take(25),
                    "invitedUids" to newInvited.take(25),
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

    suspend fun removeTeamMember(team: Team, memberUid: String): Result<Unit> {
        requireUserId()
        val ref = db.collection("teams").document(team.id)
        return try {
            val idx = team.memberUids.indexOf(memberUid)
            if (idx < 0 || memberUid == team.leaderUid) {
                return Result.failure(IllegalArgumentException("Cannot remove team leader"))
            }
            val updatedUids = team.memberUids.toMutableList().apply { removeAt(idx) }
            val updatedNames = team.memberNames.toMutableList().apply {
                if (idx < size) removeAt(idx)
            }
            ref.update(
                mapOf(
                    "memberUids" to updatedUids,
                    "memberNames" to updatedNames,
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

    fun observeConversations(userId: String): Flow<List<Conversation>> =
        db.collection("conversations")
            .whereArrayContains("participantUids", userId)
            .snapshots()
            .map { snap ->
                snap.toObjects(Conversation::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.updatedAt ?: Timestamp(0, 0) }
            }

    fun observeMessages(conversationId: String, userId: String): Flow<List<DirectMessage>> =
        db.collection("conversations").document(conversationId).collection("messages")
            .whereArrayContains("participantUids", userId)
            .snapshots()
            .map { snap ->
                snap.toObjects(DirectMessage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedBy { it.createdAt ?: Timestamp(0, 0) }
            }

    suspend fun openOrCreateConversation(
        myName: String,
        otherUid: String,
        otherName: String
    ): Result<String> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val sorted = listOf(uid, otherUid).sorted()
        val convId = "${sorted[0]}_${sorted[1]}"
        val ref = db.collection("conversations").document(convId)
        return try {
            val snap = ref.get().await()
            if (!snap.exists()) {
                val conv = Conversation(
                    participantUids = sorted,
                    participantNames = mapOf(uid to myName, otherUid to otherName),
                    lastMessage = "",
                    lastSenderUid = uid
                )
                ref.set(conv.toCreateMap()).await()
            }
            Result.success(convId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, ref.path)
            Result.failure(e)
        }
    }

    suspend fun sendDirectMessage(
        conversation: Conversation,
        senderName: String,
        text: String
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val cleanText = text.trim().take(500)
        if (cleanText.isEmpty()) return Result.failure(IllegalArgumentException("Message cannot be empty"))
        val convRef = db.collection("conversations").document(conversation.id)
        val msgRef = convRef.collection("messages").document()
        return try {
            val msg = DirectMessage(
                senderUid = uid,
                senderName = senderName.ifBlank { "Player" },
                text = cleanText,
                participantUids = conversation.participantUids,
                readBy = listOf(uid)
            )
            val batch = db.batch()
            batch.set(msgRef, msg.toCreateMap())
            batch.update(
                convRef,
                mapOf(
                    "lastMessage" to cleanText.take(300),
                    "lastSenderUid" to uid,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            val recipientUid = conversation.participantUids.firstOrNull { it != uid }
            if (!recipientUid.isNullOrBlank()) {
                runCatching {
                    sendNotification(
                        recipientUid = recipientUid,
                        type = NotificationType.SYSTEM,
                        title = "Message from ${senderName.ifBlank { "Player" }}",
                        message = cleanText.take(180),
                        refId = conversation.id
                    )
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, msgRef.path)
            Result.failure(e)
        }
    }

    suspend fun submitReport(
        targetType: String,
        targetId: String,
        reason: String,
        details: String
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val ref = db.collection("reports").document(UUID.randomUUID().toString().replace("-", ""))
        return try {
            val payload = mapOf(
                "reporterUid" to uid,
                "targetType" to targetType,
                "targetId" to targetId.take(128),
                "reason" to reason.trim().take(80).ifBlank { "Inappropriate behavior" },
                "details" to details.trim().take(500),
                "status" to "SUBMITTED",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            ref.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, ref.path)
            Result.failure(e)
        }
    }
}
