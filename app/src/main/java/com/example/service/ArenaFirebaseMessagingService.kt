package com.example.service

import android.net.Uri
import com.example.R
import com.example.data.model.NotificationType
import com.example.data.model.PrivateAccount
import com.example.data.model.safeEnumValueOf
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage

class ArenaFirebaseMessagingService : FirebaseMessagingService() {

    override fun onNewToken(token: String) {
        super.onNewToken(token)
        val user = Firebase.auth.currentUser ?: return
        val uid = user.uid
        val cleanToken = token.trim().take(512)
        if (cleanToken.isBlank()) return

        val db = FirebaseFirestore.getInstance(
            applicationContext.getString(R.string.firestore_database_id)
        )
        val docRef = db.collection("users")
            .document(uid)
            .collection("private")
            .document("account")

        docRef.get().addOnSuccessListener { snap ->
            if (snap.exists()) {
                docRef.update(
                    mapOf(
                        "fcmToken" to cleanToken,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            } else {
                val priv = PrivateAccount(
                    userId = uid,
                    email = user.email.orEmpty(),
                    fcmToken = cleanToken
                )
                docRef.set(priv.toCreateMap())
            }
        }
    }

    override fun onMessageReceived(remoteMessage: RemoteMessage) {
        super.onMessageReceived(remoteMessage)
        val data = remoteMessage.data
        val eventName = data["event"].orEmpty().uppercase()
        val tournamentId = data["tournamentId"]?.takeIf { it.isNotBlank() }
        val refId = data["refId"]?.takeIf { it.isNotBlank() } ?: tournamentId

        val inferredDefaultType = when {
            eventName.startsWith("TOURNAMENT") || eventName.startsWith("MATCH") || !tournamentId.isNullOrBlank() ->
                NotificationType.TOURNAMENT
            else -> NotificationType.ADMIN
        }
        val type = safeEnumValueOf(data["type"], inferredDefaultType)

        val title = remoteMessage.notification?.title
            ?: data["title"]
            ?: when (eventName) {
                "TOURNAMENT_STARTED" -> "Tournament Started"
                "MATCH_SCHEDULE_CHANGED" -> "Match Schedule Updated"
                else -> "Vish Arena"
            }
        val body = remoteMessage.notification?.body
            ?: data["body"]
            ?: data["message"]
            ?: "New arena update available."

        val route = data["route"]?.takeIf { it.isNotBlank() }
            ?: tournamentId?.let { "tournament_detail/${Uri.encode(it)}" }

        val uniqueKey = remoteMessage.messageId
            ?: data["id"]
            ?: "${type.name}_${refId.orEmpty()}_${title}_${System.currentTimeMillis()}"

        ArenaNotificationHelper.showNotification(
            context = applicationContext,
            uniqueKey = uniqueKey,
            type = type,
            title = title,
            message = body,
            refId = refId,
            customRoute = route
        )
    }
}
