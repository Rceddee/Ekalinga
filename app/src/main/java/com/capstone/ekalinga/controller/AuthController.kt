package com.capstone.ekalinga.controller

import com.capstone.ekalinga.data.model.User
import com.capstone.ekalinga.data.repository.AuthRepository
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Controller responsible for authentication business logic.
 * Handles login, sign-up, sign-out, and user profile management.
 */
@Singleton
class AuthController @Inject constructor(
    private val authRepository: AuthRepository,
) {
    /** The currently authenticated user's ID, or null if not logged in. */
    val currentUserId: String?
        get() = authRepository.currentUserId

    /**
     * Validates inputs and attempts to log in with the provided credentials.
     * @return [Result.success] with the [User] on success, or [Result.failure] on error.
     */
    suspend fun login(email: String, password: String): Result<User> {
        if (email.isBlank() || password.isBlank()) {
            return Result.failure(IllegalArgumentException("Email and Password cannot be empty"))
        }
        return authRepository.login(email.trim(), password)
    }

    /**
     * Validates inputs and creates a new user account.
     * @return [Result.success] with the [User] on success, or [Result.failure] on error.
     */
    suspend fun signUp(
        email: String,
        password: String,
        name: String,
        role: String = "SENIOR",
        linkedSeniorId: String = ""
    ): Result<User> {
        if (email.isBlank() || password.isBlank() || name.isBlank()) {
            return Result.failure(IllegalArgumentException("All fields are required"))
        }
        return authRepository.signUp(
            email = email.trim(),
            password = password,
            name = name.trim(),
            role = role,
            linkedSeniorId = linkedSeniorId.trim()
        )
    }
}
