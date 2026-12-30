package com.example.data.remote

import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestoreException
import org.json.JSONObject

enum class OperationType(val value: String) {
    CREATE("create"),
    UPDATE("update"),
    DELETE("delete"),
    LIST("list"),
    GET("get"),
    WRITE("write")
}

object FirestoreErrorHandler {
    private const val TAG = "FirestoreError"

    fun handleFirestoreError(
        error: Throwable,
        operationType: OperationType,
        path: String
    ): String {
        val currentUser = try {
            Firebase.auth.currentUser
        } catch (_: Exception) {
            null
        }

        val firestoreEx = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()

        val payload = JSONObject().apply {
            put("error", error.message ?: error.javaClass.simpleName)
            put("code", firestoreEx?.code?.name ?: "UNKNOWN")
            put("operationType", operationType.value)
            put("path", path)
            put("authUid", currentUser?.uid ?: JSONObject.NULL)
            put("providerCount", currentUser?.providerData?.size ?: 0)
        }
        Log.e(TAG, payload.toString(), error)

        return when (firestoreEx?.code) {
            FirebaseFirestoreException.Code.PERMISSION_DENIED ->
                "Access denied while syncing your account data. Please sign in again."
            FirebaseFirestoreException.Code.UNAVAILABLE ->
                "Cloud sync is temporarily offline. Changes will sync when connected."
            FirebaseFirestoreException.Code.UNAUTHENTICATED ->
                "Your session expired. Please sign in again."
            FirebaseFirestoreException.Code.DEADLINE_EXCEEDED ->
                "Cloud request timed out. Please check your internet connection."
            else ->
                error.localizedMessage ?: "Cloud sync encountered an error."
        }
    }
}
