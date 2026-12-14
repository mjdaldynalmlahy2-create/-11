package com.example.core.ai

import android.content.Context
import com.example.ui.viewmodel.AiChatMessage
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

data class AiConversationSession(
    val id: String,
    val title: String,
    val updatedAtMillis: Long,
    val messages: List<AiChatMessage>
)

class AiConversationStore(context: Context) {
    private val file = File(context.filesDir, "ai_conversations.json")
    private val lock = Any()

    fun loadSessions(): List<AiConversationSession> = synchronized(lock) {
        if (!file.exists()) return emptyList()
        return runCatching {
            val raw = file.readText()
            if (raw.isBlank()) return emptyList()
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    parseSession(arr.optJSONObject(i))?.let { add(it) }
                }
            }.sortedByDescending { it.updatedAtMillis }
        }.getOrElse { emptyList() }
    }

    fun upsertSession(session: AiConversationSession): List<AiConversationSession> = synchronized(lock) {
        val current = loadSessions().filterNot { it.id == session.id }.toMutableList()
        current.add(0, session)
        val trimmed = current.sortedByDescending { it.updatedAtMillis }.take(MAX_SESSIONS)
        saveInternal(trimmed)
        trimmed
    }

    fun deleteSession(sessionId: String): List<AiConversationSession> = synchronized(lock) {
        val updated = loadSessions().filterNot { it.id == sessionId }
        saveInternal(updated)
        updated
    }

    fun clearAll(): List<AiConversationSession> = synchronized(lock) {
        runCatching { if (file.exists()) file.delete() }
        emptyList()
    }

    private fun saveInternal(sessions: List<AiConversationSession>) {
        runCatching {
            val arr = JSONArray()
            sessions.forEach { s ->
                val obj = JSONObject().apply {
                    put("id", s.id)
                    put("title", s.title)
                    put("updatedAtMillis", s.updatedAtMillis)
                    val msgArr = JSONArray()
                    s.messages.forEach { m ->
                        val mObj = JSONObject().apply {
                            put("id", m.id)
                            put("isUser", m.isUser)
                            put("text", m.text)
                            val bullets = JSONArray()
                            m.summaryBullets.forEach { b -> bullets.put(b) }
                            put("summaryBullets", bullets)
                            if (!m.aiStudioPrompt.isNullOrBlank()) {
                                put("aiStudioPrompt", m.aiStudioPrompt)
                            }
                        }
                        msgArr.put(mObj)
                    }
                    put("messages", msgArr)
                }
                arr.put(obj)
            }
            file.writeText(arr.toString())
        }
    }

    private fun parseSession(obj: JSONObject?): AiConversationSession? {
        if (obj == null) return null
        val id = obj.optString("id").trim()
        if (id.isBlank()) return null
        val title = obj.optString("title").ifBlank { "محادثة سابقة" }
        val updated = obj.optLong("updatedAtMillis", 0L)
        val msgsArr = obj.optJSONArray("messages") ?: JSONArray()
        val messages = buildList {
            for (i in 0 until msgsArr.length()) {
                val m = msgsArr.optJSONObject(i) ?: continue
                val text = m.optString("text")
                if (text.isBlank()) continue
                val bulletsArr = m.optJSONArray("summaryBullets")
                val bullets = buildList {
                    if (bulletsArr != null) {
                        for (j in 0 until bulletsArr.length()) {
                            val b = bulletsArr.optString(j)
                            if (b.isNotBlank()) add(b)
                        }
                    }
                }
                val studioPrompt = m.optString("aiStudioPrompt").takeIf { it.isNotBlank() }
                add(
                    AiChatMessage(
                        id = m.optString("id").ifBlank { "${id}_$i" },
                        isUser = m.optBoolean("isUser", false),
                        text = text,
                        summaryBullets = bullets,
                        aiStudioPrompt = studioPrompt
                    )
                )
            }
        }
        return AiConversationSession(
            id = id,
            title = title,
            updatedAtMillis = updated,
            messages = messages
        )
    }

    companion object {
        private const val MAX_SESSIONS = 30
    }
}
