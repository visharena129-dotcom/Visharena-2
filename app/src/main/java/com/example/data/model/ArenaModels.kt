package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

enum class ProfileVisibility { PUBLIC, PRIVATE }
enum class TournamentFormat { LEAGUE, GROUPS, KNOCKOUT }
enum class RegistrationMethod { INDIVIDUAL, TEAM }
enum class ApprovalMode { AUTOMATIC, MANUAL }
enum class ContentVisibility { PUBLIC, PRIVATE }
enum class TournamentVisibility { PUBLIC, PRIVATE, UNLISTED }
enum class CompetitionType { INDIVIDUAL, TEAM, BOTH }
enum class TournamentStatus { DRAFT, PENDING_APPROVAL, UPCOMING, ONGOING, PAUSED, COMPLETED, CANCELLED }
enum class RegistrationStatus { PENDING, APPROVED, REJECTED, WAITLISTED, CANCELLED, WITHDRAWN, DISQUALIFIED }
enum class MatchStatus { SCHEDULED, READY, LIVE, AWAITING_RESULTS, COMPLETED, POSTPONED, CANCELLED, UNDER_DISPUTE }
enum class BroadcastMode { SCREEN, CAMERA, SCREEN_FACECAM, CAMERA_ONLY }
enum class BroadcastStatus { LIVE, SCHEDULED, ENDED, RECORDED }
enum class NotificationType { FOLLOW, TOURNAMENT, LIVE, TEAM, SYSTEM, ADMIN }
enum class OrganizerStatus { PENDING, ACTIVE, RESTRICTED, SUSPENDED, REVOKED }
enum class OrganizerActivationMode { AUTOMATIC, APPROVAL, INVITE_ONLY }
enum class DisputeStatus { SUBMITTED, UNDER_REVIEW, AWAITING_EVIDENCE, RESOLVED, REJECTED, ESCALATED }

inline fun <reified T : Enum<T>> safeEnumValueOf(raw: String?, default: T): T =
    enumValues<T>().firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: default

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val username: String = "",
    val displayName: String = "",
    val bio: String = "",
    val avatarAssetId: String = "avatar_cyber_1",
    val photoUrl: String? = null,
    val gamingInterests: List<String> = emptyList(),
    val visibility: String = ProfileVisibility.PUBLIC.name,
    val followersCount: Long = 0L,
    val followingCount: Long = 0L,
    val totalBroadcasts: Long = 0L,
    val tournamentsPlayed: Long = 0L,
    val tournamentsWon: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> = mapOf(
        "userId" to userId,
        "username" to username,
        "displayName" to displayName,
        "bio" to bio,
        "avatarAssetId" to avatarAssetId,
        "photoUrl" to photoUrl,
        "gamingInterests" to gamingInterests.take(10),
        "visibility" to visibility,
        "followersCount" to followersCount,
        "followingCount" to followingCount,
        "totalBroadcasts" to totalBroadcasts,
        "tournamentsPlayed" to tournamentsPlayed,
        "tournamentsWon" to tournamentsWon,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    ).filterValues { it != null }.mapValues { it.value!! }
}

@Keep
@IgnoreExtraProperties
data class PrivateAccount(
    @DocumentId val id: String = "",
    val userId: String = "",
    val email: String = "",
    val fcmToken: String = "",
    val notifyTournaments: Boolean = true,
    val notifyLive: Boolean = true,
    val notifyTeams: Boolean = true,
    val notifyFollows: Boolean = true,
    val blockedUids: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> = buildMap {
        put("userId", userId)
        put("email", email)
        if (fcmToken.isNotBlank()) put("fcmToken", fcmToken.take(512))
        put("notifyTournaments", notifyTournaments)
        put("notifyLive", notifyLive)
        put("notifyTeams", notifyTeams)
        put("notifyFollows", notifyFollows)
        put("blockedUids", blockedUids.take(100))
        put("createdAt", FieldValue.serverTimestamp())
        put("updatedAt", FieldValue.serverTimestamp())
    }
}

@Keep
@IgnoreExtraProperties
data class ArenaNotification(
    @DocumentId val id: String = "",
    val userId: String = "",
    val senderUid: String = "",
    val type: String = NotificationType.SYSTEM.name,
    val title: String = "",
    val message: String = "",
    val readStatus: Boolean = false,
    val refId: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> = mapOf(
        "userId" to userId,
        "senderUid" to senderUid,
        "type" to type,
        "title" to title.take(100),
        "message" to message.take(400),
        "readStatus" to readStatus,
        "refId" to refId,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    ).filterValues { it != null }.mapValues { it.value!! }
}

@Keep
@IgnoreExtraProperties
data class AdminAnnouncement(
    @DocumentId val id: String = "",
    val title: String = "",
    val message: String = "",
    val category: String = "GENERAL",
    val priority: String = "HIGH",
    val active: Boolean = true,
    val targetUid: String? = null,
    val senderUid: String = "",
    val senderName: String = "Vish Arena Admin",
    val refId: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> = mapOf(
        "title" to title.take(100),
        "message" to message.take(500),
        "category" to category,
        "priority" to priority,
        "active" to active,
        "targetUid" to targetUid?.take(128),
        "senderUid" to senderUid,
        "senderName" to senderName.take(60),
        "refId" to refId?.take(128),
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    ).filterValues { it != null }.mapValues { it.value!! }
}

@Keep
@IgnoreExtraProperties
data class Game(
    @DocumentId val id: String = "",
    val name: String = "",
    val category: String = "",
    val description: String = "",
    val supportedPlatform: String = "Android",
    val coverKey: String = "banner_esports_1",
    val creatorUid: String = "",
    val approvalStatus: String = "APPROVED",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> = mapOf(
        "name" to name.take(60),
        "category" to category.take(40),
        "description" to description.take(400),
        "supportedPlatform" to supportedPlatform.take(40),
        "coverKey" to coverKey,
        "creatorUid" to creatorUid,
        "approvalStatus" to approvalStatus,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )
}

@Keep
@IgnoreExtraProperties
data class Tournament(
    @DocumentId val id: String = "",
    val hostUid: String = "",
    val hostUsername: String = "",
    val title: String = "",
    val gameId: String = "",
    val gameName: String = "",
    val description: String = "",
    val coverKey: String = "banner_esports_1",
    val format: String = TournamentFormat.KNOCKOUT.name,
    val registrationMethod: String = RegistrationMethod.INDIVIDUAL.name,
    val approvalMode: String = ApprovalMode.AUTOMATIC.name,
    val visibility: String = ContentVisibility.PUBLIC.name,
    val maxParticipants: Long = 16L,
    val participantCount: Long = 0L,
    val startDateMillis: Long = System.currentTimeMillis(),
    val registrationDeadlineMillis: Long = System.currentTimeMillis(),
    val rulesText: String = "",
    val prizeDetails: String = "",
    val status: String = TournamentStatus.UPCOMING.name,
    val likesCount: Long = 0L,
    val authorizedUids: List<String> = emptyList(),
    val competitionType: String = CompetitionType.INDIVIDUAL.name,
    val registrationOpenMillis: Long = 0L,
    val endDateMillis: Long = 0L,
    val minTeamSize: Long = 1L,
    val maxTeamSize: Long = 5L,
    val matchIntervalMinutes: Long = 60L,
    val timezoneId: String = "UTC",
    val contactInfo: String = "",
    val posterKey: String = "",
    val chatEnabled: Boolean = true,
    val chatCompetitorsOnly: Boolean = false,
    val mutedUids: List<String> = emptyList(),
    val assignedManagerUids: List<String> = emptyList(),
    val waitlistEnabled: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> = buildMap {
        put("hostUid", hostUid)
        put("hostUsername", hostUsername.take(50))
        put("title", title.take(80))
        put("gameId", gameId)
        put("gameName", gameName.take(60))
        put("description", description.take(800))
        put("coverKey", coverKey)
        put("format", format)
        put("registrationMethod", registrationMethod)
        put("approvalMode", approvalMode)
        put("visibility", visibility)
        put("maxParticipants", maxParticipants.coerceIn(0L, 256L))
        put("participantCount", participantCount.coerceAtLeast(0L))
        put("startDateMillis", startDateMillis.coerceAtLeast(1L))
        put("registrationDeadlineMillis", registrationDeadlineMillis.coerceAtLeast(1L))
        put("rulesText", rulesText.take(1000))
        put("prizeDetails", prizeDetails.take(200))
        put("status", status)
        put("likesCount", likesCount.coerceAtLeast(0L))
        put("authorizedUids", authorizedUids.ifEmpty { listOf(hostUid) }.take(100))
        put("competitionType", competitionType)
        if (registrationOpenMillis > 0L) put("registrationOpenMillis", registrationOpenMillis)
        if (endDateMillis > 0L) put("endDateMillis", endDateMillis)
        put("minTeamSize", minTeamSize.coerceIn(1L, 25L))
        put("maxTeamSize", maxTeamSize.coerceIn(1L, 25L))
        put("matchIntervalMinutes", matchIntervalMinutes.coerceIn(5L, 1440L))
        if (timezoneId.isNotBlank()) put("timezoneId", timezoneId.take(60))
        if (contactInfo.isNotBlank()) put("contactInfo", contactInfo.take(160))
        if (posterKey.isNotBlank()) put("posterKey", posterKey.take(500))
        put("chatEnabled", chatEnabled)
        put("chatCompetitorsOnly", chatCompetitorsOnly)
        if (mutedUids.isNotEmpty()) put("mutedUids", mutedUids.take(200))
        if (assignedManagerUids.isNotEmpty()) put("assignedManagerUids", assignedManagerUids.take(20))
        put("waitlistEnabled", waitlistEnabled)
        put("createdAt", FieldValue.serverTimestamp())
        put("updatedAt", FieldValue.serverTimestamp())
    }
}

@Keep
@IgnoreExtraProperties
data class TournamentRegistration(
    @DocumentId val id: String = "",
    val tournamentId: String = "",
    val hostUid: String = "",
    val applicantUid: String = "",
    val applicantName: String = "",
    val teamId: String? = null,
    val teamName: String? = null,
    val rosterNames: List<String> = emptyList(),
    val status: String = RegistrationStatus.PENDING.name,
    val note: String? = null,
    val assignedNumber: String? = null,
    val groupName: String? = null,
    val eligibilityVerified: Boolean = false,
    val infoRequestNote: String? = null,
    val checkedIn: Boolean = false,
    val checkedInAtMillis: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> = buildMap {
        put("tournamentId", tournamentId)
        put("hostUid", hostUid)
        put("applicantUid", applicantUid)
        put("applicantName", applicantName.take(60))
        teamId?.let { put("teamId", it) }
        teamName?.let { put("teamName", it.take(60)) }
        put("rosterNames", rosterNames.take(10))
        put("status", status)
        note?.let { put("note", it.take(300)) }
        assignedNumber?.takeIf { it.isNotBlank() }?.let { put("assignedNumber", it.take(20)) }
        groupName?.takeIf { it.isNotBlank() }?.let { put("groupName", it.take(40)) }
        put("eligibilityVerified", eligibilityVerified)
        infoRequestNote?.takeIf { it.isNotBlank() }?.let { put("infoRequestNote", it.take(300)) }
        put("checkedIn", checkedIn)
        put("checkedInAtMillis", checkedInAtMillis.coerceAtLeast(0L))
        put("createdAt", FieldValue.serverTimestamp())
        put("updatedAt", FieldValue.serverTimestamp())
    }
}

@Keep
@IgnoreExtraProperties
data class TournamentMatch(
    @DocumentId val id: String = "",
    val tournamentId: String = "",
    val hostUid: String = "",
    val visibility: String = ContentVisibility.PUBLIC.name,
    val authorizedUids: List<String> = emptyList(),
    val roundNumber: Long = 1L,
    val groupName: String = "Round 1",
    val participantAId: String = "",
    val participantAName: String = "",
    val participantBId: String = "",
    val participantBName: String = "",
    val scoreA: Long = 0L,
    val scoreB: Long = 0L,
    val winnerId: String = "",
    val winnerName: String = "",
    val status: String = MatchStatus.SCHEDULED.name,
    val linkedBroadcastId: String = "",
    val scheduledTimeMillis: Long = 0L,
    val announcement: String = "",
    val matchNumber: Long = 0L,
    val roomCode: String = "",
    val roomAccessType: String = "PUBLIC",
    val roomExpiresAtMillis: Long = 0L,
    val roomAuthorizedUids: List<String> = emptyList(),
    val evidenceUrl: String = "",
    val progressionFrozen: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> = buildMap {
        put("tournamentId", tournamentId)
        put("hostUid", hostUid)
        put("visibility", visibility)
        put("authorizedUids", authorizedUids.ifEmpty { listOf(hostUid) }.take(100))
        put("roundNumber", roundNumber.coerceIn(1L, 32L))
        put("groupName", groupName.take(40))
        put("participantAId", participantAId)
        put("participantAName", participantAName.take(60))
        put("participantBId", participantBId)
        put("participantBName", participantBName.take(60))
        put("scoreA", scoreA.coerceIn(0L, 9999L))
        put("scoreB", scoreB.coerceIn(0L, 9999L))
        put("winnerId", winnerId)
        put("winnerName", winnerName.take(60))
        put("status", status)
        put("linkedBroadcastId", linkedBroadcastId)
        put("scheduledTimeMillis", scheduledTimeMillis.coerceAtLeast(0L))
        put("announcement", announcement.take(300))
        if (matchNumber > 0L) put("matchNumber", matchNumber.coerceIn(1L, 9999L))
        if (roomCode.isNotBlank()) put("roomCode", roomCode.take(40))
        put("roomAccessType", roomAccessType)
        if (roomExpiresAtMillis > 0L) put("roomExpiresAtMillis", roomExpiresAtMillis)
        if (roomAuthorizedUids.isNotEmpty()) put("roomAuthorizedUids", roomAuthorizedUids.take(100))
        if (evidenceUrl.isNotBlank()) put("evidenceUrl", evidenceUrl.take(500))
        put("progressionFrozen", progressionFrozen)
        put("createdAt", FieldValue.serverTimestamp())
        put("updatedAt", FieldValue.serverTimestamp())
    }
}

@Keep
@IgnoreExtraProperties
data class TournamentStanding(
    @DocumentId val id: String = "",
    val tournamentId: String = "",
    val hostUid: String = "",
    val visibility: String = ContentVisibility.PUBLIC.name,
    val authorizedUids: List<String> = emptyList(),
    val participantId: String = "",
    val participantName: String = "",
    val groupName: String = "League",
    val played: Long = 0L,
    val wins: Long = 0L,
    val draws: Long = 0L,
    val losses: Long = 0L,
    val points: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> = mapOf(
        "tournamentId" to tournamentId,
        "hostUid" to hostUid,
        "visibility" to visibility,
        "authorizedUids" to authorizedUids.ifEmpty { listOf(hostUid) }.take(100),
        "participantId" to participantId,
        "participantName" to participantName.take(60),
        "groupName" to groupName.take(40),
        "played" to played.coerceAtLeast(0L),
        "wins" to wins.coerceAtLeast(0L),
        "draws" to draws.coerceAtLeast(0L),
        "losses" to losses.coerceAtLeast(0L),
        "points" to points.coerceAtLeast(0L),
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )
}

@Keep
@IgnoreExtraProperties
data class Broadcast(
    @DocumentId val id: String = "",
    val hostUid: String = "",
    val hostUsername: String = "",
    val hostAvatarKey: String = "avatar_cyber_1",
    val title: String = "",
    val description: String = "",
    val gameId: String = "",
    val gameName: String = "",
    val tournamentId: String = "",
    val matchId: String = "",
    val visibility: String = ContentVisibility.PUBLIC.name,
    val broadcastMode: String = BroadcastMode.SCREEN_FACECAM.name,
    val micEnabled: Boolean = true,
    val facecamEnabled: Boolean = true,
    val coverKey: String = "banner_esports_2",
    val status: String = BroadcastStatus.LIVE.name,
    val agoraChannel: String = "",
    val viewerCount: Long = 1L,
    val likesCount: Long = 0L,
    val authorizedUids: List<String> = emptyList(),
    val recordingDurationSec: Long = 0L,
    val videoUrl: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> = buildMap {
        put("hostUid", hostUid)
        put("hostUsername", hostUsername.take(50))
        put("hostAvatarKey", hostAvatarKey)
        put("title", title.take(100))
        put("description", description.take(500))
        put("gameId", gameId)
        put("gameName", gameName.take(60))
        put("tournamentId", tournamentId)
        put("matchId", matchId)
        put("visibility", visibility)
        put("broadcastMode", broadcastMode)
        put("micEnabled", micEnabled)
        put("facecamEnabled", facecamEnabled)
        put("coverKey", coverKey)
        put("status", status)
        put("agoraChannel", agoraChannel.take(64))
        put("viewerCount", viewerCount.coerceAtLeast(0L))
        put("likesCount", likesCount.coerceAtLeast(0L))
        put("authorizedUids", authorizedUids.ifEmpty { listOf(hostUid) }.take(100))
        put("recordingDurationSec", recordingDurationSec.coerceAtLeast(0L))
        if (!videoUrl.isNullOrBlank()) put("videoUrl", videoUrl.take(500))
        put("createdAt", FieldValue.serverTimestamp())
        put("updatedAt", FieldValue.serverTimestamp())
    }
}

@Keep
@IgnoreExtraProperties
data class LiveChatMessage(
    @DocumentId val id: String = "",
    val broadcastId: String = "",
    val hostUid: String = "",
    val visibility: String = ContentVisibility.PUBLIC.name,
    val authorizedUids: List<String> = emptyList(),
    val senderUid: String = "",
    val senderUsername: String = "",
    val senderAvatarKey: String = "avatar_cyber_1",
    val text: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> = mapOf(
        "broadcastId" to broadcastId,
        "hostUid" to hostUid,
        "visibility" to visibility,
        "authorizedUids" to authorizedUids.ifEmpty { listOf(hostUid) }.take(100),
        "senderUid" to senderUid,
        "senderUsername" to senderUsername.take(50),
        "senderAvatarKey" to senderAvatarKey,
        "text" to text.take(300),
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )
}

@Keep
@IgnoreExtraProperties
data class PrivateCode(
    @DocumentId val id: String = "",
    val targetType: String = "BROADCAST",
    val targetId: String = "",
    val hostUid: String = "",
    val title: String = "",
    val tournamentId: String = "",
    val expiresAtMillis: Long = 0L,
    val revoked: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> = buildMap {
        put("targetType", targetType)
        put("targetId", targetId)
        put("hostUid", hostUid)
        put("title", title.take(100))
        if (tournamentId.isNotBlank()) put("tournamentId", tournamentId.take(128))
        if (expiresAtMillis > 0L) put("expiresAtMillis", expiresAtMillis)
        put("revoked", revoked)
        put("createdAt", FieldValue.serverTimestamp())
        put("updatedAt", FieldValue.serverTimestamp())
    }
}

@Keep
@IgnoreExtraProperties
data class Team(
    @DocumentId val id: String = "",
    val name: String = "",
    val tag: String = "",
    val description: String = "",
    val logoKey: String = "team_emblem_1",
    val visibility: String = "PUBLIC",
    val leaderUid: String = "",
    val leaderName: String = "",
    val memberUids: List<String> = emptyList(),
    val memberNames: List<String> = emptyList(),
    val invitedUids: List<String> = emptyList(),
    val wins: Long = 0L,
    val tournamentsPlayed: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> = mapOf(
        "name" to name.take(50),
        "tag" to tag.take(6),
        "description" to description.take(400),
        "logoKey" to logoKey,
        "visibility" to visibility,
        "leaderUid" to leaderUid,
        "leaderName" to leaderName.take(50),
        "memberUids" to memberUids.take(25),
        "memberNames" to memberNames.take(25),
        "invitedUids" to invitedUids.take(25),
        "wins" to wins.coerceAtLeast(0L),
        "tournamentsPlayed" to tournamentsPlayed.coerceAtLeast(0L),
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )
}

@Keep
@IgnoreExtraProperties
data class Follow(
    @DocumentId val id: String = "",
    val followerUid: String = "",
    val targetUid: String = "",
    val followerUsername: String = "",
    val targetUsername: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> = mapOf(
        "followerUid" to followerUid,
        "targetUid" to targetUid,
        "followerUsername" to followerUsername.take(50),
        "targetUsername" to targetUsername.take(50),
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )
}

@Keep
@IgnoreExtraProperties
data class Conversation(
    @DocumentId val id: String = "",
    val participantUids: List<String> = emptyList(),
    val participantNames: Map<String, String> = emptyMap(),
    val lastMessage: String = "",
    val lastSenderUid: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> = mapOf(
        "participantUids" to participantUids.take(2),
        "participantNames" to participantNames,
        "lastMessage" to lastMessage.take(300),
        "lastSenderUid" to lastSenderUid,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )
}

@Keep
@IgnoreExtraProperties
data class DirectMessage(
    @DocumentId val id: String = "",
    val senderUid: String = "",
    val senderName: String = "",
    val text: String = "",
    val participantUids: List<String> = emptyList(),
    val readBy: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> = mapOf(
        "senderUid" to senderUid,
        "senderName" to senderName.take(50),
        "text" to text.take(500),
        "participantUids" to participantUids.take(2),
        "readBy" to readBy.take(2),
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )
}

@Keep
@IgnoreExtraProperties
data class OrganizerProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val username: String = "",
    val displayName: String = "",
    val photoUrl: String? = null,
    val avatarAssetId: String = "avatar_cyber_1",
    val organizerBio: String = "",
    val country: String = "",
    val contactEmail: String = "",
    val contactPhone: String = "",
    val status: String = OrganizerStatus.ACTIVE.name,
    val acceptedTerms: Boolean = false,
    val acceptedRules: Boolean = false,
    val assignedByUid: String = "",
    val assignedTournamentIds: List<String> = emptyList(),
    val defaultFormat: String = TournamentFormat.KNOCKOUT.name,
    val defaultCompetitionType: String = CompetitionType.INDIVIDUAL.name,
    val defaultRegMethod: String = RegistrationMethod.INDIVIDUAL.name,
    val defaultApprovalMode: String = ApprovalMode.AUTOMATIC.name,
    val defaultVisibility: String = ContentVisibility.PUBLIC.name,
    val defaultMaxParticipants: Long = 16L,
    val defaultMatchIntervalMinutes: Long = 60L,
    val notifyOrganizerAlerts: Boolean = true,
    val tournamentsCreatedCount: Long = 0L,
    val completedTournamentsCount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> = buildMap {
        put("userId", userId)
        put("username", username.take(30))
        put("displayName", displayName.take(50))
        photoUrl?.takeIf { it.isNotBlank() }?.let { put("photoUrl", it.take(500)) }
        put("avatarAssetId", avatarAssetId.take(80))
        put("organizerBio", organizerBio.take(400))
        put("country", country.take(60))
        put("contactEmail", contactEmail.take(160))
        put("contactPhone", contactPhone.take(40))
        put("status", status)
        put("acceptedTerms", acceptedTerms)
        put("acceptedRules", acceptedRules)
        if (assignedByUid.isNotBlank()) put("assignedByUid", assignedByUid)
        if (assignedTournamentIds.isNotEmpty()) put("assignedTournamentIds", assignedTournamentIds.take(50))
        put("defaultFormat", defaultFormat)
        put("defaultCompetitionType", defaultCompetitionType)
        put("defaultRegMethod", defaultRegMethod)
        put("defaultApprovalMode", defaultApprovalMode)
        put("defaultVisibility", defaultVisibility)
        put("defaultMaxParticipants", defaultMaxParticipants.coerceIn(0L, 256L))
        put("defaultMatchIntervalMinutes", defaultMatchIntervalMinutes.coerceIn(5L, 1440L))
        put("notifyOrganizerAlerts", notifyOrganizerAlerts)
        put("tournamentsCreatedCount", tournamentsCreatedCount.coerceAtLeast(0L))
        put("completedTournamentsCount", completedTournamentsCount.coerceAtLeast(0L))
        put("createdAt", FieldValue.serverTimestamp())
        put("updatedAt", FieldValue.serverTimestamp())
    }
}

@Keep
@IgnoreExtraProperties
data class PlatformSettings(
    @DocumentId val id: String = "",
    val activationMode: String = OrganizerActivationMode.AUTOMATIC.name,
    val requireVerifiedEmail: Boolean = false,
    val updatedByUid: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> = mapOf(
        "activationMode" to activationMode,
        "requireVerifiedEmail" to requireVerifiedEmail,
        "updatedByUid" to updatedByUid,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )
}

@Keep
@IgnoreExtraProperties
data class MatchDispute(
    @DocumentId val id: String = "",
    val tournamentId: String = "",
    val hostUid: String = "",
    val matchId: String = "",
    val matchTitle: String = "",
    val visibility: String = ContentVisibility.PUBLIC.name,
    val authorizedUids: List<String> = emptyList(),
    val reporterUid: String = "",
    val reporterName: String = "",
    val respondentName: String = "",
    val reason: String = "",
    val details: String = "",
    val evidenceUrl: String? = null,
    val status: String = DisputeStatus.SUBMITTED.name,
    val resolutionNotes: String = "",
    val resolvedByUid: String = "",
    val resolvedByName: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> = buildMap {
        put("tournamentId", tournamentId)
        put("hostUid", hostUid)
        put("matchId", matchId)
        put("matchTitle", matchTitle.take(120))
        put("visibility", visibility)
        put("authorizedUids", authorizedUids.ifEmpty { listOf(hostUid) }.take(100))
        put("reporterUid", reporterUid)
        put("reporterName", reporterName.take(60))
        put("respondentName", respondentName.take(60))
        put("reason", reason.take(100))
        put("details", details.take(600))
        evidenceUrl?.takeIf { it.isNotBlank() }?.let { put("evidenceUrl", it.take(500)) }
        put("status", status)
        put("resolutionNotes", resolutionNotes.take(500))
        if (resolvedByUid.isNotBlank()) put("resolvedByUid", resolvedByUid)
        if (resolvedByName.isNotBlank()) put("resolvedByName", resolvedByName.take(60))
        put("createdAt", FieldValue.serverTimestamp())
        put("updatedAt", FieldValue.serverTimestamp())
    }
}

@Keep
@IgnoreExtraProperties
data class TournamentAnnouncement(
    @DocumentId val id: String = "",
    val tournamentId: String = "",
    val hostUid: String = "",
    val visibility: String = ContentVisibility.PUBLIC.name,
    val authorizedUids: List<String> = emptyList(),
    val senderUid: String = "",
    val senderName: String = "",
    val title: String = "",
    val message: String = "",
    val recipientScope: String = "ALL",
    val recipientCount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> = mapOf(
        "tournamentId" to tournamentId,
        "hostUid" to hostUid,
        "visibility" to visibility,
        "authorizedUids" to authorizedUids.ifEmpty { listOf(hostUid) }.take(100),
        "senderUid" to senderUid,
        "senderName" to senderName.take(60),
        "title" to title.take(100),
        "message" to message.take(500),
        "recipientScope" to recipientScope,
        "recipientCount" to recipientCount.coerceAtLeast(0L),
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )
}

@Keep
@IgnoreExtraProperties
data class TournamentChatMessage(
    @DocumentId val id: String = "",
    val tournamentId: String = "",
    val hostUid: String = "",
    val matchId: String = "GENERAL",
    val visibility: String = ContentVisibility.PUBLIC.name,
    val authorizedUids: List<String> = emptyList(),
    val senderUid: String = "",
    val senderUsername: String = "",
    val senderAvatarKey: String = "avatar_cyber_1",
    val text: String = "",
    val pinned: Boolean = false,
    val hidden: Boolean = false,
    val reportedByUids: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> = mapOf(
        "tournamentId" to tournamentId,
        "hostUid" to hostUid,
        "matchId" to matchId.take(128),
        "visibility" to visibility,
        "authorizedUids" to authorizedUids.ifEmpty { listOf(hostUid) }.take(100),
        "senderUid" to senderUid,
        "senderUsername" to senderUsername.take(50),
        "senderAvatarKey" to senderAvatarKey.take(500),
        "text" to text.take(300),
        "pinned" to pinned,
        "hidden" to hidden,
        "reportedByUids" to reportedByUids.take(50),
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )
}
