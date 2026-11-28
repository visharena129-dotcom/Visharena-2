package com.example.data.remote

import android.content.Context
import com.example.R
import com.example.data.local.ArenaPreferences
import com.example.data.model.ApprovalMode
import com.example.data.model.ContentVisibility
import com.example.data.model.Follow
import com.example.data.model.Game
import com.example.data.model.MatchStatus
import com.example.data.model.NotificationType
import com.example.data.model.PrivateCode
import com.example.data.model.RegistrationMethod
import com.example.data.model.RegistrationStatus
import com.example.data.model.Team
import com.example.data.model.Tournament
import com.example.data.model.TournamentFormat
import com.example.data.model.TournamentMatch
import com.example.data.model.TournamentRegistration
import com.example.data.model.TournamentStanding
import com.example.data.model.TournamentStatus
import com.example.data.model.safeEnumValueOf
import com.example.util.QrCodeUtils
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlin.math.ceil
import kotlin.math.log2
import kotlin.math.pow

class TournamentRepository(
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

    suspend fun seedStarterGamesIfEmpty(): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        return try {
            val existing = try {
                db.collection("games")
                    .whereEqualTo("approvalStatus", "APPROVED")
                    .limit(1)
                    .get()
                    .await()
            } catch (e: FirebaseFirestoreException) {
                if (e.code == FirebaseFirestoreException.Code.UNAVAILABLE) {
                    delay(1000L)
                    db.collection("games")
                        .whereEqualTo("approvalStatus", "APPROVED")
                        .limit(1)
                        .get()
                        .await()
                } else {
                    throw e
                }
            }
            if (existing.isEmpty) {
                val starters = listOf(
                    "game_battle_arena" to Game(
                        name = "Battlegrounds Mobile",
                        category = "Battle Royale",
                        description = "Squad tactical survival & ranked competitive lobbies.",
                        supportedPlatform = "Android & iOS",
                        coverKey = "banner_esports_2",
                        creatorUid = uid,
                        approvalStatus = "APPROVED"
                    ),
                    "game_valorant_mobile" to Game(
                        name = "Valorant Mobile",
                        category = "FPS",
                        description = "5v5 tactical character-based arena shooter.",
                        supportedPlatform = "Android & iOS",
                        coverKey = "banner_esports_1",
                        creatorUid = uid,
                        approvalStatus = "APPROVED"
                    ),
                    "game_mlbb" to Game(
                        name = "Mobile Legends",
                        category = "MOBA",
                        description = "Fast-paced 5v5 MOBA lane & objective championships.",
                        supportedPlatform = "Android & iOS",
                        coverKey = "banner_esports_5",
                        creatorUid = uid,
                        approvalStatus = "APPROVED"
                    ),
                    "game_cod_mobile" to Game(
                        name = "Call of Duty Mobile",
                        category = "FPS",
                        description = "Multiplayer Search & Destroy and Battle Royale cups.",
                        supportedPlatform = "Android & iOS",
                        coverKey = "banner_esports_6",
                        creatorUid = uid,
                        approvalStatus = "APPROVED"
                    ),
                    "game_fc_mobile" to Game(
                        name = "EA FC Mobile",
                        category = "Sports",
                        description = "1v1 competitive football league & knockout cups.",
                        supportedPlatform = "Android & iOS",
                        coverKey = "banner_esports_4",
                        creatorUid = uid,
                        approvalStatus = "APPROVED"
                    ),
                    "game_brawl_stars" to Game(
                        name = "Brawl Stars",
                        category = "Strategy",
                        description = "3v3 arena brawls and championship qualifiers.",
                        supportedPlatform = "Android & iOS",
                        coverKey = "banner_esports_3",
                        creatorUid = uid,
                        approvalStatus = "APPROVED"
                    )
                )
                val batch = db.batch()
                starters.forEach { (id, game) ->
                    batch.set(db.collection("games").document(id), game.toCreateMap())
                }
                batch.commit().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "games")
            Result.failure(e)
        }
    }

    fun observeApprovedGames(): Flow<List<Game>> = flow {
        requireUserId()
        emitAll(
            db.collection("games")
                .whereEqualTo("approvalStatus", "APPROVED")
                .snapshots()
                .map { snap ->
                    snap.toObjects(Game::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.name }
                }
        )
    }

    suspend fun registerGame(
        name: String,
        category: String,
        description: String,
        supportedPlatform: String,
        coverKey: String
    ): Result<String> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val cleanName = name.trim().take(60)
        if (cleanName.length < 2) return Result.failure(IllegalArgumentException("Game name must be at least 2 characters"))
        return try {
            val existing = db.collection("games")
                .whereEqualTo("approvalStatus", "APPROVED")
                .get()
                .await()
                .toObjects(Game::class.java)
            if (existing.any { it.name.equals(cleanName, ignoreCase = true) }) {
                return Result.failure(IllegalArgumentException("$cleanName is already registered in the directory."))
            }
            val docId = "game_" + cleanName.lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_').take(40) +
                "_" + System.currentTimeMillis().toString().takeLast(4)
            val game = Game(
                name = cleanName,
                category = category.trim().ifBlank { "Esports" },
                description = description.trim().take(400),
                supportedPlatform = supportedPlatform.trim().ifBlank { "Android" },
                coverKey = coverKey,
                creatorUid = uid,
                approvalStatus = "APPROVED"
            )
            db.collection("games").document(docId).set(game.toCreateMap()).await()
            Result.success(docId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "games")
            Result.failure(e)
        }
    }

    fun observePublicTournaments(): Flow<List<Tournament>> = flow {
        requireUserId()
        emitAll(
            db.collection("tournaments")
                .whereEqualTo("visibility", ContentVisibility.PUBLIC.name)
                .snapshots()
                .map { snap ->
                    snap.toObjects(Tournament::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
        )
    }

    fun observeMyOrganizedTournaments(userId: String): Flow<List<Tournament>> =
        db.collection("tournaments")
            .whereEqualTo("hostUid", userId)
            .snapshots()
            .map { snap ->
                snap.toObjects(Tournament::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
            }

    fun observeAuthorizedTournaments(userId: String): Flow<List<Tournament>> =
        db.collection("tournaments")
            .whereArrayContains("authorizedUids", userId)
            .snapshots()
            .map { snap ->
                snap.toObjects(Tournament::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
            }

    fun observeAllTournamentsForAdmin(): Flow<List<Tournament>> = flow {
        requireUserId()
        emitAll(
            db.collection("tournaments")
                .snapshots()
                .map { snap ->
                    snap.toObjects(Tournament::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
        )
    }

    fun observeTournament(tournamentId: String): Flow<Tournament?> =
        db.collection("tournaments").document(tournamentId)
            .snapshots()
            .map { snap ->
                if (snap.exists()) snap.toObject(Tournament::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                else null
            }

    suspend fun createTournament(
        hostUsername: String,
        title: String,
        game: Game,
        description: String,
        coverKey: String,
        format: TournamentFormat,
        registrationMethod: RegistrationMethod,
        approvalMode: ApprovalMode,
        visibility: ContentVisibility,
        maxParticipants: Long,
        startDateMillis: Long,
        registrationDeadlineMillis: Long,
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
                format = format.name,
                registrationMethod = registrationMethod.name,
                approvalMode = approvalMode.name,
                visibility = visibility.name,
                maxParticipants = maxParticipants.coerceIn(0L, 256L),
                participantCount = 0L,
                startDateMillis = startDateMillis,
                registrationDeadlineMillis = registrationDeadlineMillis,
                rulesText = rulesText.trim().take(1000),
                prizeDetails = prizeDetails.trim().take(200),
                status = TournamentStatus.UPCOMING.name,
                likesCount = 0L,
                authorizedUids = listOf(uid)
            )
            docRef.set(tournament.toCreateMap()).await()
            var accessCode: String? = null
            if (visibility == ContentVisibility.PRIVATE) {
                val code = QrCodeUtils.derivePrivateCode("TRN", docRef.id, uid)
                val privateCode = PrivateCode(
                    targetType = "TOURNAMENT",
                    targetId = docRef.id,
                    hostUid = uid,
                    title = cleanTitle
                )
                db.collection("private_codes").document(code).set(privateCode.toCreateMap()).await()
                prefs?.savePrivateAccessCode(docRef.id, code)
                accessCode = code
            } else if (visibility == ContentVisibility.PUBLIC) {
                runCatching {
                    val followerUids = db.collection("follows")
                        .whereEqualTo("targetUid", uid)
                        .get()
                        .await()
                        .toObjects(Follow::class.java)
                        .map { it.followerUid }
                        .distinct()
                        .take(40)
                    followerUids.forEach { followerUid ->
                        sendAutoTournamentNotification(
                            recipientUid = followerUid,
                            senderUid = uid,
                            title = "New Tournament: $cleanTitle",
                            message = "@$hostUsername opened ${game.name} registrations!",
                            tournamentId = docRef.id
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

    suspend fun updateTournamentStatus(tournamentId: String, newStatus: TournamentStatus): Result<Unit> {
        val uid = requireUserId()
        val ref = db.collection("tournaments").document(tournamentId)
        return try {
            ref.update(
                mapOf(
                    "status" to newStatus.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            if (newStatus == TournamentStatus.ONGOING ||
                newStatus == TournamentStatus.COMPLETED ||
                newStatus == TournamentStatus.CANCELLED
            ) {
                runCatching {
                    val tourneySnap = ref.get().await()
                    val title = tourneySnap.getString("title") ?: "Tournament"
                    val hostUid = tourneySnap.getString("hostUid") ?: uid
                    val visibility = tourneySnap.getString("visibility") ?: ContentVisibility.PUBLIC.name
                    val regs = fetchActiveRegistrations(ref, hostUid)
                    val targetUids = expandRegistrationMemberUids(regs, includePending = newStatus == TournamentStatus.ONGOING)
                    val (notifTitle, notifBody) = when (newStatus) {
                        TournamentStatus.ONGOING -> "Tournament Started: $title" to "Competition is now LIVE! Check your bracket and match schedule."
                        TournamentStatus.COMPLETED -> "Tournament Completed: $title" to "Final standings and winners have been recorded."
                        TournamentStatus.CANCELLED -> "Tournament Cancelled: $title" to "This event has been cancelled by the organizer."
                        else -> "Tournament Update: $title" to "Status updated to ${newStatus.name}"
                    }
                    targetUids.forEach { targetUid ->
                        sendAutoTournamentNotification(targetUid, uid, notifTitle, notifBody, tournamentId)
                    }
                    if (newStatus == TournamentStatus.ONGOING && visibility == ContentVisibility.PUBLIC.name) {
                        val followerUids = db.collection("follows")
                            .whereEqualTo("targetUid", hostUid)
                            .get()
                            .await()
                            .toObjects(Follow::class.java)
                            .map { it.followerUid }
                            .filter { it !in targetUids }
                            .distinct()
                            .take(30)
                        followerUids.forEach { followerUid ->
                            sendAutoTournamentNotification(
                                recipientUid = followerUid,
                                senderUid = uid,
                                title = "Tournament Live: $title",
                                message = "A tournament you follow just kicked off!",
                                tournamentId = tournamentId
                            )
                        }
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

    suspend fun likeTournament(tournamentId: String): Result<Unit> {
        requireUserId()
        val ref = db.collection("tournaments").document(tournamentId)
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

    fun observeApprovedRegistrations(tournamentId: String): Flow<List<TournamentRegistration>> =
        db.collection("tournaments").document(tournamentId).collection("registrations")
            .whereEqualTo("status", RegistrationStatus.APPROVED.name)
            .snapshots()
            .map { it.toObjects(TournamentRegistration::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }

    fun observeHostRegistrations(tournamentId: String, hostUid: String): Flow<List<TournamentRegistration>> =
        db.collection("tournaments").document(tournamentId).collection("registrations")
            .whereEqualTo("hostUid", hostUid)
            .snapshots()
            .map { snap ->
                snap.toObjects(TournamentRegistration::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
            }

    fun observeMyRegistrations(tournamentId: String, userId: String): Flow<List<TournamentRegistration>> =
        db.collection("tournaments").document(tournamentId).collection("registrations")
            .whereEqualTo("applicantUid", userId)
            .snapshots()
            .map { it.toObjects(TournamentRegistration::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }

    suspend fun registerForTournament(
        tournament: Tournament,
        applicantName: String,
        teamId: String? = null,
        teamName: String? = null,
        rosterNames: List<String> = emptyList(),
        note: String? = null
    ): Result<RegistrationStatus> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        if (tournament.status != TournamentStatus.UPCOMING.name && tournament.status != TournamentStatus.ONGOING.name) {
            return Result.failure(IllegalStateException("Registrations are closed (${tournament.status})."))
        }
        val now = System.currentTimeMillis()
        if (tournament.registrationOpenMillis > 0L && now < tournament.registrationOpenMillis) {
            return Result.failure(IllegalStateException("Registrations have not opened yet."))
        }
        if (tournament.registrationDeadlineMillis > 0L && now > tournament.registrationDeadlineMillis) {
            return Result.failure(IllegalStateException("Registration deadline has passed."))
        }
        val isFull = tournament.maxParticipants > 0 && tournament.participantCount >= tournament.maxParticipants
        if (isFull && !tournament.waitlistEnabled) {
            return Result.failure(IllegalStateException("Tournament capacity is full."))
        }
        val autoApprove = safeEnumValueOf(tournament.approvalMode, ApprovalMode.AUTOMATIC) == ApprovalMode.AUTOMATIC
        val initialStatus = when {
            isFull -> RegistrationStatus.WAITLISTED
            autoApprove -> RegistrationStatus.APPROVED
            else -> RegistrationStatus.PENDING
        }
        val regId = if (teamId.isNullOrBlank()) uid else "${uid}_$teamId"
        val tourneyRef = db.collection("tournaments").document(tournament.id)
        val regRef = tourneyRef.collection("registrations").document(regId)
        return try {
            val reg = TournamentRegistration(
                tournamentId = tournament.id,
                hostUid = tournament.hostUid,
                applicantUid = uid,
                applicantName = applicantName.ifBlank { "Player" },
                teamId = teamId,
                teamName = teamName,
                rosterNames = rosterNames,
                status = initialStatus.name,
                note = note?.take(300)
            )
            regRef.set(reg.toCreateMap()).await()
            if (initialStatus == RegistrationStatus.APPROVED) {
                tourneyRef.update(
                    mapOf(
                        "participantCount" to FieldValue.increment(1L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(initialStatus)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, regRef.path)
            Result.failure(e)
        }
    }

    suspend fun reviewRegistration(
        tournamentId: String,
        registration: TournamentRegistration,
        approve: Boolean
    ): Result<Unit> {
        val uid = requireUserId()
        val tourneyRef = db.collection("tournaments").document(tournamentId)
        val regRef = tourneyRef.collection("registrations").document(registration.id)
        val targetStatus = if (approve) RegistrationStatus.APPROVED else RegistrationStatus.REJECTED
        return try {
            val wasApproved = registration.status == RegistrationStatus.APPROVED.name
            regRef.update(
                mapOf(
                    "status" to targetStatus.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            if (approve && !wasApproved) {
                tourneyRef.update(
                    mapOf(
                        "participantCount" to FieldValue.increment(1L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            runCatching {
                val tourneyTitle = tourneyRef.get().await().getString("title") ?: "Tournament"
                val title = if (approve) "Entry Approved: $tourneyTitle" else "Registration Update: $tourneyTitle"
                val body = if (approve) {
                    "Your entry (${registration.teamName ?: registration.applicantName}) is confirmed!"
                } else {
                    "Your registration was not accepted by the organizer."
                }
                sendAutoTournamentNotification(registration.applicantUid, uid, title, body, tournamentId)
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, regRef.path)
            Result.failure(e)
        }
    }

    fun observeMatches(tournament: Tournament, currentUserId: String, isAdmin: Boolean = false): Flow<List<TournamentMatch>> {
        val col = db.collection("tournaments").document(tournament.id).collection("matches")
        val query = when {
            isAdmin -> col
            tournament.visibility == ContentVisibility.PUBLIC.name || tournament.visibility == "UNLISTED" ->
                col.whereEqualTo("visibility", ContentVisibility.PUBLIC.name)
            tournament.hostUid == currentUserId || currentUserId in tournament.assignedManagerUids ->
                col.whereEqualTo("hostUid", tournament.hostUid)
            else -> col.whereArrayContains("authorizedUids", currentUserId)
        }
        return query.snapshots().map { snap ->
            snap.toObjects(TournamentMatch::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                .sortedWith(compareBy<TournamentMatch> { it.roundNumber }.thenBy { it.groupName }.thenBy { it.scheduledTimeMillis })
        }
    }

    fun observeStandings(tournament: Tournament, currentUserId: String, isAdmin: Boolean = false): Flow<List<TournamentStanding>> {
        val col = db.collection("tournaments").document(tournament.id).collection("standings")
        val query = when {
            isAdmin -> col
            tournament.visibility == ContentVisibility.PUBLIC.name || tournament.visibility == "UNLISTED" ->
                col.whereEqualTo("visibility", ContentVisibility.PUBLIC.name)
            tournament.hostUid == currentUserId || currentUserId in tournament.assignedManagerUids ->
                col.whereEqualTo("hostUid", tournament.hostUid)
            else -> col.whereArrayContains("authorizedUids", currentUserId)
        }
        return query.snapshots().map { snap ->
            snap.toObjects(TournamentStanding::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                .sortedWith(compareBy<TournamentStanding> { it.groupName }.thenByDescending { it.points }.thenByDescending { it.wins })
        }
    }

    fun observeAccessibleStandings(
        tournaments: List<Tournament>,
        currentUserId: String
    ): Flow<List<TournamentStanding>> {
        val prioritized = tournaments
            .distinctBy { it.id }
            .sortedWith(
                compareBy<Tournament> {
                    when (it.format) {
                        TournamentFormat.LEAGUE.name,
                        TournamentFormat.GROUPS.name -> 0
                        else -> 1
                    }
                }.thenBy {
                    when (it.status) {
                        TournamentStatus.ONGOING.name -> 0
                        TournamentStatus.COMPLETED.name -> 1
                        TournamentStatus.UPCOMING.name -> 2
                        else -> 3
                    }
                }.thenByDescending { it.createdAt ?: Timestamp(0, 0) }
            )
            .take(15)

        if (prioritized.isEmpty()) {
            return flowOf(emptyList())
        }

        val standingFlows = prioritized.map { tournament ->
            observeStandings(tournament, currentUserId).catch { error ->
                if (error is CancellationException && error.cause == null) throw error
                emit(emptyList())
            }
        }

        return combine(standingFlows) { standingLists ->
            standingLists.flatMap { it }
        }
    }

    suspend fun generateScheduleAndBrackets(
        tournament: Tournament,
        approvedRegistrations: List<TournamentRegistration>
    ): Result<Int> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val isManager = tournament.hostUid == uid || uid in tournament.assignedManagerUids
        val isAdminUser = isManager || runCatching {
            db.collection("admins").document(uid).get().await().exists()
        }.getOrDefault(false)
        if (!isAdminUser) {
            return Result.failure(IllegalStateException("Only organizer or Super Admin can generate brackets"))
        }
        val entrants = approvedRegistrations.map { reg ->
            val pId = reg.teamId?.takeIf { it.isNotBlank() } ?: reg.applicantUid
            val pName = reg.teamName?.takeIf { it.isNotBlank() } ?: reg.applicantName
            Triple(pId, pName, reg.groupName?.takeIf { it.isNotBlank() })
        }.distinctBy { it.first }

        if (entrants.size < 2) {
            return Result.failure(IllegalArgumentException("Need at least 2 approved participants to generate schedule."))
        }

        val tourneyRef = db.collection("tournaments").document(tournament.id)
        val matchesCol = tourneyRef.collection("matches")
        val standingsCol = tourneyRef.collection("standings")
        val format = safeEnumValueOf(tournament.format, TournamentFormat.KNOCKOUT)
        val matchVisibility = if (tournament.visibility == ContentVisibility.PRIVATE.name) {
            ContentVisibility.PRIVATE.name
        } else {
            ContentVisibility.PUBLIC.name
        }
        val intervalMs = tournament.matchIntervalMinutes.coerceIn(5L, 1440L) * 60_000L

        return try {
            val batch = db.batch()
            val baseTime = maxOf(tournament.startDateMillis, System.currentTimeMillis() + 3_600_000L)
            var matchCount = 0

            when (format) {
                TournamentFormat.KNOCKOUT -> {
                    val bracketSize = 2.0.pow(ceil(log2(entrants.size.toDouble()))).toInt().coerceAtLeast(2)
                    val padded = entrants.map { it.first to it.second }.toMutableList()
                    while (padded.size < bracketSize) {
                        padded.add("BYE_${padded.size}" to "BYE")
                    }
                    var roundMatches = bracketSize / 2
                    var round = 1
                    var slotIndex = 0
                    while (roundMatches >= 1) {
                        for (i in 0 until roundMatches) {
                            val mId = "r${round}_m${i + 1}"
                            val (pAId, pAName) = if (round == 1) padded[i * 2] else ("TBD" to "TBD")
                            val (pBId, pBName) = if (round == 1) padded[i * 2 + 1] else ("TBD" to "TBD")
                            val isBye = pBName == "BYE"
                            val match = TournamentMatch(
                                tournamentId = tournament.id,
                                hostUid = tournament.hostUid,
                                visibility = matchVisibility,
                                authorizedUids = tournament.authorizedUids,
                                roundNumber = round.toLong(),
                                groupName = if (roundMatches == 1) "Grand Final" else "Round $round",
                                participantAId = pAId,
                                participantAName = pAName,
                                participantBId = pBId,
                                participantBName = pBName,
                                scoreA = if (isBye) 1L else 0L,
                                scoreB = 0L,
                                winnerId = if (isBye) pAId else "",
                                winnerName = if (isBye) pAName else "",
                                status = if (isBye) MatchStatus.COMPLETED.name else MatchStatus.SCHEDULED.name,
                                scheduledTimeMillis = baseTime + (slotIndex * intervalMs),
                                matchNumber = (matchCount + 1).toLong()
                            )
                            batch.set(matchesCol.document(mId), match.toCreateMap())
                            matchCount++
                            slotIndex++
                        }
                        round++
                        roundMatches /= 2
                    }
                }

                TournamentFormat.LEAGUE -> {
                    entrants.forEach { (pId, pName, _) ->
                        val standing = TournamentStanding(
                            tournamentId = tournament.id,
                            hostUid = tournament.hostUid,
                            visibility = matchVisibility,
                            authorizedUids = tournament.authorizedUids,
                            participantId = pId,
                            participantName = pName,
                            groupName = "League Table"
                        )
                        batch.set(standingsCol.document("st_$pId"), standing.toCreateMap())
                    }
                    var idx = 0
                    for (i in entrants.indices) {
                        for (j in i + 1 until entrants.size) {
                            idx++
                            val match = TournamentMatch(
                                tournamentId = tournament.id,
                                hostUid = tournament.hostUid,
                                visibility = matchVisibility,
                                authorizedUids = tournament.authorizedUids,
                                roundNumber = ((idx - 1) / maxOf(1, entrants.size / 2) + 1).toLong(),
                                groupName = "League",
                                participantAId = entrants[i].first,
                                participantAName = entrants[i].second,
                                participantBId = entrants[j].first,
                                participantBName = entrants[j].second,
                                scheduledTimeMillis = baseTime + (idx * intervalMs),
                                matchNumber = idx.toLong()
                            )
                            batch.set(matchesCol.document("lg_m$idx"), match.toCreateMap())
                            matchCount++
                        }
                    }
                }

                TournamentFormat.GROUPS -> {
                    val hasManualGroups = entrants.any { it.third != null }
                    val groupedEntries = if (hasManualGroups) {
                        entrants.groupBy { it.third ?: "Group A" }.toSortedMap().map { (label, list) ->
                            label to list.map { it.first to it.second }
                        }
                    } else {
                        val groupA = entrants.filterIndexed { index, _ -> index % 2 == 0 }.map { it.first to it.second }
                        val groupB = entrants.filterIndexed { index, _ -> index % 2 == 1 }.map { it.first to it.second }
                        listOf("Group A" to groupA, "Group B" to groupB)
                    }
                    groupedEntries.forEach { (groupLabel, members) ->
                        members.forEach { (pId, pName) ->
                            val standing = TournamentStanding(
                                tournamentId = tournament.id,
                                hostUid = tournament.hostUid,
                                visibility = matchVisibility,
                                authorizedUids = tournament.authorizedUids,
                                participantId = pId,
                                participantName = pName,
                                groupName = groupLabel
                            )
                            batch.set(standingsCol.document("st_$pId"), standing.toCreateMap())
                        }
                        var idx = 0
                        for (i in members.indices) {
                            for (j in i + 1 until members.size) {
                                idx++
                                val match = TournamentMatch(
                                    tournamentId = tournament.id,
                                    hostUid = tournament.hostUid,
                                    visibility = matchVisibility,
                                    authorizedUids = tournament.authorizedUids,
                                    roundNumber = idx.toLong(),
                                    groupName = groupLabel,
                                    participantAId = members[i].first,
                                    participantAName = members[i].second,
                                    participantBId = members[j].first,
                                    participantBName = members[j].second,
                                    scheduledTimeMillis = baseTime + (matchCount * intervalMs),
                                    matchNumber = (matchCount + 1).toLong()
                                )
                                batch.set(matchesCol.document("${groupLabel.replace(" ", "_").lowercase()}_m$idx"), match.toCreateMap())
                                matchCount++
                            }
                        }
                    }
                }
            }

            if (tournament.status == TournamentStatus.UPCOMING.name) {
                batch.update(
                    tourneyRef,
                    mapOf("status" to TournamentStatus.ONGOING.name, "updatedAt" to FieldValue.serverTimestamp())
                )
            }
            batch.commit().await()
            runCatching {
                val targetUids = expandRegistrationMemberUids(approvedRegistrations, includePending = false)
                targetUids.forEach { targetUid ->
                    sendAutoTournamentNotification(
                        recipientUid = targetUid,
                        senderUid = uid,
                        title = "Schedule Ready: ${tournament.title}",
                        message = "$matchCount matches & brackets have been published!",
                        tournamentId = tournament.id
                    )
                }
            }
            Result.success(matchCount)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, tourneyRef.path)
            Result.failure(e)
        }
    }

    suspend fun updateMatchResult(
        tournament: Tournament,
        match: TournamentMatch,
        scoreA: Long,
        scoreB: Long,
        newStatus: MatchStatus,
        announcement: String
    ): Result<Unit> {
        requireUserId()
        val tourneyRef = db.collection("tournaments").document(tournament.id)
        val matchRef = tourneyRef.collection("matches").document(match.id)
        val (winnerId, winnerName) = when {
            scoreA > scoreB -> match.participantAId to match.participantAName
            scoreB > scoreA -> match.participantBId to match.participantBName
            else -> "" to ""
        }
        return try {
            matchRef.update(
                mapOf(
                    "scoreA" to scoreA.coerceIn(0L, 9999L),
                    "scoreB" to scoreB.coerceIn(0L, 9999L),
                    "winnerId" to winnerId,
                    "winnerName" to winnerName,
                    "status" to newStatus.name,
                    "announcement" to announcement.trim().take(300),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            // Update standings for League/Group or advance Knockout winner
            if (newStatus == MatchStatus.COMPLETED) {
                val format = safeEnumValueOf(tournament.format, TournamentFormat.KNOCKOUT)
                if (format == TournamentFormat.LEAGUE || format == TournamentFormat.GROUPS) {
                    val standingsCol = tourneyRef.collection("standings")
                    val stA = standingsCol.document("st_${match.participantAId}")
                    val stB = standingsCol.document("st_${match.participantBId}")
                    val (ptsA, winA, drawA, lossA) = when {
                        scoreA > scoreB -> listOf(3L, 1L, 0L, 0L)
                        scoreA == scoreB -> listOf(1L, 0L, 1L, 0L)
                        else -> listOf(0L, 0L, 0L, 1L)
                    }
                    val (ptsB, winB, drawB, lossB) = when {
                        scoreB > scoreA -> listOf(3L, 1L, 0L, 0L)
                        scoreA == scoreB -> listOf(1L, 0L, 1L, 0L)
                        else -> listOf(0L, 0L, 0L, 1L)
                    }
                    runCatching {
                        stA.update(
                            mapOf(
                                "played" to FieldValue.increment(1L),
                                "wins" to FieldValue.increment(winA),
                                "draws" to FieldValue.increment(drawA),
                                "losses" to FieldValue.increment(lossA),
                                "points" to FieldValue.increment(ptsA),
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        ).await()
                        stB.update(
                            mapOf(
                                "played" to FieldValue.increment(1L),
                                "wins" to FieldValue.increment(winB),
                                "draws" to FieldValue.increment(drawB),
                                "losses" to FieldValue.increment(lossB),
                                "points" to FieldValue.increment(ptsB),
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        ).await()
                    }
                } else if (winnerId.isNotBlank() && match.id.startsWith("r")) {
                    // Advance knockout winner to next round slot if it exists
                    val parts = match.id.removePrefix("r").split("_m")
                    val r = parts.getOrNull(0)?.toIntOrNull()
                    val m = parts.getOrNull(1)?.toIntOrNull()
                    if (r != null && m != null) {
                        val nextMatchId = "r${r + 1}_m${(m + 1) / 2}"
                        val nextRef = tourneyRef.collection("matches").document(nextMatchId)
                        if (nextRef.get().await().exists()) {
                            val isSlotA = (m % 2 == 1)
                            val slotUpdate = if (isSlotA) {
                                mapOf(
                                    "participantAId" to winnerId,
                                    "participantAName" to winnerName,
                                    "updatedAt" to FieldValue.serverTimestamp()
                                )
                            } else {
                                mapOf(
                                    "participantBId" to winnerId,
                                    "participantBName" to winnerName,
                                    "updatedAt" to FieldValue.serverTimestamp()
                                )
                            }
                            nextRef.update(slotUpdate).await()
                        }
                    }
                }
            }
            if (newStatus == MatchStatus.LIVE || newStatus == MatchStatus.COMPLETED || announcement.isNotBlank()) {
                runCatching {
                    val senderUid = auth.currentUser?.uid.orEmpty()
                    val regs = tourneyRef.collection("registrations")
                        .whereEqualTo("status", RegistrationStatus.APPROVED.name)
                        .get()
                        .await()
                        .toObjects(TournamentRegistration::class.java)
                    val targetUids = expandRegistrationMemberUids(
                        regs.filter { reg ->
                            val entryIds = listOfNotNull(reg.applicantUid, reg.teamId)
                            match.participantAId in entryIds || match.participantBId in entryIds
                        },
                        includePending = false
                    )

                    val notifTitle = when (newStatus) {
                        MatchStatus.LIVE -> "Match Live: ${match.participantAName} vs ${match.participantBName}"
                        MatchStatus.COMPLETED -> "Match Result: ${match.participantAName} $scoreA-$scoreB ${match.participantBName}"
                        else -> "Match Update: ${tournament.title}"
                    }
                    val notifBody = announcement.trim().ifBlank {
                        when (newStatus) {
                            MatchStatus.LIVE -> "${match.groupName} in ${tournament.title} is now underway!"
                            MatchStatus.COMPLETED -> if (winnerName.isNotBlank()) "Winner: $winnerName" else "Final score recorded."
                            else -> "Check ${match.groupName} in ${tournament.title}."
                        }
                    }
                    targetUids.forEach { targetUid ->
                        sendAutoTournamentNotification(targetUid, senderUid, notifTitle, notifBody, tournament.id)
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

    suspend fun linkBroadcastToMatch(
        tournamentId: String,
        matchId: String,
        broadcastId: String
    ): Result<Unit> {
        val uid = requireUserId()
        val tourneyRef = db.collection("tournaments").document(tournamentId)
        val matchRef = tourneyRef.collection("matches").document(matchId)
        return try {
            matchRef.update(
                mapOf(
                    "linkedBroadcastId" to broadcastId,
                    "status" to MatchStatus.LIVE.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            runCatching {
                val match = matchRef.get().await().toObject(TournamentMatch::class.java)
                if (match != null) {
                    val regs = tourneyRef.collection("registrations")
                        .whereEqualTo("status", RegistrationStatus.APPROVED.name)
                        .get()
                        .await()
                        .toObjects(TournamentRegistration::class.java)
                    val targetUids = expandRegistrationMemberUids(
                        regs.filter { reg ->
                            val entryIds = listOfNotNull(reg.applicantUid, reg.teamId)
                            match.participantAId in entryIds || match.participantBId in entryIds
                        },
                        includePending = false
                    )
                    targetUids.forEach { targetUid ->
                        sendAutoTournamentNotification(
                            recipientUid = targetUid,
                            senderUid = uid,
                            title = "Match Broadcast Live",
                            message = "${match.participantAName} vs ${match.participantBName} is now streaming live!",
                            tournamentId = tournamentId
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

    private suspend fun fetchActiveRegistrations(
        tourneyRef: com.google.firebase.firestore.DocumentReference,
        hostUid: String
    ): List<TournamentRegistration> {
        val hostQuery = runCatching {
            tourneyRef.collection("registrations")
                .whereEqualTo("hostUid", hostUid)
                .get()
                .await()
                .toObjects(TournamentRegistration::class.java)
        }.getOrNull()
        if (hostQuery != null) return hostQuery

        return runCatching {
            tourneyRef.collection("registrations")
                .whereEqualTo("status", RegistrationStatus.APPROVED.name)
                .get()
                .await()
                .toObjects(TournamentRegistration::class.java)
        }.getOrDefault(emptyList())
    }

    private suspend fun expandRegistrationMemberUids(
        registrations: List<TournamentRegistration>,
        includePending: Boolean
    ): List<String> {
        val eligible = registrations.filter { reg ->
            reg.status == RegistrationStatus.APPROVED.name ||
                (includePending && reg.status == RegistrationStatus.PENDING.name)
        }
        val uids = LinkedHashSet<String>()
        val teamIds = eligible.mapNotNull { it.teamId?.takeIf { id -> id.isNotBlank() } }.distinct().take(20)
        eligible.forEach { reg ->
            if (reg.applicantUid.isNotBlank()) uids.add(reg.applicantUid)
        }
        teamIds.forEach { teamId ->
            runCatching {
                val team = db.collection("teams").document(teamId).get().await().toObject(Team::class.java)
                team?.memberUids?.forEach { mUid ->
                    if (mUid.isNotBlank()) uids.add(mUid)
                }
            }
        }
        return uids.take(60)
    }

    private suspend fun sendAutoTournamentNotification(
        recipientUid: String,
        senderUid: String,
        title: String,
        message: String,
        tournamentId: String
    ) {
        if (recipientUid.isBlank() || senderUid.isBlank() || recipientUid == senderUid) return
        val notifRef = db.collection("users").document(recipientUid).collection("notifications").document()
        runCatching {
            notifRef.set(
                mapOf(
                    "userId" to recipientUid,
                    "senderUid" to senderUid,
                    "type" to NotificationType.TOURNAMENT.name,
                    "title" to title.take(100),
                    "message" to message.take(400),
                    "readStatus" to false,
                    "refId" to tournamentId.take(128),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }
    }

    suspend fun getOrCreatePrivateCode(tournament: Tournament): Result<String> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val isAdminUser = tournament.hostUid == uid || runCatching {
            db.collection("admins").document(uid).get().await().exists()
        }.getOrDefault(false)
        if (!isAdminUser) {
            return Result.failure(IllegalStateException("Only the organizer can view or manage the invite QR."))
        }
        val savedCode = prefs?.getPrivateAccessCode(tournament.id)
        val candidates = listOfNotNull(
            savedCode,
            QrCodeUtils.derivePrivateCode("TRN", tournament.id, tournament.hostUid)
        ).distinct()

        return try {
            for (candidate in candidates) {
                val snap = db.collection("private_codes").document(candidate).get().await()
                if (snap.exists() && (snap.getString("hostUid") == tournament.hostUid || isAdminUser)) {
                    prefs?.savePrivateAccessCode(tournament.id, candidate)
                    return Result.success(candidate)
                }
            }
            val code = candidates.firstOrNull() ?: QrCodeUtils.derivePrivateCode("TRN", tournament.id, tournament.hostUid)
            val privateCode = PrivateCode(
                targetType = "TOURNAMENT",
                targetId = tournament.id,
                hostUid = tournament.hostUid.ifBlank { uid },
                title = tournament.title.ifBlank { "Private Tournament" }
            )
            db.collection("private_codes").document(code).set(privateCode.toCreateMap()).await()
            prefs?.savePrivateAccessCode(tournament.id, code)
            Result.success(code)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "private_codes")
            Result.failure(e)
        }
    }

    suspend fun regeneratePrivateCode(tournament: Tournament): Result<String> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val isAdminUser = tournament.hostUid == uid || runCatching {
            db.collection("admins").document(uid).get().await().exists()
        }.getOrDefault(false)
        if (!isAdminUser) {
            return Result.failure(IllegalStateException("Only the organizer can regenerate the invite code."))
        }
        val oldCodes = listOfNotNull(
            prefs?.getPrivateAccessCode(tournament.id),
            QrCodeUtils.derivePrivateCode("TRN", tournament.id, tournament.hostUid)
        ).distinct()
        return try {
            oldCodes.forEach { oldCode ->
                runCatching {
                    val snap = db.collection("private_codes").document(oldCode).get().await()
                    if (snap.exists() && (snap.getString("hostUid") == tournament.hostUid || isAdminUser)) {
                        db.collection("private_codes").document(oldCode).delete().await()
                    }
                }
            }
            var newCode = QrCodeUtils.generateRandomCode("TRN")
            repeat(3) {
                val existing = db.collection("private_codes").document(newCode).get().await()
                if (!existing.exists()) return@repeat
                newCode = QrCodeUtils.generateRandomCode("TRN")
            }
            val privateCode = PrivateCode(
                targetType = "TOURNAMENT",
                targetId = tournament.id,
                hostUid = tournament.hostUid.ifBlank { uid },
                title = tournament.title.ifBlank { "Private Tournament" }
            )
            db.collection("private_codes").document(newCode).set(privateCode.toCreateMap()).await()
            prefs?.savePrivateAccessCode(tournament.id, newCode)
            Result.success(newCode)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "private_codes")
            Result.failure(e)
        }
    }
}
