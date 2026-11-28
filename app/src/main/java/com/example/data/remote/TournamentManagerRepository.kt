package com.example.data.remote

import android.content.Context
import com.example.R
import com.example.data.local.ArenaPreferences
import com.example.data.model.ApprovalMode
import com.example.data.model.CompetitionType
import com.example.data.model.ContentVisibility
import com.example.data.model.DisputeStatus
import com.example.data.model.Follow
import com.example.data.model.Game
import com.example.data.model.MatchDispute
import com.example.data.model.MatchStatus
import com.example.data.model.NotificationType
import com.example.data.model.OrganizerActivationMode
import com.example.data.model.OrganizerProfile
import com.example.data.model.OrganizerStatus
import com.example.data.model.PlatformSettings
import com.example.data.model.PrivateCode
import com.example.data.model.RegistrationMethod
import com.example.data.model.RegistrationStatus
import com.example.data.model.Team
import com.example.data.model.Tournament
import com.example.data.model.TournamentAnnouncement
import com.example.data.model.TournamentChatMessage
import com.example.data.model.TournamentFormat
import com.example.data.model.TournamentMatch
import com.example.data.model.TournamentRegistration
import com.example.data.model.TournamentStatus
import com.example.data.model.TournamentVisibility
import com.example.data.model.UserProfile
import com.example.data.model.safeEnumValueOf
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
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.UUID

class TournamentManagerRepository(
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

    fun isEmailVerified(): Boolean = auth.currentUser?.isEmailVerified ?: false

    fun observeMyOrganizerProfile(userId: String): Flow<OrganizerProfile?> =
        db.collection("organizer_profiles").document(userId)
            .snapshots()
            .map { snap ->
                if (snap.exists()) {
                    snap.toObject(OrganizerProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                } else {
                    null
                }
            }

    fun observeAllOrganizerProfiles(): Flow<List<OrganizerProfile>> =
        db.collection("organizer_profiles")
            .snapshots()
            .map { snap ->
                snap.toObjects(OrganizerProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.updatedAt ?: Timestamp(0, 0) }
            }
            .catch { emit(emptyList()) }

    fun observeOrganizerPolicy(): Flow<PlatformSettings> =
        db.collection("platform_settings").document("organizer_policy")
            .snapshots()
            .map { snap ->
                if (snap.exists()) {
                    snap.toObject(PlatformSettings::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        ?: PlatformSettings()
                } else {
                    PlatformSettings()
                }
            }
            .catch { emit(PlatformSettings()) }

    suspend fun updateOrganizerPolicy(
        mode: OrganizerActivationMode,
        requireVerifiedEmail: Boolean
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val ref = db.collection("platform_settings").document("organizer_policy")
        return try {
            val snap = ref.get().await()
            if (snap.exists()) {
                ref.update(
                    mapOf(
                        "activationMode" to mode.name,
                        "requireVerifiedEmail" to requireVerifiedEmail,
                        "updatedByUid" to uid,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                ref.set(
                    PlatformSettings(
                        activationMode = mode.name,
                        requireVerifiedEmail = requireVerifiedEmail,
                        updatedByUid = uid
                    ).toCreateMap()
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, ref.path)
            Result.failure(e)
        }
    }

    suspend fun submitSelfActivation(
        userProfile: UserProfile,
        organizerBio: String,
        country: String,
        contactEmail: String,
        contactPhone: String,
        acceptedTerms: Boolean,
        acceptedRules: Boolean
    ): Result<OrganizerStatus> {
        val currentUser = auth.currentUser ?: return Result.failure(IllegalStateException("Not signed in"))
        val uid = currentUser.uid
        if (!acceptedTerms || !acceptedRules) {
            return Result.failure(IllegalArgumentException("You must accept organizer terms and tournament rules."))
        }
        if (contactEmail.trim().length < 5 || !contactEmail.contains("@")) {
            return Result.failure(IllegalArgumentException("Enter a valid contact email address."))
        }
        val policyRef = db.collection("platform_settings").document("organizer_policy")
        val orgRef = db.collection("organizer_profiles").document(uid)
        return try {
            val policySnap = runCatching { policyRef.get().await() }.getOrNull()
            val policy = if (policySnap != null && policySnap.exists()) {
                policySnap.toObject(PlatformSettings::class.java) ?: PlatformSettings()
            } else {
                PlatformSettings()
            }
            val mode = safeEnumValueOf(policy.activationMode, OrganizerActivationMode.AUTOMATIC)
            if (mode == OrganizerActivationMode.INVITE_ONLY) {
                return Result.failure(IllegalStateException("Organizer activation is currently invite-only by Super Admin."))
            }
            if (policy.requireVerifiedEmail && !currentUser.isEmailVerified) {
                return Result.failure(IllegalStateException("Verified email is required before activating Tournament Manager."))
            }
            val targetStatus = if (mode == OrganizerActivationMode.AUTOMATIC) {
                OrganizerStatus.ACTIVE
            } else {
                OrganizerStatus.PENDING
            }
            val profile = OrganizerProfile(
                userId = uid,
                username = userProfile.username.ifBlank { "org_${uid.take(6)}" },
                displayName = userProfile.displayName.ifBlank { "Tournament Manager" },
                photoUrl = userProfile.photoUrl,
                avatarAssetId = userProfile.avatarAssetId,
                organizerBio = organizerBio.trim().take(400),
                country = country.trim().take(60),
                contactEmail = contactEmail.trim().take(160),
                contactPhone = contactPhone.trim().take(40),
                status = targetStatus.name,
                acceptedTerms = true,
                acceptedRules = true
            )
            orgRef.set(profile.toCreateMap()).await()
            Result.success(targetStatus)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, orgRef.path)
            Result.failure(e)
        }
    }

    suspend fun updateOrganizerProfileAndSettings(
        profile: OrganizerProfile
    ): Result<Unit> {
        val uid = requireUserId()
        val ref = db.collection("organizer_profiles").document(uid)
        return try {
            val updates = mutableMapOf<String, Any>(
                "username" to profile.username.trim().take(30).ifBlank { "organizer" },
                "displayName" to profile.displayName.trim().take(50).ifBlank { "Organizer" },
                "avatarAssetId" to profile.avatarAssetId.take(80),
                "organizerBio" to profile.organizerBio.trim().take(400),
                "country" to profile.country.trim().take(60),
                "contactEmail" to profile.contactEmail.trim().take(160),
                "contactPhone" to profile.contactPhone.trim().take(40),
                "defaultFormat" to profile.defaultFormat,
                "defaultCompetitionType" to profile.defaultCompetitionType,
                "defaultRegMethod" to profile.defaultRegMethod,
                "defaultApprovalMode" to profile.defaultApprovalMode,
                "defaultVisibility" to profile.defaultVisibility,
                "defaultMaxParticipants" to profile.defaultMaxParticipants.coerceIn(0L, 256L),
                "defaultMatchIntervalMinutes" to profile.defaultMatchIntervalMinutes.coerceIn(5L, 1440L),
                "notifyOrganizerAlerts" to profile.notifyOrganizerAlerts,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (!profile.photoUrl.isNullOrBlank()) {
                updates["photoUrl"] = profile.photoUrl.take(500)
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

    suspend fun adminAssignOrganizerRole(
        targetUser: UserProfile,
        status: OrganizerStatus,
        assignTournamentId: String? = null
    ): Result<Unit> {
        val adminUid = requireUserId()
        val orgRef = db.collection("organizer_profiles").document(targetUser.userId)
        return try {
            val existing = orgRef.get().await()
            val cleanTourneyId = assignTournamentId?.trim()?.takeIf { it.isNotBlank() }
            if (existing.exists()) {
                val currentAssigned = existing.get("assignedTournamentIds") as? List<*>
                val updatedIds = (currentAssigned?.mapNotNull { it as? String }.orEmpty() + listOfNotNull(cleanTourneyId)).distinct()
                orgRef.update(
                    mapOf(
                        "status" to status.name,
                        "assignedByUid" to adminUid,
                        "assignedTournamentIds" to updatedIds.take(50),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                val created = OrganizerProfile(
                    userId = targetUser.userId,
                    username = targetUser.username.ifBlank { "org_${targetUser.userId.take(6)}" },
                    displayName = targetUser.displayName.ifBlank { "Organizer" },
                    photoUrl = targetUser.photoUrl,
                    avatarAssetId = targetUser.avatarAssetId,
                    organizerBio = targetUser.bio.take(400),
                    status = status.name,
                    acceptedTerms = true,
                    acceptedRules = true,
                    assignedByUid = adminUid,
                    assignedTournamentIds = listOfNotNull(cleanTourneyId)
                )
                orgRef.set(created.toCreateMap()).await()
            }
            if (cleanTourneyId != null) {
                runCatching {
                    db.collection("tournaments").document(cleanTourneyId).update(
                        mapOf(
                            "assignedManagerUids" to FieldValue.arrayUnion(targetUser.userId),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            }
            val (title, msg) = when (status) {
                OrganizerStatus.ACTIVE -> "Tournament Manager Role Activated" to "You have been appointed as an active Tournament Manager on Vish Arena."
                OrganizerStatus.RESTRICTED -> "Organizer Role Restricted" to "Your organizer permissions have been restricted by Super Admin."
                OrganizerStatus.SUSPENDED -> "Organizer Role Suspended" to "Your organizer privileges have been temporarily suspended."
                OrganizerStatus.REVOKED -> "Organizer Role Revoked" to "Your Tournament Manager privileges have been revoked."
                OrganizerStatus.PENDING -> "Organizer Status Pending" to "Your Tournament Manager application is pending review."
            }
            sendUserNotification(
                recipientUid = targetUser.userId,
                senderUid = adminUid,
                type = NotificationType.ADMIN,
                title = title,
                message = msg,
                refId = cleanTourneyId
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, orgRef.path)
            Result.failure(e)
        }
    }

    fun observeAssignedManagerTournaments(userId: String): Flow<List<Tournament>> =
        db.collection("tournaments")
            .whereArrayContains("assignedManagerUids", userId)
            .snapshots()
            .map { snap ->
                snap.toObjects(Tournament::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
            }
            .catch { emit(emptyList()) }

    suspend fun createExtendedTournament(
        hostUsername: String,
        title: String,
        game: Game,
        description: String,
        coverKey: String,
        posterKey: String,
        format: TournamentFormat,
        competitionType: CompetitionType,
        registrationMethod: RegistrationMethod,
        approvalMode: ApprovalMode,
        visibility: TournamentVisibility,
        initialStatus: TournamentStatus,
        maxParticipants: Long,
        minTeamSize: Long,
        maxTeamSize: Long,
        waitlistEnabled: Boolean,
        startDateMillis: Long,
        endDateMillis: Long,
        registrationOpenMillis: Long,
        registrationDeadlineMillis: Long,
        matchIntervalMinutes: Long,
        timezoneId: String,
        contactInfo: String,
        rulesText: String,
        prizeDetails: String
    ): Result<Pair<String, String?>> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val cleanTitle = title.trim().take(80)
        if (cleanTitle.length < 3) {
            return Result.failure(IllegalArgumentException("Tournament title must be at least 3 characters."))
        }
        val docRef = db.collection("tournaments").document()
        return try {
            val tournament = Tournament(
                hostUid = uid,
                hostUsername = hostUsername.ifBlank { "Organizer" },
                title = cleanTitle,
                gameId = game.id,
                gameName = game.name,
                description = description.trim().take(800),
                coverKey = coverKey,
                posterKey = posterKey.trim().take(500),
                format = format.name,
                competitionType = competitionType.name,
                registrationMethod = registrationMethod.name,
                approvalMode = approvalMode.name,
                visibility = visibility.name,
                maxParticipants = maxParticipants.coerceIn(0L, 256L),
                minTeamSize = minTeamSize.coerceIn(1L, 25L),
                maxTeamSize = maxOf(minTeamSize, maxTeamSize).coerceIn(1L, 25L),
                waitlistEnabled = waitlistEnabled,
                participantCount = 0L,
                startDateMillis = startDateMillis.coerceAtLeast(1L),
                endDateMillis = endDateMillis.coerceAtLeast(0L),
                registrationOpenMillis = registrationOpenMillis.coerceAtLeast(0L),
                registrationDeadlineMillis = registrationDeadlineMillis.coerceAtLeast(1L),
                matchIntervalMinutes = matchIntervalMinutes.coerceIn(5L, 1440L),
                timezoneId = timezoneId.trim().ifBlank { "UTC" }.take(60),
                contactInfo = contactInfo.trim().take(160),
                rulesText = rulesText.trim().take(1000),
                prizeDetails = prizeDetails.trim().take(200),
                status = initialStatus.name,
                likesCount = 0L,
                authorizedUids = listOf(uid)
            )
            docRef.set(tournament.toCreateMap()).await()
            runCatching {
                db.collection("organizer_profiles").document(uid).update(
                    mapOf(
                        "tournamentsCreatedCount" to FieldValue.increment(1L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            var accessCode: String? = null
            if (visibility == TournamentVisibility.PRIVATE) {
                val code = QrCodeUtils.derivePrivateCode("TRN", docRef.id, uid)
                val privateCode = PrivateCode(
                    targetType = "TOURNAMENT",
                    targetId = docRef.id,
                    hostUid = uid,
                    title = cleanTitle,
                    tournamentId = docRef.id
                )
                db.collection("private_codes").document(code).set(privateCode.toCreateMap()).await()
                prefs?.savePrivateAccessCode(docRef.id, code)
                accessCode = code
            } else if (visibility == TournamentVisibility.PUBLIC &&
                (initialStatus == TournamentStatus.UPCOMING || initialStatus == TournamentStatus.ONGOING)
            ) {
                runCatching {
                    val followerUids = db.collection("follows")
                        .whereEqualTo("targetUid", uid)
                        .get()
                        .await()
                        .toObjects(Follow::class.java)
                        .map { it.followerUid }
                        .distinct()
                        .take(40)
                    val titleText = if (initialStatus == TournamentStatus.ONGOING) {
                        "Tournament Started: $cleanTitle"
                    } else {
                        "New Tournament: $cleanTitle"
                    }
                    val bodyText = if (initialStatus == TournamentStatus.ONGOING) {
                        "@${hostUsername.ifBlank { "Organizer" }} started a live ${game.name} tournament!"
                    } else {
                        "@${hostUsername.ifBlank { "Organizer" }} opened ${game.name} registrations!"
                    }
                    followerUids.forEach { followerUid ->
                        sendUserNotification(
                            recipientUid = followerUid,
                            senderUid = uid,
                            type = NotificationType.TOURNAMENT,
                            title = titleText,
                            message = bodyText,
                            refId = docRef.id
                        )
                    }
                }
            }
            Result.success(docRef.id to accessCode)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun updateTournamentConfiguration(
        tournament: Tournament,
        title: String,
        description: String,
        coverKey: String,
        posterKey: String,
        format: TournamentFormat,
        competitionType: CompetitionType,
        registrationMethod: RegistrationMethod,
        approvalMode: ApprovalMode,
        visibility: TournamentVisibility,
        status: TournamentStatus,
        maxParticipants: Long,
        minTeamSize: Long,
        maxTeamSize: Long,
        waitlistEnabled: Boolean,
        startDateMillis: Long,
        endDateMillis: Long,
        registrationOpenMillis: Long,
        registrationDeadlineMillis: Long,
        matchIntervalMinutes: Long,
        timezoneId: String,
        contactInfo: String,
        rulesText: String,
        prizeDetails: String
    ): Result<Unit> {
        val uid = requireUserId()
        val ref = db.collection("tournaments").document(tournament.id)
        return try {
            val updates = mapOf(
                "title" to title.trim().take(80),
                "description" to description.trim().take(800),
                "coverKey" to coverKey,
                "posterKey" to posterKey.trim().take(500),
                "format" to format.name,
                "competitionType" to competitionType.name,
                "registrationMethod" to registrationMethod.name,
                "approvalMode" to approvalMode.name,
                "visibility" to visibility.name,
                "status" to status.name,
                "maxParticipants" to maxParticipants.coerceIn(0L, 256L),
                "minTeamSize" to minTeamSize.coerceIn(1L, 25L),
                "maxTeamSize" to maxOf(minTeamSize, maxTeamSize).coerceIn(1L, 25L),
                "waitlistEnabled" to waitlistEnabled,
                "startDateMillis" to startDateMillis.coerceAtLeast(1L),
                "endDateMillis" to endDateMillis.coerceAtLeast(0L),
                "registrationOpenMillis" to registrationOpenMillis.coerceAtLeast(0L),
                "registrationDeadlineMillis" to registrationDeadlineMillis.coerceAtLeast(1L),
                "matchIntervalMinutes" to matchIntervalMinutes.coerceIn(5L, 1440L),
                "timezoneId" to timezoneId.trim().ifBlank { "UTC" }.take(60),
                "contactInfo" to contactInfo.trim().take(160),
                "rulesText" to rulesText.trim().take(1000),
                "prizeDetails" to prizeDetails.trim().take(200),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            ref.update(updates).await()
            if (visibility == TournamentVisibility.PRIVATE) {
                val code = prefs?.getPrivateAccessCode(tournament.id)
                    ?: QrCodeUtils.derivePrivateCode("TRN", tournament.id, tournament.hostUid)
                runCatching {
                    val snap = db.collection("private_codes").document(code).get().await()
                    if (!snap.exists()) {
                        db.collection("private_codes").document(code).set(
                            PrivateCode(
                                targetType = "TOURNAMENT",
                                targetId = tournament.id,
                                hostUid = uid,
                                title = title.trim().take(100),
                                tournamentId = tournament.id
                            ).toCreateMap()
                        ).await()
                    }
                }
            }
            if (status == TournamentStatus.COMPLETED && tournament.status != TournamentStatus.COMPLETED.name) {
                runCatching {
                    db.collection("organizer_profiles").document(tournament.hostUid).update(
                        mapOf(
                            "completedTournamentsCount" to FieldValue.increment(1L),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            }
            val startedNow = status == TournamentStatus.ONGOING && tournament.status != TournamentStatus.ONGOING.name
            val startTimeChanged = startDateMillis.coerceAtLeast(1L) != tournament.startDateMillis &&
                status in listOf(TournamentStatus.UPCOMING, TournamentStatus.ONGOING, TournamentStatus.PAUSED)
            if (startedNow || startTimeChanged) {
                runCatching {
                    val recipientUids = resolveTournamentMemberUids(
                        tournamentId = tournament.id,
                        hostUid = tournament.hostUid,
                        includePending = startedNow
                    )
                    val cleanName = title.trim().ifBlank { tournament.title }
                    val notifTitle = if (startedNow) {
                        "Tournament Started: $cleanName"
                    } else {
                        "Schedule Updated: $cleanName"
                    }
                    val notifBody = if (startedNow) {
                        "Competition is now LIVE! Check your bracket and match times."
                    } else {
                        "Tournament start time moved to ${formatScheduleTime(startDateMillis, timezoneId)}."
                    }
                    recipientUids.forEach { targetUid ->
                        sendUserNotification(
                            recipientUid = targetUid,
                            senderUid = uid,
                            type = NotificationType.TOURNAMENT,
                            title = notifTitle,
                            message = notifBody,
                            refId = tournament.id
                        )
                    }
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, ref.path)
            Result.failure(e)
        }
    }

    suspend fun updateTournamentModeration(
        tournamentId: String,
        chatEnabled: Boolean,
        chatCompetitorsOnly: Boolean,
        mutedUids: List<String>
    ): Result<Unit> {
        requireUserId()
        val ref = db.collection("tournaments").document(tournamentId)
        return try {
            ref.update(
                mapOf(
                    "chatEnabled" to chatEnabled,
                    "chatCompetitorsOnly" to chatCompetitorsOnly,
                    "mutedUids" to mutedUids.distinct().take(200),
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

    fun observeTournamentRegistrations(tournamentId: String, hostUid: String): Flow<List<TournamentRegistration>> =
        db.collection("tournaments").document(tournamentId).collection("registrations")
            .whereEqualTo("hostUid", hostUid)
            .snapshots()
            .map { snap ->
                snap.toObjects(TournamentRegistration::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
            }
            .catch { emit(emptyList()) }

    suspend fun updateRegistrationDetails(
        tournamentId: String,
        registration: TournamentRegistration,
        newStatus: RegistrationStatus? = null,
        assignedNumber: String? = null,
        groupName: String? = null,
        eligibilityVerified: Boolean? = null,
        infoRequestNote: String? = null,
        rosterNames: List<String>? = null
    ): Result<Unit> {
        val uid = requireUserId()
        val tourneyRef = db.collection("tournaments").document(tournamentId)
        val regRef = tourneyRef.collection("registrations").document(registration.id)
        return try {
            val updates = mutableMapOf<String, Any>("updatedAt" to FieldValue.serverTimestamp())
            if (newStatus != null) updates["status"] = newStatus.name
            if (assignedNumber != null) updates["assignedNumber"] = assignedNumber.trim().take(20)
            if (groupName != null) updates["groupName"] = groupName.trim().take(40)
            if (eligibilityVerified != null) updates["eligibilityVerified"] = eligibilityVerified
            if (infoRequestNote != null) updates["infoRequestNote"] = infoRequestNote.trim().take(300)
            if (rosterNames != null) updates["rosterNames"] = rosterNames.take(10)

            regRef.update(updates).await()

            val wasApproved = registration.status == RegistrationStatus.APPROVED.name
            val nowApproved = (newStatus ?: safeEnumValueOf(registration.status, RegistrationStatus.PENDING)) == RegistrationStatus.APPROVED
            if (!wasApproved && nowApproved) {
                tourneyRef.update(
                    mapOf("participantCount" to FieldValue.increment(1L), "updatedAt" to FieldValue.serverTimestamp())
                ).await()
            } else if (wasApproved && newStatus != null && !nowApproved) {
                runCatching {
                    val current = tourneyRef.get().await().getLong("participantCount") ?: 0L
                    tourneyRef.update(
                        mapOf("participantCount" to (current - 1L).coerceAtLeast(0L), "updatedAt" to FieldValue.serverTimestamp())
                    ).await()
                }
            }

            if (newStatus != null || !infoRequestNote.isNullOrBlank()) {
                runCatching {
                    val title = tourneyRef.get().await().getString("title") ?: "Tournament"
                    val msg = when {
                        !infoRequestNote.isNullOrBlank() -> "Organizer requested info: ${infoRequestNote.trim()}"
                        newStatus == RegistrationStatus.APPROVED -> "Your entry (${registration.teamName ?: registration.applicantName}) is approved!"
                        newStatus == RegistrationStatus.WAITLISTED -> "You have been placed on the waitlist."
                        newStatus == RegistrationStatus.DISQUALIFIED -> "Entry disqualified by tournament manager."
                        newStatus == RegistrationStatus.REJECTED -> "Registration was declined by the organizer."
                        else -> "Registration status updated to ${newStatus?.name}."
                    }
                    sendUserNotification(
                        recipientUid = registration.applicantUid,
                        senderUid = uid,
                        type = NotificationType.TOURNAMENT,
                        title = "Registration: $title",
                        message = msg,
                        refId = tournamentId
                    )
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, regRef.path)
            Result.failure(e)
        }
    }

    suspend fun checkInRegistration(
        tournamentId: String,
        rawPassOrQuery: String,
        checkedIn: Boolean = true
    ): Result<TournamentRegistration> {
        requireUserId()
        val parsed = QrCodeUtils.extractEventPass(rawPassOrQuery)
            ?: return Result.failure(IllegalArgumentException("Invalid or empty event pass."))
        if (!parsed.tournamentId.isNullOrBlank() && parsed.tournamentId != tournamentId) {
            return Result.failure(IllegalArgumentException("This event pass belongs to a different tournament."))
        }
        val key = parsed.registrationKey
        val tourneyRef = db.collection("tournaments").document(tournamentId)
        val regsCol = tourneyRef.collection("registrations")
        return try {
            val tourneySnap = tourneyRef.get().await()
            val hostUid = tourneySnap.getString("hostUid").orEmpty()
            val allRegs = if (hostUid.isNotBlank()) {
                regsCol.whereEqualTo("hostUid", hostUid).get().await()
                    .toObjects(TournamentRegistration::class.java)
            } else {
                val direct = regsCol.document(key).get().await()
                listOfNotNull(direct.toObject(TournamentRegistration::class.java))
            }

            val matched = allRegs.firstOrNull { reg ->
                reg.id.equals(key, ignoreCase = true) ||
                    reg.applicantUid.equals(key, ignoreCase = true) ||
                    reg.teamId.equals(key, ignoreCase = true) ||
                    (!reg.assignedNumber.isNullOrBlank() && reg.assignedNumber.equals(key, ignoreCase = true))
            } ?: allRegs.firstOrNull { reg ->
                reg.applicantName.equals(key, ignoreCase = true) ||
                    (!reg.teamName.isNullOrBlank() && reg.teamName.equals(key, ignoreCase = true))
            } ?: return Result.failure(IllegalArgumentException("No registration found for pass \"$key\"."))

            if (matched.status in listOf(
                    RegistrationStatus.REJECTED.name,
                    RegistrationStatus.CANCELLED.name,
                    RegistrationStatus.WITHDRAWN.name,
                    RegistrationStatus.DISQUALIFIED.name
                )
            ) {
                return Result.failure(IllegalStateException("Entry is ${matched.status} and cannot check in."))
            }

            val nowMs = if (checkedIn) System.currentTimeMillis() else 0L
            regsCol.document(matched.id).update(
                mapOf(
                    "checkedIn" to checkedIn,
                    "checkedInAtMillis" to nowMs,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            Result.success(matched.copy(checkedIn = checkedIn, checkedInAtMillis = nowMs))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, regsCol.path)
            Result.failure(e)
        }
    }

    suspend fun createManualMatch(
        tournament: Tournament,
        roundNumber: Long,
        groupName: String,
        participantAId: String,
        participantAName: String,
        participantBId: String,
        participantBName: String,
        scheduledTimeMillis: Long,
        matchNumber: Long
    ): Result<String> {
        val uid = requireUserId()
        val tourneyRef = db.collection("tournaments").document(tournament.id)
        val matchRef = tourneyRef.collection("matches").document()
        val matchVisibility = if (tournament.visibility == ContentVisibility.PRIVATE.name) {
            ContentVisibility.PRIVATE.name
        } else {
            ContentVisibility.PUBLIC.name
        }
        return try {
            val match = TournamentMatch(
                tournamentId = tournament.id,
                hostUid = tournament.hostUid,
                visibility = matchVisibility,
                authorizedUids = tournament.authorizedUids,
                roundNumber = roundNumber.coerceIn(1L, 32L),
                groupName = groupName.trim().ifBlank { "Round $roundNumber" }.take(40),
                participantAId = participantAId,
                participantAName = participantAName.trim().take(60),
                participantBId = participantBId,
                participantBName = participantBName.trim().take(60),
                status = MatchStatus.SCHEDULED.name,
                scheduledTimeMillis = scheduledTimeMillis.coerceAtLeast(0L),
                matchNumber = matchNumber.coerceIn(1L, 9999L)
            )
            matchRef.set(match.toCreateMap()).await()
            runCatching {
                val targetUids = resolveTournamentMemberUids(
                    tournamentId = tournament.id,
                    hostUid = tournament.hostUid,
                    participantFilterIds = setOf(participantAId, participantBId).filter { it.isNotBlank() }.toSet(),
                    includePending = true
                )
                val timeText = formatScheduleTime(match.scheduledTimeMillis, tournament.timezoneId)
                targetUids.forEach { targetUid ->
                    sendUserNotification(
                        recipientUid = targetUid,
                        senderUid = uid,
                        type = NotificationType.TOURNAMENT,
                        title = "Match Scheduled: ${match.participantAName} vs ${match.participantBName}",
                        message = "${tournament.title} (${match.groupName} • Round ${match.roundNumber}) at $timeText.",
                        refId = tournament.id
                    )
                }
            }
            Result.success(matchRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, matchRef.path)
            Result.failure(e)
        }
    }

    suspend fun updateMatchScheduleAndDetails(
        tournamentId: String,
        matchId: String,
        scheduledTimeMillis: Long,
        status: MatchStatus,
        announcement: String,
        roundNumber: Long,
        groupName: String,
        participantAId: String,
        participantAName: String,
        participantBId: String,
        participantBName: String
    ): Result<Unit> {
        val uid = requireUserId()
        val tourneyRef = db.collection("tournaments").document(tournamentId)
        val matchRef = tourneyRef.collection("matches").document(matchId)
        val cleanScheduleMs = scheduledTimeMillis.coerceAtLeast(0L)
        val cleanRound = roundNumber.coerceIn(1L, 32L)
        val cleanGroup = groupName.trim().take(40)
        val cleanAName = participantAName.trim().take(60)
        val cleanBName = participantBName.trim().take(60)
        val cleanAnnouncement = announcement.trim().take(300)
        return try {
            val previousMatch = runCatching {
                matchRef.get().await().toObject(TournamentMatch::class.java)
            }.getOrNull()
            val tournament = runCatching {
                tourneyRef.get().await().toObject(Tournament::class.java)
            }.getOrNull()

            matchRef.update(
                mapOf(
                    "scheduledTimeMillis" to cleanScheduleMs,
                    "status" to status.name,
                    "announcement" to cleanAnnouncement,
                    "roundNumber" to cleanRound,
                    "groupName" to cleanGroup,
                    "participantAId" to participantAId,
                    "participantAName" to cleanAName,
                    "participantBId" to participantBId,
                    "participantBName" to cleanBName,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            val timeChanged = previousMatch == null || previousMatch.scheduledTimeMillis != cleanScheduleMs
            val statusChanged = previousMatch == null || previousMatch.status != status.name
            val slotChanged = previousMatch == null ||
                previousMatch.roundNumber != cleanRound ||
                previousMatch.groupName != cleanGroup
            val participantChanged = previousMatch == null ||
                previousMatch.participantAId != participantAId ||
                previousMatch.participantBId != participantBId

            if (timeChanged || statusChanged || slotChanged || participantChanged || cleanAnnouncement.isNotBlank()) {
                runCatching {
                    val filterIds = buildSet {
                        if (participantAId.isNotBlank()) add(participantAId)
                        if (participantBId.isNotBlank()) add(participantBId)
                        previousMatch?.participantAId?.takeIf { it.isNotBlank() }?.let(::add)
                        previousMatch?.participantBId?.takeIf { it.isNotBlank() }?.let(::add)
                    }
                    val targetUids = resolveTournamentMemberUids(
                        tournamentId = tournamentId,
                        hostUid = tournament?.hostUid ?: previousMatch?.hostUid.orEmpty(),
                        participantFilterIds = filterIds,
                        includePending = true
                    )
                    val timeStr = formatScheduleTime(cleanScheduleMs, tournament?.timezoneId ?: "UTC")
                    val tourneyTitle = tournament?.title?.ifBlank { "Tournament" } ?: "Tournament"
                    val notifTitle = when {
                        status == MatchStatus.POSTPONED -> "Match Postponed: $cleanAName vs $cleanBName"
                        status == MatchStatus.CANCELLED -> "Match Cancelled: $cleanAName vs $cleanBName"
                        timeChanged || slotChanged -> "Match Schedule Changed: $cleanAName vs $cleanBName"
                        status == MatchStatus.READY -> "Match Lobby Ready: $cleanAName vs $cleanBName"
                        else -> "Match Update: $cleanAName vs $cleanBName"
                    }
                    val baseMsg = when {
                        status == MatchStatus.POSTPONED -> "$tourneyTitle ($cleanGroup R$cleanRound) postponed • New time: $timeStr."
                        status == MatchStatus.CANCELLED -> "$tourneyTitle ($cleanGroup R$cleanRound) has been cancelled."
                        timeChanged || slotChanged -> "$tourneyTitle ($cleanGroup R$cleanRound) rescheduled to $timeStr."
                        else -> "$tourneyTitle ($cleanGroup R$cleanRound) is now ${status.name} ($timeStr)."
                    }
                    val fullMsg = if (cleanAnnouncement.isNotBlank()) "$baseMsg $cleanAnnouncement" else baseMsg
                    targetUids.forEach { targetUid ->
                        sendUserNotification(
                            recipientUid = targetUid,
                            senderUid = uid,
                            type = NotificationType.TOURNAMENT,
                            title = notifTitle,
                            message = fullMsg,
                            refId = tournamentId
                        )
                    }
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, matchRef.path)
            Result.failure(e)
        }
    }

    suspend fun configureMatchRoom(
        tournament: Tournament,
        match: TournamentMatch,
        accessType: String,
        customCode: String?,
        expiresAtMillis: Long,
        authorizedParticipantUids: List<String>
    ): Result<String> {
        val uid = requireUserId()
        val matchRef = db.collection("tournaments").document(tournament.id).collection("matches").document(match.id)
        val cleanCustom = customCode?.trim()?.uppercase()?.replace(Regex("[^A-Z0-9_-]"), "")
        val code = when {
            accessType == "PUBLIC" -> ""
            !cleanCustom.isNullOrBlank() && cleanCustom.length >= 4 -> cleanCustom.take(24)
            else -> QrCodeUtils.generateRandomCode("RM")
        }
        return try {
            if (match.roomCode.isNotBlank() && match.roomCode != code) {
                runCatching {
                    val oldSnap = db.collection("private_codes").document(match.roomCode).get().await()
                    if (oldSnap.exists() && oldSnap.getString("hostUid") == uid) {
                        db.collection("private_codes").document(match.roomCode).update(
                            mapOf("revoked" to true, "updatedAt" to FieldValue.serverTimestamp())
                        ).await()
                    }
                }
            }
            if (code.isNotBlank()) {
                val pCode = PrivateCode(
                    targetType = "MATCH_ROOM",
                    targetId = match.id,
                    hostUid = uid,
                    title = "${tournament.title}: ${match.participantAName} vs ${match.participantBName}",
                    tournamentId = tournament.id,
                    expiresAtMillis = expiresAtMillis,
                    revoked = false
                )
                db.collection("private_codes").document(code).set(pCode.toCreateMap()).await()
                prefs?.savePrivateAccessCode(match.id, code)
            }
            val mergedRoomUids = (authorizedParticipantUids + uid + tournament.hostUid).distinct().take(100)
            val mergedMatchAuth = (match.authorizedUids + mergedRoomUids).distinct().take(100)
            matchRef.update(
                mapOf(
                    "roomCode" to code,
                    "roomAccessType" to accessType,
                    "roomExpiresAtMillis" to expiresAtMillis,
                    "roomAuthorizedUids" to mergedRoomUids,
                    "authorizedUids" to mergedMatchAuth,
                    "status" to if (match.status == MatchStatus.SCHEDULED.name) MatchStatus.READY.name else match.status,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            authorizedParticipantUids.distinct().forEach { targetUid ->
                sendUserNotification(
                    recipientUid = targetUid,
                    senderUid = uid,
                    type = NotificationType.TOURNAMENT,
                    title = "Match Room Ready: ${match.participantAName} vs ${match.participantBName}",
                    message = if (code.isNotBlank()) "Room Access ($accessType): $code" else "Match lobby is now open.",
                    refId = tournament.id
                )
            }
            Result.success(code)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, matchRef.path)
            Result.failure(e)
        }
    }

    suspend fun revokeMatchRoom(tournamentId: String, match: TournamentMatch): Result<Unit> {
        val uid = requireUserId()
        val matchRef = db.collection("tournaments").document(tournamentId).collection("matches").document(match.id)
        return try {
            if (match.roomCode.isNotBlank()) {
                runCatching {
                    val codeRef = db.collection("private_codes").document(match.roomCode)
                    val snap = codeRef.get().await()
                    if (snap.exists() && snap.getString("hostUid") == uid) {
                        codeRef.update(mapOf("revoked" to true, "updatedAt" to FieldValue.serverTimestamp())).await()
                    }
                }
            }
            matchRef.update(
                mapOf(
                    "roomCode" to "",
                    "roomAccessType" to "INVITE_ONLY",
                    "roomExpiresAtMillis" to 0L,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, matchRef.path)
            Result.failure(e)
        }
    }

    suspend fun setMatchProgressionFreeze(
        tournamentId: String,
        matchId: String,
        frozen: Boolean,
        newStatus: MatchStatus? = null
    ): Result<Unit> {
        requireUserId()
        val matchRef = db.collection("tournaments").document(tournamentId).collection("matches").document(matchId)
        return try {
            val updates = mutableMapOf<String, Any>(
                "progressionFrozen" to frozen,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (newStatus != null) updates["status"] = newStatus.name
            matchRef.update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, matchRef.path)
            Result.failure(e)
        }
    }

    fun observeTournamentDisputes(
        tournament: Tournament,
        currentUserId: String,
        isAdmin: Boolean = false
    ): Flow<List<MatchDispute>> {
        val col = db.collection("tournaments").document(tournament.id).collection("disputes")
        val query = when {
            isAdmin -> col
            tournament.visibility == ContentVisibility.PUBLIC.name || tournament.visibility == "UNLISTED" ->
                col.whereEqualTo("visibility", ContentVisibility.PUBLIC.name)
            tournament.hostUid == currentUserId || currentUserId in tournament.assignedManagerUids ->
                col.whereEqualTo("hostUid", tournament.hostUid)
            else -> col.whereArrayContains("authorizedUids", currentUserId)
        }
        return query.snapshots().map { snap ->
            snap.toObjects(MatchDispute::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
        }.catch { emit(emptyList()) }
    }

    suspend fun fileMatchDispute(
        tournament: Tournament,
        match: TournamentMatch,
        reporterName: String,
        respondentName: String,
        reason: String,
        details: String,
        evidenceUrl: String?
    ): Result<String> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        if (reason.trim().length < 2 || details.trim().length < 2) {
            return Result.failure(IllegalArgumentException("Provide a clear reason and details for the dispute."))
        }
        val tourneyRef = db.collection("tournaments").document(tournament.id)
        val disputeRef = tourneyRef.collection("disputes").document()
        val matchVis = if (tournament.visibility == ContentVisibility.PRIVATE.name) {
            ContentVisibility.PRIVATE.name
        } else {
            ContentVisibility.PUBLIC.name
        }
        return try {
            val dispute = MatchDispute(
                tournamentId = tournament.id,
                hostUid = tournament.hostUid,
                matchId = match.id,
                matchTitle = "${match.participantAName} vs ${match.participantBName}",
                visibility = matchVis,
                authorizedUids = (tournament.authorizedUids + uid).distinct().take(100),
                reporterUid = uid,
                reporterName = reporterName.ifBlank { "Player" }.take(60),
                respondentName = respondentName.trim().take(60),
                reason = reason.trim().take(100),
                details = details.trim().take(600),
                evidenceUrl = evidenceUrl?.trim()?.take(500),
                status = DisputeStatus.SUBMITTED.name
            )
            disputeRef.set(dispute.toCreateMap()).await()
            if (match.status != MatchStatus.COMPLETED.name && match.status != MatchStatus.CANCELLED.name &&
                (uid == match.participantAId || uid == match.participantBId)
            ) {
                runCatching {
                    tourneyRef.collection("matches").document(match.id).update(
                        mapOf("status" to MatchStatus.UNDER_DISPUTE.name, "updatedAt" to FieldValue.serverTimestamp())
                    ).await()
                }
            }
            sendUserNotification(
                recipientUid = tournament.hostUid,
                senderUid = uid,
                type = NotificationType.TOURNAMENT,
                title = "Match Dispute: ${tournament.title}",
                message = "${dispute.reporterName} flagged ${dispute.matchTitle}: ${dispute.reason}",
                refId = tournament.id
            )
            Result.success(disputeRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, disputeRef.path)
            Result.failure(e)
        }
    }

    suspend fun updateDisputeStatus(
        tournamentId: String,
        dispute: MatchDispute,
        newStatus: DisputeStatus,
        resolutionNotes: String,
        resolverName: String
    ): Result<Unit> {
        val uid = requireUserId()
        val ref = db.collection("tournaments").document(tournamentId).collection("disputes").document(dispute.id)
        return try {
            ref.update(
                mapOf(
                    "status" to newStatus.name,
                    "resolutionNotes" to resolutionNotes.trim().take(500),
                    "resolvedByUid" to uid,
                    "resolvedByName" to resolverName.ifBlank { "Manager" }.take(60),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            if (newStatus == DisputeStatus.RESOLVED || newStatus == DisputeStatus.REJECTED) {
                runCatching {
                    val mRef = db.collection("tournaments").document(tournamentId).collection("matches").document(dispute.matchId)
                    val mSnap = mRef.get().await()
                    val mStatus = mSnap.getString("status")
                    if (mSnap.exists() && mStatus != MatchStatus.COMPLETED.name && mStatus != MatchStatus.CANCELLED.name) {
                        mRef.update(
                            mapOf(
                                "progressionFrozen" to false,
                                "status" to if (mStatus == MatchStatus.UNDER_DISPUTE.name) MatchStatus.AWAITING_RESULTS.name else (mStatus ?: MatchStatus.SCHEDULED.name),
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        ).await()
                    }
                }
            }
            sendUserNotification(
                recipientUid = dispute.reporterUid,
                senderUid = uid,
                type = NotificationType.TOURNAMENT,
                title = "Dispute ${newStatus.name}",
                message = resolutionNotes.trim().ifBlank { "Dispute for ${dispute.matchTitle} updated to ${newStatus.name}." },
                refId = tournamentId
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, ref.path)
            Result.failure(e)
        }
    }

    fun observeTournamentAnnouncements(
        tournament: Tournament,
        currentUserId: String,
        isAdmin: Boolean = false
    ): Flow<List<TournamentAnnouncement>> {
        val col = db.collection("tournaments").document(tournament.id).collection("announcements")
        val query = when {
            isAdmin -> col
            tournament.visibility == ContentVisibility.PUBLIC.name || tournament.visibility == "UNLISTED" ->
                col.whereEqualTo("visibility", ContentVisibility.PUBLIC.name)
            tournament.hostUid == currentUserId || currentUserId in tournament.assignedManagerUids ->
                col.whereEqualTo("hostUid", tournament.hostUid)
            else -> col.whereArrayContains("authorizedUids", currentUserId)
        }
        return query.snapshots().map { snap ->
            snap.toObjects(TournamentAnnouncement::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
        }.catch { emit(emptyList()) }
    }

    suspend fun sendTournamentAnnouncement(
        tournament: Tournament,
        senderName: String,
        title: String,
        message: String,
        recipientScope: String,
        recipientUids: List<String>
    ): Result<Unit> {
        val uid = requireUserId()
        val cleanTitle = title.trim().take(100)
        val cleanMsg = message.trim().take(500)
        if (cleanTitle.isEmpty() || cleanMsg.isEmpty()) {
            return Result.failure(IllegalArgumentException("Title and message are required."))
        }
        val annRef = db.collection("tournaments").document(tournament.id).collection("announcements").document()
        val vis = if (tournament.visibility == ContentVisibility.PRIVATE.name) {
            ContentVisibility.PRIVATE.name
        } else {
            ContentVisibility.PUBLIC.name
        }
        val targets = recipientUids.distinct().filter { it != uid }.take(60)
        return try {
            val ann = TournamentAnnouncement(
                tournamentId = tournament.id,
                hostUid = tournament.hostUid,
                visibility = vis,
                authorizedUids = tournament.authorizedUids,
                senderUid = uid,
                senderName = senderName.ifBlank { "Tournament Manager" }.take(60),
                title = cleanTitle,
                message = cleanMsg,
                recipientScope = recipientScope,
                recipientCount = targets.size.toLong()
            )
            annRef.set(ann.toCreateMap()).await()
            targets.forEach { targetUid ->
                sendUserNotification(
                    recipientUid = targetUid,
                    senderUid = uid,
                    type = NotificationType.TOURNAMENT,
                    title = "${tournament.title}: $cleanTitle",
                    message = cleanMsg,
                    refId = tournament.id
                )
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, annRef.path)
            Result.failure(e)
        }
    }

    fun observeTournamentChat(
        tournament: Tournament,
        currentUserId: String,
        isAdmin: Boolean = false
    ): Flow<List<TournamentChatMessage>> {
        val col = db.collection("tournaments").document(tournament.id).collection("chat")
        val query = when {
            isAdmin -> col
            tournament.visibility == ContentVisibility.PUBLIC.name || tournament.visibility == "UNLISTED" ->
                col.whereEqualTo("visibility", ContentVisibility.PUBLIC.name)
            tournament.hostUid == currentUserId || currentUserId in tournament.assignedManagerUids ->
                col.whereEqualTo("hostUid", tournament.hostUid)
            else -> col.whereArrayContains("authorizedUids", currentUserId)
        }
        return query.snapshots().map { snap ->
            snap.toObjects(TournamentChatMessage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                .sortedWith(compareByDescending<TournamentChatMessage> { it.pinned }.thenBy { it.createdAt ?: Timestamp(0, 0) })
        }.catch { emit(emptyList()) }
    }

    suspend fun sendTournamentChatMessage(
        tournament: Tournament,
        matchId: String,
        senderUsername: String,
        senderAvatarKey: String,
        text: String
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        if (!tournament.chatEnabled) {
            return Result.failure(IllegalStateException("Chat is currently disabled by the tournament manager."))
        }
        if (uid in tournament.mutedUids) {
            return Result.failure(IllegalStateException("You are muted in this tournament chat."))
        }
        val cleanText = text.trim().take(300)
        if (cleanText.isEmpty()) return Result.failure(IllegalArgumentException("Message cannot be empty."))
        val msgRef = db.collection("tournaments").document(tournament.id).collection("chat").document()
        val vis = if (tournament.visibility == ContentVisibility.PRIVATE.name) {
            ContentVisibility.PRIVATE.name
        } else {
            ContentVisibility.PUBLIC.name
        }
        return try {
            val msg = TournamentChatMessage(
                tournamentId = tournament.id,
                hostUid = tournament.hostUid,
                matchId = matchId.ifBlank { "GENERAL" },
                visibility = vis,
                authorizedUids = (tournament.authorizedUids + uid).distinct().take(100),
                senderUid = uid,
                senderUsername = senderUsername.ifBlank { "Player" }.take(50),
                senderAvatarKey = senderAvatarKey,
                text = cleanText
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

    suspend fun moderateTournamentChatMessage(
        tournamentId: String,
        messageId: String,
        pinned: Boolean? = null,
        hidden: Boolean? = null
    ): Result<Unit> {
        requireUserId()
        val ref = db.collection("tournaments").document(tournamentId).collection("chat").document(messageId)
        return try {
            val updates = mutableMapOf<String, Any>("updatedAt" to FieldValue.serverTimestamp())
            if (pinned != null) updates["pinned"] = pinned
            if (hidden != null) updates["hidden"] = hidden
            ref.update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, ref.path)
            Result.failure(e)
        }
    }

    suspend fun reportTournamentChatMessage(tournamentId: String, messageId: String): Result<Unit> {
        val uid = requireUserId()
        val ref = db.collection("tournaments").document(tournamentId).collection("chat").document(messageId)
        return try {
            ref.update(
                mapOf(
                    "reportedByUids" to FieldValue.arrayUnion(uid),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            // Also create a global abuse report
            runCatching {
                db.collection("reports").document(UUID.randomUUID().toString().replace("-", "")).set(
                    mapOf(
                        "reporterUid" to uid,
                        "targetType" to "MESSAGE",
                        "targetId" to messageId.take(128),
                        "reason" to "Tournament chat moderation report",
                        "details" to "Reported inside tournament $tournamentId",
                        "status" to "SUBMITTED",
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, ref.path)
            Result.failure(e)
        }
    }

    private suspend fun resolveTournamentMemberUids(
        tournamentId: String,
        hostUid: String,
        participantFilterIds: Set<String>? = null,
        includePending: Boolean = true
    ): List<String> {
        val tourneyRef = db.collection("tournaments").document(tournamentId)
        val regs = if (hostUid.isNotBlank()) {
            runCatching {
                tourneyRef.collection("registrations")
                    .whereEqualTo("hostUid", hostUid)
                    .get()
                    .await()
                    .toObjects(TournamentRegistration::class.java)
            }.getOrNull()
        } else {
            null
        } ?: runCatching {
            tourneyRef.collection("registrations")
                .whereEqualTo("status", RegistrationStatus.APPROVED.name)
                .get()
                .await()
                .toObjects(TournamentRegistration::class.java)
        }.getOrDefault(emptyList())

        val eligible = regs.filter { reg ->
            val statusOk = reg.status == RegistrationStatus.APPROVED.name ||
                (includePending && reg.status == RegistrationStatus.PENDING.name)
            val participantMatch = participantFilterIds == null ||
                reg.applicantUid in participantFilterIds ||
                (!reg.teamId.isNullOrBlank() && reg.teamId in participantFilterIds)
            statusOk && participantMatch
        }

        val uids = LinkedHashSet<String>()
        eligible.forEach { reg ->
            if (reg.applicantUid.isNotBlank()) uids.add(reg.applicantUid)
        }
        eligible.mapNotNull { it.teamId?.takeIf { id -> id.isNotBlank() } }
            .distinct()
            .take(20)
            .forEach { teamId ->
                runCatching {
                    val team = db.collection("teams").document(teamId).get().await().toObject(Team::class.java)
                    team?.memberUids?.forEach { mUid ->
                        if (mUid.isNotBlank()) uids.add(mUid)
                    }
                }
            }
        participantFilterIds?.forEach { id ->
            if (id.isNotBlank() && !id.startsWith("BYE_") && !id.startsWith("slot_") && id != "TBD") {
                val matchingTeam = eligible.any { it.teamId == id }
                if (!matchingTeam) uids.add(id)
            }
        }
        return uids.take(60)
    }

    private fun formatScheduleTime(millis: Long, timezoneId: String): String {
        if (millis <= 0L) return "TBD"
        val fmt = SimpleDateFormat("MMM d • HH:mm", Locale.getDefault())
        if (timezoneId.isNotBlank()) {
            runCatching {
                val tz = TimeZone.getTimeZone(timezoneId)
                fmt.timeZone = tz
            }
        }
        val zoneLabel = timezoneId.takeIf { it.isNotBlank() } ?: "Local"
        return "${fmt.format(Date(millis))} ($zoneLabel)"
    }

    private suspend fun sendUserNotification(
        recipientUid: String,
        senderUid: String,
        type: NotificationType,
        title: String,
        message: String,
        refId: String?
    ) {
        if (recipientUid.isBlank() || senderUid.isBlank() || recipientUid == senderUid) return
        val notifRef = db.collection("users").document(recipientUid).collection("notifications").document()
        runCatching {
            notifRef.set(
                buildMap<String, Any> {
                    put("userId", recipientUid)
                    put("senderUid", senderUid)
                    put("type", type.name)
                    put("title", title.take(100))
                    put("message", message.take(400))
                    put("readStatus", false)
                    refId?.takeIf { it.isNotBlank() }?.let { put("refId", it.take(128)) }
                    put("createdAt", FieldValue.serverTimestamp())
                    put("updatedAt", FieldValue.serverTimestamp())
                }
            ).await()
        }
    }
}
