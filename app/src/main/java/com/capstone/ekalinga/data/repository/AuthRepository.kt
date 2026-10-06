package com.capstone.ekalinga.data.repository

import android.util.Log
import com.capstone.ekalinga.data.model.User
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AuthRepository @Inject constructor(
    private val firebaseAuth: FirebaseAuth,
    private val firestore: FirebaseFirestore
) {
    private val repositoryScope = CoroutineScope(Dispatchers.IO + SupervisorJob())

    private val _currentUserProfile = MutableStateFlow<User?>(null)
    val currentUserProfile: StateFlow<User?> = _currentUserProfile.asStateFlow()

    init {
        firebaseAuth.addAuthStateListener { auth ->
            val firebaseUser = auth.currentUser
            if (firebaseUser != null) {
                repositoryScope.launch {
                    loadAndEmitProfile(firebaseUser.uid)
                }
            } else {
                _currentUserProfile.value = null
            }
        }
    }

    private suspend fun loadAndEmitProfile(uid: String) {
        val profile = getUserProfile(uid)
        if (profile != null) {
            _currentUserProfile.value = profile
        } else {
            val currentProfile = _currentUserProfile.value
            if (currentProfile?.id == uid) {
                saveUserProfile(currentProfile)
                return
            }
            Log.w("AuthRepo", "Profile unavailable for authenticated user $uid; retaining no assumed role")
            _currentUserProfile.value = null
        }
    }

    suspend fun refreshUserProfile(): User? {
        val uid = currentUserId ?: return null
        val profile = getUserProfile(uid)
        if (profile != null) {
            _currentUserProfile.value = profile
        }
        return profile
    }

    val currentUserState: Flow<User?> = callbackFlow {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            val firebaseUser = auth.currentUser
            if (firebaseUser != null) {
                trySend(User(id = firebaseUser.uid, email = firebaseUser.email ?: ""))
            } else {
                trySend(null)
            }
        }
        firebaseAuth.addAuthStateListener(listener)
        awaitClose { firebaseAuth.removeAuthStateListener(listener) }
    }

    val currentUserId: String?
        get() = firebaseAuth.currentUser?.uid

    suspend fun login(email: String, password: String): Result<User> {
        return try {
            Log.d("AuthRepo", "Attempting login for: $email")
            val result = firebaseAuth.signInWithEmailAndPassword(email, password).await()
            val firebaseUser = result.user ?: throw Exception("Login failed: Firebase User is null")
            
            Log.d("AuthRepo", "Login success, fetching profile for: ${firebaseUser.uid}")
            val user = getUserProfile(firebaseUser.uid)
                ?: throw IllegalStateException("Your account profile could not be loaded. Check your connection and try again.")
            _currentUserProfile.value = user
            
            Result.success(user)
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            Log.e("AuthRepo", "Login failed: ${e.message}", e)
            Result.failure(e)
        }
    }

    suspend fun signUp(
        email: String,
        password: String,
        name: String,
        role: String = "SENIOR",
        linkedSeniorId: String = ""
    ): Result<User> {
        return try {
            Log.d("AuthRepo", "Attempting sign up for: $email ($role)")
            val result = firebaseAuth.createUserWithEmailAndPassword(email, password).await()
            val firebaseUser = result.user ?: throw Exception("Sign up failed: Firebase User is null")
            
            val user = User(
                id = firebaseUser.uid,
                email = email,
                name = name,
                role = role,
                linkedSeniorId = linkedSeniorId
            )
            
            Log.d("AuthRepo", "User created in Auth, saving profile to Firestore...")
            
            // Create user profile in Firestore and WAIT for it
            _currentUserProfile.value = user
            val saveResult = saveUserProfile(user)
            if (saveResult.isFailure) {
                val error = saveResult.exceptionOrNull()
                    ?: IllegalStateException("The account profile could not be saved.")
                Log.e("AuthRepo", "Auth succeeded but Firestore profile save failed", error)
                return Result.failure(
                    IllegalStateException(
                        "Your account was created, but its profile could not be saved. Sign in again after checking your connection.",
                        error
                    )
                )
            }
            
            _currentUserProfile.value = user
            Result.success(user)
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            Log.e("AuthRepo", "Sign up failed: ${e.message}", e)
            Result.failure(e)
        }
    }

    fun signOut() {
        android.util.Log.d("AuthRepo", "Signing out user: $currentUserId")
        firebaseAuth.signOut()
        _currentUserProfile.value = null
    }

    suspend fun getUserProfile(userId: String): User? {
        return try {
            android.util.Log.d("AuthRepo", "Fetching profile for UID: $userId")
            val snapshot = firestore.collection("users").document(userId).get().await()
            if (!snapshot.exists()) {
                Log.w("AuthRepo", "Profile not found in Firestore for UID: $userId")
                return null
            }
            snapshot.toObject(User::class.java).also {
                Log.d("AuthRepo", "Profile loaded: ${it?.name}")
            }
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            Log.e("AuthRepo", "Error getting user profile: ${e.message}", e)
            null
        }
    }

    suspend fun saveUserProfile(user: User): Result<Unit> {
        return try {
            android.util.Log.d("AuthRepo", "Saving profile for UID: ${user.id} to collection 'users'")
            firestore.collection("users").document(user.id).set(user).await()
            _currentUserProfile.value = user
            android.util.Log.d("AuthRepo", "Profile saved successfully")
            Result.success(Unit)
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            android.util.Log.e("AuthRepo", "Error saving user profile: ${e.message}", e)
            Result.failure(e)
        }
    }

    suspend fun updateLinkedSeniorId(userId: String, linkedSeniorId: String): Result<Unit> {
        return try {
            firestore.collection("users")
                .document(userId)
                .update("linkedSeniorId", linkedSeniorId)
                .await()
            if (_currentUserProfile.value?.id == userId) {
                _currentUserProfile.value = _currentUserProfile.value?.copy(
                    linkedSeniorId = linkedSeniorId
                )
            }
            Result.success(Unit)
        } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            Log.e("AuthRepo", "Failed to update linked senior for user $userId", e)
            Result.failure(e)
        }
    }

    suspend fun clearLinkedSeniorIfMatches(userId: String, seniorId: String): Result<Unit> {
        return try {
            val userReference = firestore.collection("users").document(userId)
            firestore.runTransaction { transaction ->
                val snapshot = transaction.get(userReference)
                if (snapshot.getString("linkedSeniorId") == seniorId) {
                    transaction.update(userReference, "linkedSeniorId", "")
                }
            }.await()
            if (_currentUserProfile.value?.id == userId &&
                _currentUserProfile.value?.linkedSeniorId == seniorId
            ) {
                _currentUserProfile.value = _currentUserProfile.value?.copy(linkedSeniorId = "")
            }
            Result.success(Unit)
        } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            Log.e("AuthRepo", "Failed to revoke linked senior for user $userId", e)
            Result.failure(e)
        }
    }
}
