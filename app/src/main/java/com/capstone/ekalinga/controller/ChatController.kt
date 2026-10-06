package com.capstone.ekalinga.controller

import com.capstone.ekalinga.data.model.ChatMessage
import com.capstone.ekalinga.data.model.User
import com.capstone.ekalinga.data.repository.AuthRepository
import com.capstone.ekalinga.data.repository.ChatRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Controller responsible for AI chat assistant business logic.
 * Handles message retrieval, sending, and chat clearing via the repository layer.
 */
@Singleton
class ChatController @Inject constructor(
    private val chatRepository: ChatRepository,
    private val authRepository: AuthRepository,
) {
    /** The currently authenticated user's ID, or null if not logged in. */
    val currentUserId: String?
        get() = authRepository.currentUserId

    val currentUserProfile: StateFlow<User?>
        get() = authRepository.currentUserProfile

    /**
     * Returns a Flow of all chat messages for the given [userId],
     * ordered by timestamp ascending.
     */
    fun getMessages(userId: String): Flow<List<ChatMessage>> {
        return chatRepository.getMessages(userId)
    }

    /**
     * Creates a default welcome message for new chat sessions.
     */
    fun createWelcomeMessage(userId: String): ChatMessage {
        return ChatMessage(
            id = "welcome",
            userId = userId,
            role = "model",
                message = "Hi! I can help with everyday questions, explain topics, draft messages, plan tasks, or discuss general health information. What would you like help with? For personal medical decisions, please check with your clinician."
        )
    }

    /**
     * Sends a user message and returns the AI-generated response.
     * @return [Result.success] with the AI [ChatMessage], or [Result.failure] on error.
     */
    suspend fun sendMessage(userId: String, userMessageText: String): Result<ChatMessage> {
        return chatRepository.sendMessage(userId, userMessageText)
    }

    /**
     * Clears all chat messages for the given [userId], both locally and in Firestore.
     */
    suspend fun clearChat(userId: String) {
        chatRepository.clearChat(userId)
    }

    /**
     * List of senior-focused clinical quick prompt suggestions.
     */
    fun getSuggestedPrompts(): List<String> = listOf(
        "Explain a topic in simple terms",
        "Help me write a message",
        "Suggest an easy meal idea",
        "Is 130/85 blood pressure normal?",
        "What if I missed a pill dose?",
        "Warning signs that need emergency help"
    )
}
