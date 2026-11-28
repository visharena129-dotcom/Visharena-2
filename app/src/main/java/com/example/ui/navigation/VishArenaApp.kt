package com.example.ui.navigation

import android.Manifest
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Sensors
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.R
import com.example.data.local.ArenaPreferences
import com.example.data.model.NotificationType
import com.example.data.model.OrganizerStatus
import com.example.data.model.TournamentStatus
import com.example.data.model.safeEnumValueOf
import com.example.data.remote.BroadcastRepository
import com.example.data.remote.TournamentManagerRepository
import com.example.data.remote.TournamentRepository
import com.example.data.remote.UserCommunityRepository
import com.example.data.remote.authStateFlow
import com.example.service.ArenaNotificationHelper
import com.example.ui.components.RegisterGameDialog
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.BecomeManagerScreen
import com.example.ui.screens.FollowersScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.LeaderboardScreen
import com.example.ui.screens.LiveBroadcastScreen
import com.example.ui.screens.LiveScreen
import com.example.ui.screens.MessagesScreen
import com.example.ui.screens.NotificationsScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.SearchScreen
import com.example.ui.screens.SplashScreen
import com.example.ui.screens.TeamsScreen
import com.example.ui.screens.TournamentDetailScreen
import com.example.ui.screens.TournamentManagerScreen
import com.example.ui.screens.TourneyScreen
import com.example.ui.theme.ElectricCyan
import com.example.ui.viewmodel.HomeViewModel
import com.example.ui.viewmodel.LeaderboardViewModel
import com.example.ui.viewmodel.LiveViewModel
import com.example.ui.viewmodel.ProfileCommunityViewModel
import com.example.ui.viewmodel.TournamentManagerViewModel
import com.example.ui.viewmodel.TourneyViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.messaging.FirebaseMessaging
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

object Routes {
    const val HOME = "home"
    const val LIVE = "live?tab={tab}&tournamentId={tournamentId}&matchId={matchId}"
    const val TOURNEY = "tourney?create={create}"
    const val PROFILE = "profile"
    const val LIVE_PLAYER = "live_player/{broadcastId}"
    const val TOURNAMENT_DETAIL = "tournament_detail/{tournamentId}"
    const val TEAMS = "teams"
    const val MESSAGES = "messages"
    const val NOTIFICATIONS = "notifications"
    const val FOLLOWERS = "followers"
    const val SEARCH = "search"
    const val LEADERBOARD = "leaderboard?tournamentId={tournamentId}"
    const val BECOME_MANAGER = "become_manager"
    const val TOURNEY_MANAGER = "tourney_manager?section={section}"

    fun live(tab: Int = 0, tournamentId: String = "", matchId: String = ""): String =
        "live?tab=$tab&tournamentId=${Uri.encode(tournamentId)}&matchId=${Uri.encode(matchId)}"

    fun tourney(create: Boolean = false): String = "tourney?create=$create"
    fun livePlayer(broadcastId: String): String = "live_player/${Uri.encode(broadcastId)}"
    fun tournamentDetail(tournamentId: String): String = "tournament_detail/${Uri.encode(tournamentId)}"
    fun leaderboard(tournamentId: String = ""): String =
        "leaderboard?tournamentId=${Uri.encode(tournamentId)}"
    fun tourneyManager(section: Int = 0): String = "tourney_manager?section=$section"
}

@Composable
fun VishArenaApp(
    prefs: ArenaPreferences,
    pendingDeepLinkRoute: String? = null,
    onConsumeDeepLink: () -> Unit = {}
) {
    var splashComplete by remember { mutableStateOf(false) }
    val currentUser by produceState<FirebaseUser?>(initialValue = null) {
        val auth = withContext(Dispatchers.IO) { Firebase.auth }
        value = auth.currentUser
        auth.authStateFlow().collect { user -> value = user }
    }

    if (!splashComplete) {
        SplashScreen(onFinished = { splashComplete = true })
    } else if (currentUser == null) {
        AuthScreen(
            prefs = prefs,
            onAuthSuccess = {}
        )
    } else {
        val uid = currentUser!!.uid
        key(uid) {
            AuthenticatedArenaShell(
                currentUserId = uid,
                prefs = prefs,
                pendingDeepLinkRoute = pendingDeepLinkRoute,
                onConsumeDeepLink = onConsumeDeepLink
            )
        }
    }
}

@Composable
private fun AuthenticatedArenaShell(
    currentUserId: String,
    prefs: ArenaPreferences,
    pendingDeepLinkRoute: String?,
    onConsumeDeepLink: () -> Unit
) {
    val context = LocalContext.current.applicationContext
    val userRepo = remember(currentUserId) { UserCommunityRepository(context) }
    val tourneyRepo = remember(currentUserId) { TournamentRepository(context) }
    val broadcastRepo = remember(currentUserId) { BroadcastRepository(context) }
    val managerRepo = remember(currentUserId) { TournamentManagerRepository(context) }

    val factory = remember(currentUserId) {
        object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T = when (modelClass) {
                HomeViewModel::class.java -> HomeViewModel(userRepo, tourneyRepo, broadcastRepo, currentUserId) as T
                LiveViewModel::class.java -> LiveViewModel(broadcastRepo, tourneyRepo, userRepo, currentUserId) as T
                TourneyViewModel::class.java -> TourneyViewModel(tourneyRepo, userRepo, currentUserId) as T
                LeaderboardViewModel::class.java -> LeaderboardViewModel(tourneyRepo, userRepo, currentUserId) as T
                TournamentManagerViewModel::class.java -> TournamentManagerViewModel(
                    managerRepo, tourneyRepo, broadcastRepo, userRepo, currentUserId
                ) as T
                ProfileCommunityViewModel::class.java -> ProfileCommunityViewModel(
                    userRepo, tourneyRepo, broadcastRepo, prefs, currentUserId
                ) as T
                else -> throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
            }
        }
    }

    val homeViewModel: HomeViewModel = viewModel(key = "home_$currentUserId", factory = factory)
    val liveViewModel: LiveViewModel = viewModel(key = "live_$currentUserId", factory = factory)
    val tourneyViewModel: TourneyViewModel = viewModel(key = "tourney_$currentUserId", factory = factory)
    val leaderboardViewModel: LeaderboardViewModel = viewModel(key = "leaderboard_$currentUserId", factory = factory)
    val managerViewModel: TournamentManagerViewModel = viewModel(key = "manager_$currentUserId", factory = factory)
    val profileViewModel: ProfileCommunityViewModel = viewModel(key = "profile_$currentUserId", factory = factory)

    val organizerProfile by managerViewModel.organizerProfile.collectAsStateWithLifecycle()
    val isAdmin by managerViewModel.isAdmin.collectAsStateWithLifecycle()

    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route.orEmpty()

    var showRegisterGameDialog by remember { mutableStateOf(false) }

    val privateAccount by profileViewModel.privateAccount.collectAsStateWithLifecycle()
    val authorizedTournaments by tourneyViewModel.authorizedTournaments.collectAsStateWithLifecycle()
    val liveNotifications by profileViewModel.notifications.collectAsStateWithLifecycle()
    val adminAnnouncements by profileViewModel.adminAnnouncements.collectAsStateWithLifecycle()
    val deliveredIds by profileViewModel.deliveredPushIds.collectAsStateWithLifecycle()
    var deliveredInitialized by remember(currentUserId) { mutableStateOf(false) }
    val sessionDelivered = remember(currentUserId) { mutableSetOf<String>() }

    val pushPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { _ ->
        profileViewModel.setPushPrompted(true)
    }

    LaunchedEffect(currentUserId) {
        withContext(Dispatchers.IO) {
            ArenaNotificationHelper.ensureChannels(context)
        }
        val initialIds = prefs.deliveredPushIdsFlow.first()
        sessionDelivered.addAll(initialIds)
        deliveredInitialized = true

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            !ArenaNotificationHelper.hasNotificationPermission(context) &&
            !prefs.pushPromptedFlow.first()
        ) {
            delay(350)
            pushPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }

        runCatching {
            FirebaseMessaging.getInstance().token.addOnSuccessListener { token ->
                if (!token.isNullOrBlank()) {
                    profileViewModel.syncFcmToken(token)
                }
            }
        }
    }

    LaunchedEffect(currentUserId, privateAccount) {
        withContext(Dispatchers.IO) {
            ArenaNotificationHelper.syncTopicSubscriptions(privateAccount)
        }
    }

    LaunchedEffect(currentUserId, privateAccount, authorizedTournaments) {
        val activeIds = authorizedTournaments
            .filter {
                it.status == TournamentStatus.UPCOMING.name ||
                    it.status == TournamentStatus.ONGOING.name ||
                    it.status == TournamentStatus.PAUSED.name
            }
            .map { it.id }
        if (activeIds.isNotEmpty()) {
            withContext(Dispatchers.IO) {
                ArenaNotificationHelper.syncTournamentTopicSubscriptions(
                    tournamentIds = activeIds,
                    notifyTournaments = privateAccount?.notifyTournaments ?: true
                )
            }
        }
    }

    LaunchedEffect(deliveredInitialized, liveNotifications, adminAnnouncements, privateAccount) {
        if (!deliveredInitialized) return@LaunchedEffect
        val known = sessionDelivered + deliveredIds
        val newlyHandled = mutableListOf<String>()
        val freshWindowMs = System.currentTimeMillis() - 600_000L

        adminAnnouncements.forEach { ann ->
            val key = "admin_${ann.id}"
            if (key !in known) {
                val createdMs = ann.createdAt?.toDate()?.time ?: System.currentTimeMillis()
                if (known.isNotEmpty() || createdMs >= freshWindowMs) {
                    ArenaNotificationHelper.showNotification(
                        context = context,
                        uniqueKey = key,
                        type = NotificationType.ADMIN,
                        title = ann.title,
                        message = ann.message,
                        refId = ann.refId
                    )
                }
                newlyHandled.add(key)
            }
        }

        liveNotifications.forEach { n ->
            val key = "notif_${n.id}"
            if (key !in known) {
                if (!n.readStatus) {
                    val type = safeEnumValueOf(n.type, NotificationType.SYSTEM)
                    val createdMs = n.createdAt?.toDate()?.time ?: System.currentTimeMillis()
                    if ((known.isNotEmpty() || createdMs >= freshWindowMs) &&
                        ArenaNotificationHelper.shouldNotifyForType(type, privateAccount)
                    ) {
                        ArenaNotificationHelper.showNotification(
                            context = context,
                            uniqueKey = key,
                            type = type,
                            title = n.title,
                            message = n.message,
                            refId = n.refId
                        )
                    }
                }
                newlyHandled.add(key)
            }
        }

        if (newlyHandled.isNotEmpty()) {
            sessionDelivered.addAll(newlyHandled)
            profileViewModel.markPushIdsDelivered(newlyHandled)
        }
    }

    LaunchedEffect(pendingDeepLinkRoute) {
        val route = pendingDeepLinkRoute?.takeIf { it.isNotBlank() } ?: return@LaunchedEffect
        runCatching { navController.navigate(route) }
        onConsumeDeepLink()
    }

    val topLevelRoutes = setOf(Routes.HOME, Routes.LIVE, Routes.TOURNEY, Routes.PROFILE)
    val isTopLevel = topLevelRoutes.any { route ->
        val prefix = route.substringBefore("?")
        currentRoute == route || currentRoute == prefix || currentRoute.startsWith("$prefix?")
    }

    fun openManagerHub() {
        val status = organizerProfile?.status
        if (isAdmin || status == OrganizerStatus.ACTIVE.name || status == OrganizerStatus.RESTRICTED.name) {
            navController.navigate(Routes.tourneyManager())
        } else {
            navController.navigate(Routes.BECOME_MANAGER)
        }
    }

    val navItems = listOf(
        Triple(Routes.HOME, stringResource(R.string.nav_home), Icons.Default.Home),
        Triple(Routes.live(0), stringResource(R.string.nav_live), Icons.Default.Sensors),
        Triple(Routes.tourney(false), stringResource(R.string.nav_tourney), Icons.Default.EmojiEvents),
        Triple(Routes.PROFILE, stringResource(R.string.nav_profile), Icons.Default.Person)
    )

    fun navigateTopLevel(targetRoute: String) {
        navController.navigate(targetRoute) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = targetRoute == Routes.HOME || targetRoute == Routes.PROFILE
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            bottomBar = {
                if (isTopLevel && !useRail) {
                    NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                        navItems.forEachIndexed { idx, (route, label, icon) ->
                            val selected = when (idx) {
                                0 -> currentRoute == Routes.HOME
                                1 -> currentRoute == "live" || currentRoute.startsWith("live?")
                                2 -> currentRoute == "tourney" || currentRoute.startsWith("tourney?")
                                else -> currentRoute == Routes.PROFILE
                            }
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateTopLevel(route) },
                                icon = { Icon(icon, contentDescription = label) },
                                label = { Text(label) },
                                modifier = Modifier.testTag("bottom_nav_$idx")
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (isTopLevel && useRail) {
                    NavigationRail(containerColor = MaterialTheme.colorScheme.surface) {
                        navItems.forEachIndexed { idx, (route, label, icon) ->
                            val selected = when (idx) {
                                0 -> currentRoute == Routes.HOME
                                1 -> currentRoute == "live" || currentRoute.startsWith("live?")
                                2 -> currentRoute == "tourney" || currentRoute.startsWith("tourney?")
                                else -> currentRoute == Routes.PROFILE
                            }
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateTopLevel(route) },
                                icon = { Icon(icon, contentDescription = label, tint = if (selected) ElectricCyan else MaterialTheme.colorScheme.onSurfaceVariant) },
                                label = { Text(label) }
                            )
                        }
                    }
                }

                NavHost(
                    navController = navController,
                    startDestination = Routes.HOME,
                    modifier = Modifier.weight(1f)
                ) {
                    composable(Routes.HOME) {
                        HomeScreen(
                            viewModel = homeViewModel,
                            onOpenSearch = { navController.navigate(Routes.SEARCH) },
                            onOpenNotifications = { navController.navigate(Routes.NOTIFICATIONS) },
                            onOpenProfile = { navigateTopLevel(Routes.PROFILE) },
                            onOpenGoLive = { navController.navigate(Routes.live(tab = 4)) },
                            onOpenTourneys = { navigateTopLevel(Routes.tourney(false)) },
                            onOpenTeams = { navController.navigate(Routes.TEAMS) },
                            onOpenLeaderboard = { navController.navigate(Routes.leaderboard()) },
                            onOpenBroadcast = { bId -> navController.navigate(Routes.livePlayer(bId)) },
                            onOpenTournament = { tId -> navController.navigate(Routes.tournamentDetail(tId)) },
                            onCreateTournament = { navController.navigate(Routes.tourney(create = true)) },
                            onRegisterGameClick = { showRegisterGameDialog = true }
                        )
                    }

                    composable(
                        route = Routes.LIVE,
                        arguments = listOf(
                            navArgument("tab") { type = NavType.IntType; defaultValue = 0 },
                            navArgument("tournamentId") { type = NavType.StringType; defaultValue = "" },
                            navArgument("matchId") { type = NavType.StringType; defaultValue = "" }
                        )
                    ) { entry ->
                        val tab = entry.arguments?.getInt("tab") ?: 0
                        val tId = entry.arguments?.getString("tournamentId").orEmpty()
                        val mId = entry.arguments?.getString("matchId").orEmpty()
                        LiveScreen(
                            viewModel = liveViewModel,
                            initialTab = tab,
                            prefillTournamentId = tId,
                            prefillMatchId = mId,
                            onOpenBroadcast = { bId -> navController.navigate(Routes.livePlayer(bId)) },
                            onOpenTournament = { tourneyId -> navController.navigate(Routes.tournamentDetail(tourneyId)) },
                            onRegisterGameClick = { showRegisterGameDialog = true }
                        )
                    }

                    composable(
                        route = Routes.TOURNEY,
                        arguments = listOf(
                            navArgument("create") { type = NavType.BoolType; defaultValue = false }
                        )
                    ) { entry ->
                        val openCreate = entry.arguments?.getBoolean("create") ?: false
                        TourneyScreen(
                            viewModel = tourneyViewModel,
                            liveViewModel = liveViewModel,
                            organizerProfile = organizerProfile,
                            isAdmin = isAdmin,
                            openCreateInitially = openCreate,
                            onOpenTournament = { tId -> navController.navigate(Routes.tournamentDetail(tId)) },
                            onOpenLeaderboard = { navController.navigate(Routes.leaderboard()) },
                            onRegisterGameClick = { showRegisterGameDialog = true },
                            onOpenManagerHub = { openManagerHub() }
                        )
                    }

                    composable(Routes.PROFILE) {
                        ProfileScreen(
                            viewModel = profileViewModel,
                            organizerProfile = organizerProfile,
                            isAdmin = isAdmin,
                            onOpenTeams = { navController.navigate(Routes.TEAMS) },
                            onOpenMessages = { navController.navigate(Routes.MESSAGES) },
                            onOpenNotifications = { navController.navigate(Routes.NOTIFICATIONS) },
                            onOpenFollowers = { navController.navigate(Routes.FOLLOWERS) },
                            onOpenBroadcast = { bId -> navController.navigate(Routes.livePlayer(bId)) },
                            onOpenTournament = { tId -> navController.navigate(Routes.tournamentDetail(tId)) },
                            onOpenManagerHub = { openManagerHub() }
                        )
                    }

                    composable(
                        route = Routes.LIVE_PLAYER,
                        arguments = listOf(navArgument("broadcastId") { type = NavType.StringType })
                    ) { entry ->
                        val bId = entry.arguments?.getString("broadcastId").orEmpty()
                        LiveBroadcastScreen(
                            broadcastId = bId,
                            currentUserId = currentUserId,
                            viewModel = liveViewModel,
                            onBack = { navController.popBackStack() }
                        )
                    }

                    composable(
                        route = Routes.TOURNAMENT_DETAIL,
                        arguments = listOf(navArgument("tournamentId") { type = NavType.StringType })
                    ) { entry ->
                        val tId = entry.arguments?.getString("tournamentId").orEmpty()
                        TournamentDetailScreen(
                            tournamentId = tId,
                            currentUserId = currentUserId,
                            viewModel = tourneyViewModel,
                            managerViewModel = managerViewModel,
                            onBack = { navController.popBackStack() },
                            onWatchBroadcast = { bId -> navController.navigate(Routes.livePlayer(bId)) },
                            onGoLiveForMatch = { tourneyId, matchId ->
                                navController.navigate(Routes.live(tab = 4, tournamentId = tourneyId, matchId = matchId))
                            },
                            onOpenFullLeaderboard = { navController.navigate(Routes.leaderboard(tId)) },
                            onOpenManagerDashboard = {
                                managerViewModel.selectTournament(tId)
                                openManagerHub()
                            }
                        )
                    }

                    composable(Routes.TEAMS) {
                        TeamsScreen(
                            currentUserId = currentUserId,
                            viewModel = profileViewModel,
                            onBack = { navController.popBackStack() }
                        )
                    }

                    composable(Routes.MESSAGES) {
                        MessagesScreen(
                            currentUserId = currentUserId,
                            viewModel = profileViewModel,
                            onBack = { navController.popBackStack() }
                        )
                    }

                    composable(Routes.NOTIFICATIONS) {
                        NotificationsScreen(
                            viewModel = profileViewModel,
                            onBack = { navController.popBackStack() },
                            onNavigateRoute = { route ->
                                runCatching { navController.navigate(route) }
                            }
                        )
                    }

                    composable(Routes.FOLLOWERS) {
                        FollowersScreen(
                            viewModel = profileViewModel,
                            onBack = { navController.popBackStack() }
                        )
                    }

                    composable(Routes.SEARCH) {
                        SearchScreen(
                            homeViewModel = homeViewModel,
                            profileViewModel = profileViewModel,
                            onBack = { navController.popBackStack() },
                            onOpenBroadcast = { bId -> navController.navigate(Routes.livePlayer(bId)) },
                            onOpenTournament = { tId -> navController.navigate(Routes.tournamentDetail(tId)) }
                        )
                    }

                    composable(
                        route = Routes.LEADERBOARD,
                        arguments = listOf(
                            navArgument("tournamentId") { type = NavType.StringType; defaultValue = "" }
                        )
                    ) { entry ->
                        val tId = entry.arguments?.getString("tournamentId").orEmpty()
                        LeaderboardScreen(
                            viewModel = leaderboardViewModel,
                            initialTournamentId = tId,
                            onBack = { navController.popBackStack() },
                            onOpenTournament = { id -> navController.navigate(Routes.tournamentDetail(id)) },
                            onExploreTournaments = { navigateTopLevel(Routes.tourney(false)) }
                        )
                    }

                    composable(Routes.BECOME_MANAGER) {
                        BecomeManagerScreen(
                            viewModel = managerViewModel,
                            onBack = { navController.popBackStack() },
                            onActivated = {
                                navController.navigate(Routes.tourneyManager()) {
                                    popUpTo(Routes.BECOME_MANAGER) { inclusive = true }
                                }
                            }
                        )
                    }

                    composable(
                        route = Routes.TOURNEY_MANAGER,
                        arguments = listOf(
                            navArgument("section") { type = NavType.IntType; defaultValue = 0 }
                        )
                    ) { entry ->
                        val section = entry.arguments?.getInt("section") ?: 0
                        TournamentManagerScreen(
                            initialSection = section,
                            viewModel = managerViewModel,
                            onBack = { navController.popBackStack() },
                            onOpenTournament = { tId -> navController.navigate(Routes.tournamentDetail(tId)) },
                            onWatchBroadcast = { bId -> navController.navigate(Routes.livePlayer(bId)) },
                            onGoLiveForMatch = { tourneyId, matchId ->
                                navController.navigate(Routes.live(tab = 4, tournamentId = tourneyId, matchId = matchId))
                            },
                            onRegisterGameClick = { showRegisterGameDialog = true },
                            onOpenLeaderboard = { navController.navigate(Routes.leaderboard()) }
                        )
                    }
                }
            }
        }
    }

    if (showRegisterGameDialog) {
        RegisterGameDialog(
            onRegister = { name, cat, desc, platform, cover ->
                tourneyViewModel.registerNewGame(name, cat, desc, platform, cover)
            },
            onDismiss = { showRegisterGameDialog = false }
        )
    }
}
