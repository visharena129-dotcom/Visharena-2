package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.ArenaPreferences
import com.example.data.model.AdminAnnouncement
import com.example.data.model.ArenaNotification
import com.example.data.model.Broadcast
import com.example.data.model.Conversation
import com.example.data.model.DirectMessage
import com.example.data.model.Follow
import com.example.data.model.PrivateAccount
import com.example.data.model.ProfileVisibility
import com.example.data.model.Team
import com.example.data.model.Tournament
import com.example.data.model.UserProfile
import com.example.data.remote.BroadcastRepository
import com.example.data.remote.TournamentRepository
import com.example.data.remote.UserCommunityRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class ProfileCommunityViewModel(
    private val userRepo: UserCommunityRepository,
    private val tourneyRepo: TournamentRepository,
    private val broadcastRepo: BroadcastRepository,
    private val prefs: ArenaPreferences,
    private val currentUserId: String
) : ViewModel() {

    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val events = _events.asSharedFlow()

    private val _selectedConversationId = MutableStateFlow<String?>(null)

    val userProfile: StateFlow<UserProfile?> = userRepo.observeUserProfile(currentUserId)
        .catch { emit(null) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)

    val privateAccount: StateFlow<PrivateAccount?> = userRepo.observePrivateAccount(currentUserId)
        .catch { emit(null) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)

    val publicUsers: StateFlow<List<UserProfile>> = userRepo.observePublicUsers()
        .catch { emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val following: StateFlow<List<Follow>> = userRepo.observeFollowing(currentUserId)
        .catch { emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val followers: StateFlow<List<Follow>> = userRepo.observeFollowers(currentUserId)
        .catch { emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val notifications: StateFlow<List<ArenaNotification>> = userRepo.observeNotifications(currentUserId)
        .catch { emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val adminAnnouncements: StateFlow<List<AdminAnnouncement>> = userRepo.observeAdminAnnouncements(currentUserId)
        .catch { emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val isAdmin: StateFlow<Boolean> = userRepo.observeIsAdmin(currentUserId)
        .catch { emit(false) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), false)

    val myBroadcasts: StateFlow<List<Broadcast>> = broadcastRepo.observeMyBroadcasts(currentUserId)
        .catch { emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val myOrganizedTournaments: StateFlow<List<Tournament>> = tourneyRepo.observeMyOrganizedTournaments(currentUserId)
        .catch { emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val publicTeams: StateFlow<List<Team>> = userRepo.observePublicTeams()
        .catch { emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val myTeams: StateFlow<List<Team>> = userRepo.observeMyTeams(currentUserId)
        .catch { emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val teamInvites: StateFlow<List<Team>> = userRepo.observeTeamInvites(currentUserId)
        .catch { emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val conversations: StateFlow<List<Conversation>> = userRepo.observeConversations(currentUserId)
        .catch { emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val activeMessages: StateFlow<List<DirectMessage>> = _selectedConversationId
        .flatMapLatest { convId ->
            if (convId.isNullOrBlank()) flowOf(emptyList())
            else userRepo.observeMessages(convId, currentUserId)
        }
        .catch { emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val darkTheme: StateFlow<Boolean> = prefs.darkThemeFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), true)

    val recentSearches: StateFlow<List<String>> = prefs.recentSearchesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val deliveredPushIds: StateFlow<Set<String>> = prefs.deliveredPushIdsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptySet())

    val pushPrompted: StateFlow<Boolean> = prefs.pushPromptedFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), false)

    fun selectConversation(convId: String?) {
        _selectedConversationId.value = convId
    }

    fun updateProfile(
        username: String,
        displayName: String,
        bio: String,
        avatarAssetId: String,
        photoUrl: String?,
        interests: List<String>,
        visibility: ProfileVisibility
    ) {
        viewModelScope.launch {
            userRepo.updateUserProfile(username, displayName, bio, avatarAssetId, photoUrl, interests, visibility)
                .onSuccess { _events.tryEmit("Profile updated") }
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Failed to update profile") }
        }
    }

    fun updateNotificationPrefs(tournaments: Boolean, live: Boolean, teams: Boolean, follows: Boolean) {
        viewModelScope.launch {
            userRepo.updateNotificationPreferences(tournaments, live, teams, follows)
                .onSuccess { _events.tryEmit("Notification preferences saved") }
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Failed to save preferences") }
        }
    }

    fun toggleBlockUser(targetUid: String, block: Boolean) {
        viewModelScope.launch {
            userRepo.toggleBlockUser(targetUid, block)
                .onSuccess { _events.tryEmit(if (block) "User blocked" else "User unblocked") }
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Action failed") }
        }
    }

    fun followUser(targetUid: String, targetUsername: String) {
        viewModelScope.launch {
            val myName = userProfile.value?.username ?: "Player"
            userRepo.followUser(myName, targetUid, targetUsername)
                .onSuccess { _events.tryEmit("Following $targetUsername") }
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Failed to follow") }
        }
    }

    fun unfollowUser(targetUid: String) {
        viewModelScope.launch {
            userRepo.unfollowUser(targetUid)
                .onSuccess { _events.tryEmit("Unfollowed") }
        }
    }

    fun markAllNotificationsRead() {
        viewModelScope.launch {
            val unreadIds = notifications.value.filter { !it.readStatus }.map { it.id }
            if (unreadIds.isNotEmpty()) {
                userRepo.markAllNotificationsRead(currentUserId, unreadIds)
            }
        }
    }

    fun syncFcmToken(token: String) {
        viewModelScope.launch {
            userRepo.syncFcmToken(token)
        }
    }

    fun markPushIdsDelivered(ids: Collection<String>) {
        viewModelScope.launch {
            prefs.markPushIdsDelivered(ids)
        }
    }

    fun setPushPrompted(prompted: Boolean) {
        viewModelScope.launch {
            prefs.setPushPrompted(prompted)
        }
    }

    fun publishAdminAnnouncement(title: String, message: String, category: String, priority: String) {
        viewModelScope.launch {
            val senderName = userProfile.value?.displayName?.ifBlank { "Vish Arena Admin" } ?: "Vish Arena Admin"
            userRepo.publishAdminAnnouncement(
                title = title,
                message = message,
                category = category,
                priority = priority,
                senderName = senderName
            )
                .onSuccess { _events.tryEmit("Admin push announcement published!") }
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Admin broadcast failed") }
        }
    }

    fun deactivateAdminAnnouncement(announcementId: String) {
        viewModelScope.launch {
            userRepo.deactivateAdminAnnouncement(announcementId)
                .onSuccess { _events.tryEmit("Announcement archived") }
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Failed to archive") }
        }
    }

    fun createTeam(name: String, tag: String, description: String, logoKey: String) {
        viewModelScope.launch {
            val myName = userProfile.value?.displayName?.ifBlank { userProfile.value?.username } ?: "Captain"
            userRepo.createTeam(name, tag, description, logoKey, myName)
                .onSuccess { _events.tryEmit("Team $name created!") }
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Failed to create team") }
        }
    }

    fun invitePlayerToTeam(teamId: String, teamName: String, targetUid: String) {
        viewModelScope.launch {
            userRepo.invitePlayerToTeam(teamId, teamName, targetUid)
                .onSuccess { _events.tryEmit("Invitation sent!") }
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Failed to invite player") }
        }
    }

    fun respondToTeamInvite(team: Team, accept: Boolean) {
        viewModelScope.launch {
            val myName = userProfile.value?.displayName?.ifBlank { userProfile.value?.username } ?: "Player"
            userRepo.respondToTeamInvite(team, accept, myName)
                .onSuccess { _events.tryEmit(if (accept) "Joined ${team.name}!" else "Invitation declined") }
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Failed to respond") }
        }
    }

    fun removeTeamMember(team: Team, memberUid: String) {
        viewModelScope.launch {
            userRepo.removeTeamMember(team, memberUid)
                .onSuccess { _events.tryEmit("Member removed") }
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Failed to remove member") }
        }
    }

    fun startConversation(otherUser: UserProfile, onOpened: (String) -> Unit) {
        viewModelScope.launch {
            val myName = userProfile.value?.displayName?.ifBlank { userProfile.value?.username } ?: "Player"
            userRepo.openOrCreateConversation(myName, otherUser.userId, otherUser.displayName.ifBlank { otherUser.username })
                .onSuccess { convId ->
                    _selectedConversationId.value = convId
                    onOpened(convId)
                }
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Could not open conversation") }
        }
    }

    fun sendDirectMessage(conversation: Conversation, text: String) {
        viewModelScope.launch {
            val myName = userProfile.value?.displayName?.ifBlank { userProfile.value?.username } ?: "Player"
            userRepo.sendDirectMessage(conversation, myName, text)
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Failed to send message") }
        }
    }

    fun submitReport(targetType: String, targetId: String, reason: String, details: String) {
        viewModelScope.launch {
            userRepo.submitReport(targetType, targetId, reason, details)
                .onSuccess { _events.tryEmit("Report submitted") }
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Report failed") }
        }
    }

    fun setDarkTheme(enabled: Boolean) {
        viewModelScope.launch { prefs.setDarkTheme(enabled) }
    }

    fun addRecentSearch(query: String) {
        viewModelScope.launch { prefs.addRecentSearch(query) }
    }

    fun clearRecentSearches() {
        viewModelScope.launch { prefs.clearRecentSearches() }
    }
}
