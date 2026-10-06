package com.capstone.ekalinga.controller

import com.capstone.ekalinga.data.model.ChatMessage
import com.capstone.ekalinga.data.repository.AuthRepository
import com.capstone.ekalinga.data.repository.ChatRepository
import io.mockk.coEvery
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class ChatControllerTest {

    private lateinit var chatRepository: ChatRepository
    private lateinit var authRepository: AuthRepository
    private lateinit var chatController: ChatController

    @Before
    fun setUp() {
        chatRepository = mockk()
        authRepository = mockk()
        chatController = ChatController(chatRepository, authRepository)
    }

    @Test
    fun `createWelcomeMessage returns correctly formatted message`() {
        val userId = "user123"
        val message = chatController.createWelcomeMessage(userId)
        
        assertEquals(userId, message.userId)
        assertEquals("model", message.role)
        assertTrue(message.message.contains("everyday questions"))
    }

    @Test
    fun `sendMessage returns repository response`() = runTest {
        val userId = "user123"
        val userText = "Hello"
        val aiResponse = ChatMessage(id = "2", userId = userId, role = "model", message = "Hi")
        
        coEvery { chatRepository.sendMessage(userId, userText) } returns Result.success(aiResponse)

        val result = chatController.sendMessage(userId, userText)
        
        assertTrue(result.isSuccess)
        assertEquals(aiResponse, result.getOrNull())
    }
}
