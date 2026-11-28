package com.example.data.remote

import android.util.Log
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import org.json.JSONArray
import org.json.JSONObject

enum class OperationType(val value: String) {
    CREATE("create"),
    UPDATE("update"),
    DELETE("delete"),
    LIST("list"),
    GET("get"),
    WRITE("write"),
}

fun handleFirestoreError(
    exception: Throwable,
    operationType: OperationType,
    path: String?
): String {
    val causes = generateSequence(exception) { it.cause }
    val rootError = causes.firstOrNull { it is FirebaseFirestoreException }
        ?: causes.firstOrNull { it !is CancellationException }
        ?: exception

    val currentUser = FirebaseAuth.getInstance().currentUser
    val providerInfoList = currentUser?.providerData?.map { provider ->
        JSONObject().apply {
            put("providerId", provider.providerId)
            put("email", provider.email)
        }
    } ?: emptyList()

    val authInfoJson = JSONObject().apply {
        put("userId", currentUser?.uid)
        put("email", currentUser?.email)
        put("emailVerified", currentUser?.isEmailVerified)
        put("tenantId", currentUser?.tenantId)
        put("providerInfo", JSONArray(providerInfoList))
    }

    val errorInfoJson = JSONObject().apply {
        put("error", rootError.message ?: rootError.toString())
        put("operationType", operationType.value)
        put("path", path)
        put("authInfo", authInfoJson)
    }

    val jsonString = errorInfoJson.toString()
    val isOfflineOrUnavailable =
        (rootError as? FirebaseFirestoreException)?.code == FirebaseFirestoreException.Code.UNAVAILABLE ||
            rootError.message?.contains("client is offline", ignoreCase = true) == true
    if (isOfflineOrUnavailable) {
        Log.w("FirestoreError", "Firestore unavailable/offline: $jsonString")
    } else {
        Log.e("FirestoreError", "Firestore Error: $jsonString")
    }
    return jsonString
}

fun unwrapFirestoreMessage(error: Throwable, fallback: String): String {
    val firestoreError = generateSequence(error) { it.cause }
        .filterIsInstance<FirebaseFirestoreException>()
        .firstOrNull()
    if (firestoreError == null && error is CancellationException) throw error
    if (firestoreError?.code == FirebaseFirestoreException.Code.UNAVAILABLE ||
        firestoreError?.message?.contains("client is offline", ignoreCase = true) == true
    ) {
        return "Cloud Firestore is offline or unreachable. Check your connection and verify the '(default)' Firestore database is enabled in Firebase Console."
    }
    val root = firestoreError ?: error
    return root.localizedMessage ?: root.message ?: fallback
}
