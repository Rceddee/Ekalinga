package com.capstone.ekalinga.data.repository

import android.util.Log
import com.capstone.ekalinga.data.local.dao.ChatMessageDao
import com.capstone.ekalinga.data.local.dao.HealthRecordDao
import com.capstone.ekalinga.data.local.dao.MedicationDao
import com.capstone.ekalinga.data.model.ChatMessage
import com.capstone.ekalinga.data.remote.GeminiProxyClient
import com.capstone.ekalinga.data.remote.GeminiProxyMessage
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.tasks.await
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

private const val TAG = "ChatRepository"

@Singleton
class ChatRepository @Inject constructor(
    private val chatMessageDao: ChatMessageDao,
    private val medicationDao: MedicationDao,
    private val healthRecordDao: HealthRecordDao,
    private val geminiProxyClient: GeminiProxyClient,
    private val firestore: FirebaseFirestore
) {
    fun getMessages(userId: String): Flow<List<ChatMessage>> {
        return chatMessageDao.getMessagesForUser(userId)
    }

    suspend fun sendMessage(userId: String, userMessageText: String): Result<ChatMessage> {
        val userMessage = ChatMessage(
            id = UUID.randomUUID().toString(),
            userId = userId,
            role = "user",
            message = userMessageText.trim(),
            timestamp = System.currentTimeMillis()
        )

        // Insert user message locally and to Firestore
        chatMessageDao.insertMessage(userMessage)
        saveMessageToFirestore(userId, userMessage)

        val healthContext = fetchUserHealthContext(userId)

        // 1. Immediate Critical Emergency Triage check
        val triage = ClinicalKnowledgeEngine.evaluate(userMessageText, healthContext)
        if (triage.isEmergency) {
            val emergencyMessage = ChatMessage(
                id = UUID.randomUUID().toString(),
                userId = userId,
                role = "model",
                message = triage.responseText,
                timestamp = System.currentTimeMillis()
            )
            chatMessageDao.insertMessage(emergencyMessage)
            saveMessageToFirestore(userId, emergencyMessage)
            return Result.success(emergencyMessage)
        }

        // 2. Generate AI response from Gemini with robust history sanitization
        var lastError: Exception? = null
        for (attempt in 0..1) {
            try {
                val allMessages = chatMessageDao.getMessagesForUser(userId).first()
                val sanitizedHistory = buildSanitizedHistory(allMessages, userMessage.id, healthContext)
                val aiText = geminiProxyClient.generateChat(
                    sanitizedHistory + GeminiProxyMessage("user", userMessage.message)
                )

                val aiMessage = ChatMessage(
                    id = UUID.randomUUID().toString(),
                    userId = userId,
                    role = "model",
                    message = aiText,
                    timestamp = System.currentTimeMillis()
                )
                chatMessageDao.insertMessage(aiMessage)
                saveMessageToFirestore(userId, aiMessage)
                return Result.success(aiMessage)
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                lastError = e
                Log.e(TAG, "Gemini attempt ${attempt + 1} failed: ${e.message}", e)
                if (attempt == 0 && isRetryable(e)) {
                    delay(350L)
                } else {
                    break
                }
            }
        }

        return createOfflineResponse(
            userId = userId,
            query = userMessageText,
            healthContext = healthContext,
            reason = if (lastError == null) "The AI service couldn't respond." else "The AI service couldn't be reached after retrying."
        )
    }

    private suspend fun createOfflineResponse(
        userId: String,
        query: String,
        healthContext: String,
        reason: String
    ): Result<ChatMessage> {
        val localResponse = ClinicalKnowledgeEngine.evaluate(query, healthContext)
        val adviceHeading = localResponse.responseText
        val isAdviceFallback = adviceHeading.contains("E-KALINGA Chatbot Advice") ||
            adviceHeading.contains("E-KALINGA Chatbot guidance")
        val responseText = if (isAdviceFallback) {
            "$reason I can answer broader questions when the AI connection is available. Please try again when you're online. If this is an emergency, call local emergency services or use SOS."
        } else {
            "${localResponse.responseText}\n\n$reason This is limited built-in guidance, not a complete AI answer."
        }
        val message = ChatMessage(
            id = UUID.randomUUID().toString(),
            userId = userId,
            role = "model",
            message = responseText,
            timestamp = System.currentTimeMillis()
        )
        chatMessageDao.insertMessage(message)
        saveMessageToFirestore(userId, message)
        return Result.success(message)
    }

    private suspend fun fetchUserHealthContext(userId: String): String {
        return try {
            val meds = medicationDao.getMedicationsForUser(userId).first()
            val records = healthRecordDao.getRecordsForUser(userId).first()

            val medsStr = if (meds.isEmpty()) "None recorded." else meds.take(12).joinToString(", ") {
                "${it.name} ${it.dosage} (${it.frequency})" + if (it.isTakenToday) " [Taken Today]" else " [Pending Today]"
            }

            val latestVitals = records.groupBy { it.title }
                .mapValues { entry -> entry.value.maxByOrNull { it.date } }
                .values.filterNotNull()
                .take(10)
                .joinToString("\n") { 
                    "- ${it.title}: ${it.value} ${it.unit} (${it.statusBadge}) on ${it.dateFormatted}" 
                }

            """
            CURRENT USER HEALTH CONTEXT:
            Active Medications: $medsStr
            
            Latest Health Records & Vitals:
            ${latestVitals.ifBlank { "No vitals recorded recently." }}
            
            Instruction: Use this context to answer user questions accurately. If the user asks about their progress, medications, or vitals, refer to this data. If the user asks general questions, prioritize clear and senior-friendly advice.
            
            GLOBAL KNOWLEDGE: You have access to vast medical knowledge. Answer ALL questions thoroughly, including topics not mentioned in the context (like diseases, anatomy, nutrition, etc.).
            
            SPECIFIC HANDLING: If the user mentions 'LBM', they mean Loose Bowel Movement (diarrhea). Provide guidance on hydration (ORS), the BRAT diet, and monitoring for dehydration.
            """.trimIndent()
        } catch (e: Exception) {
            "No health context available."
        }
    }

    private fun isRetryable(error: Exception): Boolean {
        val message = error.message.orEmpty().uppercase()
        return listOf(
            "\"CODE\": 429",
            "\"CODE\": 503",
            "HTTP 429",
            "HTTP 503",
            "HTTP 504",
            "RESOURCE_EXHAUSTED",
            "UNAVAILABLE",
            "TIMEOUT",
            "TIMED OUT"
        )
            .any(message::contains)
    }

    /**
     * Sanitizes chat history to strictly adhere to Gemini multi-turn requirements:
     * 1. First message must be from "user".
     * 2. Turns must strictly alternate (user -> model -> user -> model).
     * 3. No empty messages or technical errors.
     * 4. Must end with "model" (or be empty) so chat.sendMessage appends the next "user" turn.
     */
    private fun buildSanitizedHistory(
        allMessages: List<ChatMessage>,
        currentMessageId: String,
        healthContext: String
    ): List<GeminiProxyMessage> {
        // Exclude the current message and error notices
        val priorMessages = allMessages.filter {
            it.id != currentMessageId &&
                    it.message.isNotBlank() &&
                    !it.message.startsWith("Error generating response") &&
                    !it.message.startsWith("Gemini API key is not configured")
        }.takeLast(8)

        // Ensure strict alternating roles starting with context
        val alternating = mutableListOf<ChatMessage>()
        
        // 1. Add Context Turn
        alternating.add(ChatMessage(id = "context", userId = "system", role = "user", message = healthContext))
        alternating.add(ChatMessage(id = "context_ack", userId = "system", role = "model", message = "Understood. I have loaded your medical profile and will use it to provide personalized health guidance."))

        // 2. Add real history turns
        for (msg in priorMessages) {
            if (alternating.isEmpty()) {
                if (msg.role == "user") alternating.add(msg)
            } else {
                val lastRole = alternating.last().role
                if (msg.role != lastRole) {
                    alternating.add(msg)
                } else {
                    // Combine consecutive same-role messages
                    val prev = alternating.removeAt(alternating.size - 1)
                    alternating.add(prev.copy(message = "${prev.message}\n\n${msg.message}"))
                }
            }
        }

        // 3. Must end with "model" turn so the next turn (current user msg) alternates properly
        if (alternating.isNotEmpty() && alternating.last().role == "user") {
            alternating.removeAt(alternating.size - 1)
        }

        return alternating.map { msg ->
            GeminiProxyMessage(
                role = if (msg.role == "user") "user" else "model",
                text = msg.message
            )
        }
    }

    suspend fun clearChat(userId: String) {
        chatMessageDao.clearMessagesForUser(userId)
        try {
            val snapshot = firestore.collection("users")
                .document(userId)
                .collection("chatHistory")
                .get()
                .await()
            for (doc in snapshot.documents) {
                doc.reference.delete()
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error clearing chat in Firestore: ${e.message}", e)
        }
    }

    private fun saveMessageToFirestore(userId: String, message: ChatMessage) {
        try {
            firestore.collection("users")
                .document(userId)
                .collection("chatHistory")
                .document(message.id)
                .set(message)
        } catch (e: Exception) {
            Log.e(TAG, "Error saving message to Firestore: ${e.message}", e)
        }
    }
}
