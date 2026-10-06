package com.capstone.ekalinga.controller

import com.capstone.ekalinga.data.model.User
import com.capstone.ekalinga.data.repository.AuthRepository
import io.mockk.coEvery
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class AuthControllerTest {

    private lateinit var authRepository: AuthRepository
    private lateinit var authController: AuthController

    @Before
    fun setUp() {
        authRepository = mockk()
        authController = AuthController(authRepository)
    }

    @Test
    fun `login with empty email returns failure`() = runTest {
        val result = authController.login("", "password123")
        assertTrue(result.isFailure)
        assertEquals("Email and Password cannot be empty", result.exceptionOrNull()?.message)
    }

    @Test
    fun `login with empty password returns failure`() = runTest {
        val result = authController.login("test@email.com", "")
        assertTrue(result.isFailure)
        assertEquals("Email and Password cannot be empty", result.exceptionOrNull()?.message)
    }

    @Test
    fun `login with valid credentials returns success`() = runTest {
        val user = User(id = "123", email = "test@email.com")
        coEvery { authRepository.login("test@email.com", "password123") } returns Result.success(user)

        val result = authController.login("test@email.com", "password123")
        
        assertTrue(result.isSuccess)
        assertEquals(user, result.getOrNull())
    }

    @Test
    fun `signUp with empty fields returns failure`() = runTest {
        val result = authController.signUp("", "pass", "")
        assertTrue(result.isFailure)
        assertEquals("All fields are required", result.exceptionOrNull()?.message)
    }

    @Test
    fun `signUp with valid data returns success`() = runTest {
        val user = User(id = "123", email = "test@email.com", name = "Test User")
        coEvery { 
            authRepository.signUp("test@email.com", "pass123", "Test User", "SENIOR", "") 
        } returns Result.success(user)

        val result = authController.signUp("test@email.com", "pass123", "Test User")
        
        assertTrue(result.isSuccess)
        assertEquals(user, result.getOrNull())
    }
}
