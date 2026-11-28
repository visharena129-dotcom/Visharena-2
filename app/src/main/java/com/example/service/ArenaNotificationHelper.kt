package com.example.service

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.data.model.NotificationType
import com.example.data.model.PrivateAccount
import com.google.firebase.messaging.FirebaseMessaging

object ArenaNotificationHelper {
    const val CHANNEL_ADMIN = "vish_arena_admin"
    const val CHANNEL_TOURNAMENTS = "vish_arena_tournaments"
    const val CHANNEL_LIVE = "vish_arena_live"
    const val CHANNEL_SOCIAL = "vish_arena_social"

    const val TOPIC_ALL = "vish_arena_all"
    const val TOPIC_ADMIN = "vish_arena_admin"
    const val TOPIC_TOURNAMENTS = "vish_arena_tournaments"
    const val TOPIC_LIVE = "vish_arena_live"
    const val TOPIC_TEAMS = "vish_arena_teams"
    const val TOPIC_FOLLOWS = "vish_arena_follows"

    const val EXTRA_ARENA_ROUTE = "extra_arena_route"

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun ensureChannels(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channels = listOf(
            NotificationChannel(
                CHANNEL_ADMIN,
                context.getString(R.string.channel_admin_name),
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Official announcements and urgent updates from Vish Arena admins"
            },
            NotificationChannel(
                CHANNEL_TOURNAMENTS,
                context.getString(R.string.channel_tournaments_name),
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Tournament approvals, bracket releases, and live match alerts"
            },
            NotificationChannel(
                CHANNEL_LIVE,
                context.getString(R.string.channel_live_name),
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Live broadcast alerts when followed players go live"
            },
            NotificationChannel(
                CHANNEL_SOCIAL,
                context.getString(R.string.channel_social_name),
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Team invites, new followers, and direct message alerts"
            }
        )
        channels.forEach { manager.createNotificationChannel(it) }
    }

    fun channelForType(type: NotificationType): String = when (type) {
        NotificationType.ADMIN -> CHANNEL_ADMIN
        NotificationType.TOURNAMENT -> CHANNEL_TOURNAMENTS
        NotificationType.LIVE -> CHANNEL_LIVE
        NotificationType.TEAM, NotificationType.FOLLOW, NotificationType.SYSTEM -> CHANNEL_SOCIAL
    }

    fun routeFor(type: NotificationType, refId: String?): String {
        val cleanRef = refId?.trim().orEmpty()
        return when (type) {
            NotificationType.TOURNAMENT -> if (cleanRef.isNotBlank()) "tournament_detail/${Uri.encode(cleanRef)}" else "notifications"
            NotificationType.LIVE -> if (cleanRef.isNotBlank()) "live_player/${Uri.encode(cleanRef)}" else "notifications"
            NotificationType.TEAM -> "teams"
            NotificationType.FOLLOW -> "followers"
            NotificationType.SYSTEM -> if (cleanRef.isNotBlank()) "messages" else "notifications"
            NotificationType.ADMIN -> when {
                cleanRef.startsWith("tournament:") -> "tournament_detail/${Uri.encode(cleanRef.removePrefix("tournament:"))}"
                cleanRef.startsWith("broadcast:") -> "live_player/${Uri.encode(cleanRef.removePrefix("broadcast:"))}"
                else -> "notifications"
            }
        }
    }

    fun shouldNotifyForType(type: NotificationType, account: PrivateAccount?): Boolean {
        if (account == null) return true
        return when (type) {
            NotificationType.ADMIN, NotificationType.SYSTEM -> true
            NotificationType.TOURNAMENT -> account.notifyTournaments
            NotificationType.LIVE -> account.notifyLive
            NotificationType.TEAM -> account.notifyTeams
            NotificationType.FOLLOW -> account.notifyFollows
        }
    }

    fun showNotification(
        context: Context,
        uniqueKey: String,
        type: NotificationType,
        title: String,
        message: String,
        refId: String? = null,
        customRoute: String? = null
    ) {
        if (!hasNotificationPermission(context)) return
        ensureChannels(context)

        val targetRoute = customRoute?.takeIf { it.isNotBlank() } ?: routeFor(type, refId)
        val launchIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_ARENA_ROUTE, targetRoute)
        }
        val requestCode = uniqueKey.hashCode()
        val pendingIntent = PendingIntent.getActivity(
            context,
            requestCode,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val channelId = channelForType(type)
        val priority = if (type == NotificationType.ADMIN || type == NotificationType.TOURNAMENT) {
            NotificationCompat.PRIORITY_HIGH
        } else {
            NotificationCompat.PRIORITY_DEFAULT
        }

        val notification = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title.ifBlank { "Vish Arena" })
            .setContentText(message)
            .setStyle(NotificationCompat.BigTextStyle().bigText(message))
            .setAutoCancel(true)
            .setPriority(priority)
            .setContentIntent(pendingIntent)
            .build()

        runCatching {
            NotificationManagerCompat.from(context).notify(requestCode, notification)
        }
    }

    fun tournamentTopic(tournamentId: String): String {
        val safe = tournamentId.trim().replace(Regex("[^a-zA-Z0-9_.~%-]"), "_")
        return "tourney_${safe.take(120)}"
    }

    fun subscribeToTournamentTopic(tournamentId: String) {
        if (tournamentId.isBlank()) return
        runCatching {
            FirebaseMessaging.getInstance().subscribeToTopic(tournamentTopic(tournamentId))
        }
    }

    fun unsubscribeFromTournamentTopic(tournamentId: String) {
        if (tournamentId.isBlank()) return
        runCatching {
            FirebaseMessaging.getInstance().unsubscribeFromTopic(tournamentTopic(tournamentId))
        }
    }

    fun syncTournamentTopicSubscriptions(
        tournamentIds: Collection<String>,
        notifyTournaments: Boolean
    ) {
        runCatching {
            val messaging = FirebaseMessaging.getInstance()
            tournamentIds
                .map { it.trim() }
                .filter { it.isNotBlank() }
                .distinct()
                .take(40)
                .forEach { tid ->
                    val topic = tournamentTopic(tid)
                    if (notifyTournaments) messaging.subscribeToTopic(topic)
                    else messaging.unsubscribeFromTopic(topic)
                }
        }
    }

    fun syncTopicSubscriptions(account: PrivateAccount?) {
        runCatching {
            val messaging = FirebaseMessaging.getInstance()
            messaging.subscribeToTopic(TOPIC_ALL)
            messaging.subscribeToTopic(TOPIC_ADMIN)

            val tourney = account?.notifyTournaments ?: true
            val live = account?.notifyLive ?: true
            val teams = account?.notifyTeams ?: true
            val follows = account?.notifyFollows ?: true

            if (tourney) messaging.subscribeToTopic(TOPIC_TOURNAMENTS)
            else messaging.unsubscribeFromTopic(TOPIC_TOURNAMENTS)

            if (live) messaging.subscribeToTopic(TOPIC_LIVE)
            else messaging.unsubscribeFromTopic(TOPIC_LIVE)

            if (teams) messaging.subscribeToTopic(TOPIC_TEAMS)
            else messaging.unsubscribeFromTopic(TOPIC_TEAMS)

            if (follows) messaging.subscribeToTopic(TOPIC_FOLLOWS)
            else messaging.unsubscribeFromTopic(TOPIC_FOLLOWS)
        }
    }
}
