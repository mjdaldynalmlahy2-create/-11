package com.example.core.network

import android.util.Log
import com.example.core.common.UuidGenerator
import com.example.core.database.ErrorLevel
import com.example.core.database.ErrorLogEntity
import com.example.core.database.SyncAndDiagnosticsDao
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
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

object FirestoreErrorHandler {
    @Volatile
    private var diagnosticsDao: SyncAndDiagnosticsDao? = null

    fun attachDao(dao: SyncAndDiagnosticsDao) {
        diagnosticsDao = dao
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

        val currentUser = try {
            Firebase.auth.currentUser
        } catch (_: Exception) {
            null
        }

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
        Log.e("FirestoreError", "Firestore Error: $jsonString")

        diagnosticsDao?.let { dao ->
            CoroutineScope(Dispatchers.IO).launch {
                try {
                    dao.insertErrorLog(
                        ErrorLogEntity(
                            id = UuidGenerator.nextId("ERR"),
                            level = ErrorLevel.ERROR,
                            message = "${operationType.value} [$path]: ${rootError.message ?: rootError}",
                            stack = rootError.stackTraceToString().take(1500),
                            at = System.currentTimeMillis()
                        )
                    )
                    dao.trimErrorLogs()
                } catch (_: Exception) {
                }
            }
        }
        return jsonString
    }
}
