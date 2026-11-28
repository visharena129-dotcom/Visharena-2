package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.Broadcast
import com.example.data.model.BroadcastMode
import com.example.data.model.BroadcastStatus
import com.example.data.model.ContentVisibility
import com.example.data.model.Follow
import com.example.data.model.Game
import com.example.data.model.LiveChatMessage
import com.example.data.model.UiState
import com.example.data.model.UserProfile
import com.example.data.remote.BroadcastRepository
import com.example.data.remote.PrivateUnlockResult
import com.example.data.remote.TournamentRepository
import com.example.data.remote.UserCommunityRepository
import com.example.data.remote.unwrapFirestoreMessage
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class LiveViewModel(
    private val broadcastRepo: BroadcastRepository,
    private val tourneyRepo: TournamentRepository,
    private val userRepo: UserCommunityRepository,
    private val currentUserId: String
) : ViewModel() {

    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val events = _events.asSharedFlow()

    private val _selectedBroadcastId = MutableStateFlow<String?>(null)

    val currentUserProfile: StateFlow<UserProfile?> = userRepo.observeUserProfile(currentUserId)
        .catch { emit(null) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)

    val games: StateFlow<List<Game>> = tourneyRepo.observeApprovedGames()
        .catch { emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val followingUids: StateFlow<Set<String>> = userRepo.observeFollowing(currentUserId)
        .map { list -> list.map { it.targetUid }.toSet() }
        .catch { emit(emptySet()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptySet())

    val followerUids: StateFlow<List<String>> = userRepo.observeFollowers(currentUserId)
        .map { list -> list.map { it.followerUid } }
        .catch { emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val publicBroadcasts: StateFlow<UiState<List<Broadcast>>> = broadcastRepo.observePublicBroadcasts()
        .map<List<Broadcast>, UiState<List<Broadcast>>> { UiState.Success(it) }
        .catch { error -> emit(UiState.Error(unwrapFirestoreMessage(error, "Failed to load broadcasts"))) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val myBroadcasts: StateFlow<UiState<List<Broadcast>>> = broadcastRepo.observeMyBroadcasts(currentUserId)
        .map<List<Broadcast>, UiState<List<Broadcast>>> { UiState.Success(it) }
        .catch { error -> emit(UiState.Error(unwrapFirestoreMessage(error, "Failed to load your broadcasts"))) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val isAdmin: StateFlow<Boolean> = userRepo.observeIsAdmin(currentUserId)
        .catch { emit(false) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), false)

    val privateAuthorizedBroadcasts: StateFlow<List<Broadcast>> = isAdmin
        .flatMapLatest { admin ->
            if (admin) {
                broadcastRepo.observeAllBroadcastsForAdmin()
                    .map { list -> list.filter { it.visibility == ContentVisibility.PRIVATE.name } }
            } else {
                broadcastRepo.observeAuthorizedPrivateBroadcasts(currentUserId)
            }
        }
        .catch { emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val selectedBroadcast: StateFlow<Broadcast?> = _selectedBroadcastId
        .flatMapLatest { id ->
            if (id.isNullOrBlank()) flowOf(null)
            else broadcastRepo.observeBroadcast(id)
        }
        .catch { emit(null) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)

    val liveChatMessages: StateFlow<List<LiveChatMessage>> = combine(selectedBroadcast, isAdmin) { b, admin ->
        b to admin
    }.flatMapLatest { (b, admin) ->
        if (b == null) flowOf(emptyList())
        else broadcastRepo.observeLiveChat(b, currentUserId, admin)
    }
        .catch { emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    fun selectBroadcast(broadcastId: String?) {
        _selectedBroadcastId.value = broadcastId
    }

    fun startOrScheduleBroadcast(
        title: String,
        description: String,
        game: Game,
        visibility: ContentVisibility,
        mode: BroadcastMode,
        micEnabled: Boolean,
        facecamEnabled: Boolean,
        coverKey: String,
        status: BroadcastStatus,
        tournamentId: String = "",
        matchId: String = "",
        videoUrl: String? = null,
        recordingDurationSec: Long = 0L,
        onCreated: (broadcastId: String, privateCode: String?) -> Unit
    ) {
        viewModelScope.launch {
            val profile = currentUserProfile.value
            val hostUsername = profile?.username?.ifBlank { profile.displayName } ?: "Streamer"
            val hostAvatar = profile?.photoUrl?.takeIf { it.isNotBlank() }
                ?: profile?.avatarAssetId
                ?: "avatar_cyber_1"
            val result = broadcastRepo.startOrScheduleBroadcast(
                hostUsername = hostUsername,
                hostAvatarKey = hostAvatar,
                title = title,
                description = description,
                game = game,
                visibility = visibility,
                mode = mode,
                micEnabled = micEnabled,
                facecamEnabled = facecamEnabled,
                coverKey = coverKey,
                status = status,
                tournamentId = tournamentId,
                matchId = matchId,
                followerUids = followerUids.value,
                videoUrl = videoUrl,
                recordingDurationSec = recordingDurationSec
            )
            result.onSuccess { (id, code) ->
                if (tournamentId.isNotBlank() && matchId.isNotBlank()) {
                    tourneyRepo.linkBroadcastToMatch(tournamentId, matchId, id)
                }
                onCreated(id, code)
            }.onFailure { err ->
                _events.tryEmit(err.localizedMessage ?: "Failed to start broadcast")
            }
        }
    }

    fun attachRecordedVideo(broadcastId: String, videoUrl: String, durationSec: Long) {
        viewModelScope.launch {
            broadcastRepo.attachRecordedVideo(broadcastId, videoUrl, durationSec)
                .onSuccess { _events.tryEmit("VOD replay video attached & published!") }
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Failed to attach video") }
        }
    }

    fun updateBroadcastStatus(broadcastId: String, status: BroadcastStatus, durationSec: Long = 0L) {
        viewModelScope.launch {
            broadcastRepo.updateBroadcastStatus(broadcastId, status, durationSec)
                .onSuccess {
                    val label = when (status) {
                        BroadcastStatus.RECORDED -> "Broadcast ended & saved to Recorded Broadcasts"
                        BroadcastStatus.ENDED -> "Broadcast ended"
                        BroadcastStatus.LIVE -> "Broadcast is now LIVE!"
                        BroadcastStatus.SCHEDULED -> "Broadcast scheduled"
                    }
                    _events.tryEmit(label)
                }
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Failed to update broadcast") }
        }
    }

    fun updateControls(
        broadcastId: String,
        micEnabled: Boolean? = null,
        facecamEnabled: Boolean? = null,
        description: String? = null,
        visibility: ContentVisibility? = null
    ) {
        viewModelScope.launch {
            broadcastRepo.updateBroadcastControls(broadcastId, micEnabled, facecamEnabled, description, visibility)
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Control update failed") }
        }
    }

    fun joinViewer(broadcastId: String) {
        viewModelScope.launch { broadcastRepo.incrementViewer(broadcastId, 1L) }
    }

    fun leaveViewer(broadcastId: String) {
        viewModelScope.launch { broadcastRepo.incrementViewer(broadcastId, -1L) }
    }

    fun likeBroadcast(broadcastId: String) {
        viewModelScope.launch {
            broadcastRepo.likeBroadcast(broadcastId)
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Could not like broadcast") }
        }
    }

    fun sendChat(broadcast: Broadcast, text: String) {
        viewModelScope.launch {
            val profile = currentUserProfile.value
            broadcastRepo.sendLiveChatMessage(
                broadcast = broadcast,
                senderUsername = profile?.username?.ifBlank { profile.displayName } ?: "Viewer",
                senderAvatarKey = profile?.photoUrl?.takeIf { it.isNotBlank() }
                    ?: profile?.avatarAssetId
                    ?: "avatar_cyber_1",
                text = text
            ).onFailure { _events.tryEmit(it.localizedMessage ?: "Chat message failed") }
        }
    }

    fun toggleFollow(targetUid: String, targetUsername: String) {
        viewModelScope.launch {
            val myName = currentUserProfile.value?.username ?: "Player"
            val isFollowing = targetUid in followingUids.value
            val res = if (isFollowing) {
                userRepo.unfollowUser(targetUid)
            } else {
                userRepo.followUser(myName, targetUid, targetUsername)
            }
            res.onFailure { _events.tryEmit(it.localizedMessage ?: "Follow action failed") }
        }
    }

    fun unlockPrivateCode(code: String, onUnlocked: (PrivateUnlockResult) -> Unit) {
        viewModelScope.launch {
            broadcastRepo.unlockByPrivateCode(code)
                .onSuccess { onUnlocked(it) }
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Invalid access code") }
        }
    }

    fun loadPrivateCodeForBroadcast(broadcast: Broadcast, onLoaded: (String) -> Unit) {
        viewModelScope.launch {
            broadcastRepo.getOrCreatePrivateCode(broadcast)
                .onSuccess { onLoaded(it) }
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Unable to load private code") }
        }
    }

    fun regeneratePrivateCodeForBroadcast(broadcast: Broadcast, onRegenerated: (String) -> Unit) {
        viewModelScope.launch {
            broadcastRepo.regeneratePrivateCode(broadcast)
                .onSuccess {
                    _events.tryEmit("New private code & QR generated!")
                    onRegenerated(it)
                }
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Failed to regenerate code") }
        }
    }

    fun reportBroadcast(broadcastId: String, reason: String, details: String) {
        viewModelScope.launch {
            userRepo.submitReport("BROADCAST", broadcastId, reason, details)
                .onSuccess { _events.tryEmit("Report submitted for moderation review.") }
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Failed to submit report") }
        }
    }
}
