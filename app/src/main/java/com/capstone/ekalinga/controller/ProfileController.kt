package com.capstone.ekalinga.controller

import com.capstone.ekalinga.data.model.User
import com.capstone.ekalinga.data.repository.AuthRepository
import kotlinx.coroutines.flow.StateFlow
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Controller responsible for user profile business logic.
 * Handles profile loading, editing, saving, and sign-out.
 */
@Singleton
class ProfileController @Inject constructor(
    private val authRepository: AuthRepository,
) {
    /** The currently authenticated user's ID, or null if not logged in. */
    val currentUserId: String?
        get() = authRepository.currentUserId

    val currentUserProfile: StateFlow<User?>
        get() = authRepository.currentUserProfile

    /**
     * Saves the updated user profile to Firestore.
     * Constructs the updated user from the current user and edited fields.
     * @return The updated [User] on success, or the persistence failure.
     */
    suspend fun saveProfile(
        currentUser: User,
        name: String,
        dob: String,
        bloodType: String,
        height: String,
        weight: String
    ): Result<User> {
        val parsedHeight = height.toDoubleOrNull()
        val parsedWeight = weight.toDoubleOrNull()
        if ((height.isNotBlank() && (parsedHeight == null || parsedHeight < 0)) ||
            (weight.isNotBlank() && (parsedWeight == null || parsedWeight < 0))
        ) {
            return Result.failure(IllegalArgumentException("Enter valid non-negative height and weight values."))
        }
        val updatedUser = currentUser.copy(
            name = name.trim(),
            dob = dob.trim(),
            bloodType = bloodType.trim(),
            height = parsedHeight ?: 0.0,
            weight = parsedWeight ?: 0.0
        )
        return authRepository.saveUserProfile(updatedUser).map { updatedUser }
    }

    /** Signs the current user out of Firebase Auth. */
    fun signOut() {
        authRepository.signOut()
    }
}
