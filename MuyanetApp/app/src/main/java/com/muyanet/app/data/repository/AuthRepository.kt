package com.muyanet.app.data.repository

import com.google.firebase.FirebaseNetworkException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.FieldValue
import com.muyanet.app.data.model.AccountStatus
import com.muyanet.app.data.model.User
import com.muyanet.app.data.model.UserRole
import com.muyanet.app.data.remote.FirebaseService
import com.muyanet.app.data.remote.UserFirestoreMapper
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import kotlinx.coroutines.tasks.await

sealed interface AuthState {
    data object Loading : AuthState
    data object SignedOut : AuthState
    data class SignedIn(val user: User) : AuthState
    data class ProfileError(val message: String) : AuthState
}

class AuthOperationException(message: String, cause: Throwable? = null) : Exception(message, cause)

class AuthRepository(
    private val auth: FirebaseAuth = FirebaseService.auth,
    private val firestore: FirebaseFirestore = FirebaseService.firestore
) {
    private val mutableAuthState = MutableStateFlow<AuthState>(AuthState.Loading)
    val authState: StateFlow<AuthState> = mutableAuthState.asStateFlow()

    private var observedUid: String? = null
    private var profileListener: com.google.firebase.firestore.ListenerRegistration? = null

    private val authStateListener = FirebaseAuth.AuthStateListener { firebaseAuth ->
        val firebaseUser = firebaseAuth.currentUser
        if (firebaseUser == null) {
            observedUid = null
            profileListener?.remove()
            profileListener = null
            mutableAuthState.value = AuthState.SignedOut
        } else if (observedUid != firebaseUser.uid) {
            observeProfile(firebaseUser)
        }
    }

    init {
        auth.addAuthStateListener(authStateListener)
    }

    fun dispose() {
        auth.removeAuthStateListener(authStateListener)
        profileListener?.remove()
        profileListener = null
    }

    suspend fun register(
        displayName: String,
        email: String,
        password: String,
        phoneNumber: String,
        city: String,
        address: String,
        role: UserRole
    ) {
        if (role == UserRole.ADMIN) {
            throw AuthOperationException("Admin accounts must be provisioned by an administrator.")
        }
        if (displayName.isBlank() || email.isBlank() || password.isBlank() ||
            phoneNumber.isBlank() || city.isBlank() || address.isBlank()
        ) {
            throw AuthOperationException("Complete all required fields.")
        }
        if (!phoneNumber.matches(Regex("""\+?[0-9][0-9\s()-]{6,19}"""))) {
            throw AuthOperationException("Enter a valid phone number.")
        }

        try {
            val firebaseUser = auth.createUserWithEmailAndPassword(email.trim(), password)
                .await()
                .user ?: throw AuthOperationException("Account creation returned no user.")
            val now = System.currentTimeMillis()
            val user = User(
                uid = firebaseUser.uid,
                displayName = displayName.trim(),
                role = role,
                email = firebaseUser.email?.trim() ?: email.trim(),
                accountStatus = if (role == UserRole.TECHNICIAN) {
                    AccountStatus.PENDING
                } else {
                    AccountStatus.ACTIVE
                },
                phoneNumber = phoneNumber.trim(),
                city = city.trim(),
                address = address.trim(),
                createdAtMillis = now,
                updatedAtMillis = now
            )

            try {
                withContext(NonCancellable) {
                    val userReference = firestore.collection(USERS_COLLECTION)
                        .document(firebaseUser.uid)
                    val notificationId = "admin_registration_${firebaseUser.uid}"
                    val notificationReference = firestore.collection(NOTIFICATIONS_COLLECTION)
                        .document(notificationId)
                    val notification = mapOf(
                        "notificationId" to notificationId,
                        "recipientUid" to ADMIN_NOTIFICATION_RECIPIENT,
                        "title" to "New ${role.name.lowercase()} registration",
                        "message" to "A new ${role.name.lowercase()} account has been registered.",
                        "type" to "ADMIN_ALERT",
                        "createdAt" to FieldValue.serverTimestamp(),
                        "isRead" to false,
                        "readBy" to emptyMap<String, Boolean>(),
                        "sourceType" to "REGISTRATION",
                        "sourceId" to user.uid,
                        "sourceUid" to user.uid
                    )
                    firestore.batch()
                        .set(userReference, UserFirestoreMapper.toFirestoreMap(user))
                        .set(notificationReference, notification)
                        .commit()
                        .await()
                }
            } catch (error: Exception) {
                if (error is CancellationException) throw error
                rollbackIncompleteRegistration(firebaseUser, error)
            }
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            if (error is AuthOperationException) throw error
            throw AuthOperationException(error.toAuthMessage(), error)
        }
    }

    suspend fun signIn(email: String, password: String) {
        if (email.isBlank() || password.isBlank()) {
            throw AuthOperationException("Email and password are required.")
        }
        try {
            auth.signInWithEmailAndPassword(email.trim(), password).await()
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            throw AuthOperationException(error.toAuthMessage(), error)
        }
    }

    suspend fun sendPasswordResetEmail(email: String) {
        if (email.isBlank()) throw AuthOperationException("Enter your email address.")
        try {
            auth.sendPasswordResetEmail(email.trim()).await()
        } catch (error: CancellationException) {
            throw error
        } catch (error: FirebaseAuthException) {
            if (error.errorCode == "ERROR_USER_NOT_FOUND") return
            throw AuthOperationException(error.toAuthMessage(), error)
        } catch (error: Exception) {
            throw AuthOperationException(error.toAuthMessage(), error)
        }
    }

    suspend fun changePassword(currentPassword: String, newPassword: String) {
        if (currentPassword.isBlank()) throw AuthOperationException("Enter your current password.")
        if (newPassword.isBlank()) throw AuthOperationException("Enter a new password.")
        if (newPassword.length < 6) throw AuthOperationException("New password must be at least 6 characters.")
        if (currentPassword == newPassword) throw AuthOperationException("New password must be different from your current password.")

        val firebaseUser = auth.currentUser
            ?: throw AuthOperationException("You are not signed in.")
        val email = firebaseUser.email
            ?: throw AuthOperationException("No email is associated with this account.")

        try {
            // Re-authenticate with current password first
            val credential = com.google.firebase.auth.EmailAuthProvider
                .getCredential(email, currentPassword)
            firebaseUser.reauthenticate(credential).await()
            // Now update to new password
            firebaseUser.updatePassword(newPassword).await()
        } catch (error: CancellationException) {
            throw error
        } catch (error: FirebaseAuthException) {
            throw AuthOperationException(
                when (error.errorCode) {
                    "ERROR_WRONG_PASSWORD", "ERROR_INVALID_CREDENTIAL" ->
                        "Current password is incorrect."
                    "ERROR_WEAK_PASSWORD" ->
                        "New password is too weak. Use at least 6 characters."
                    "ERROR_REQUIRES_RECENT_LOGIN" ->
                        "Please sign out and sign in again before changing your password."
                    else -> error.toAuthMessage()
                },
                error
            )
        } catch (error: Exception) {
            throw AuthOperationException(error.toAuthMessage(), error)
        }
    }

    fun signOut() {
        auth.signOut()
    }

    private fun observeProfile(firebaseUser: FirebaseUser) {
        observedUid = firebaseUser.uid
        profileListener?.remove()
        profileListener = firestore.collection(USERS_COLLECTION)
            .document(firebaseUser.uid)
            .addSnapshotListener { snapshot, error ->
                if (auth.currentUser?.uid != firebaseUser.uid) return@addSnapshotListener
                if (error != null) {
                    mutableAuthState.value = AuthState.ProfileError(error.toAuthMessage())
                    return@addSnapshotListener
                }
                val user = snapshot?.data?.let(UserFirestoreMapper::userFromFirestore)
                mutableAuthState.value = if (user != null && user.uid == firebaseUser.uid) {
                    AuthState.SignedIn(user)
                } else {
                    AuthState.ProfileError(
                        "Your account profile is missing or invalid. Contact support for help."
                    )
                }
            }
    }

    private suspend fun rollbackIncompleteRegistration(
        firebaseUser: FirebaseUser,
        profileError: Exception
    ): Nothing {
        try {
            firebaseUser.delete().await()
        } catch (rollbackError: Exception) {
            throw AuthOperationException(
                "Your account was created but profile setup failed. Contact support before trying again.",
                rollbackError
            )
        }
        throw AuthOperationException(
            "Could not save your account profile. ${profileError.toAuthMessage()}",
            profileError
        )
    }

    private fun Throwable.toAuthMessage(): String = when {
        this is FirebaseNetworkException ->
            "Network error. Check your connection and try again."
        this is FirebaseAuthException -> when (errorCode) {
            "ERROR_INVALID_EMAIL" -> "Enter a valid email address."
            "ERROR_WRONG_PASSWORD", "ERROR_INVALID_CREDENTIAL", "ERROR_USER_NOT_FOUND" ->
                "The email or password is incorrect."
            "ERROR_EMAIL_ALREADY_IN_USE" -> "An account already exists for this email."
            "ERROR_WEAK_PASSWORD" -> "Choose a stronger password (at least 6 characters)."
            "ERROR_OPERATION_NOT_ALLOWED" ->
                "Email/password sign-up is disabled for this Firebase project. Enable it in Firebase Console."
            "ERROR_NETWORK_REQUEST_FAILED" -> "Network error. Check your connection and try again."
            else -> "Authentication failed. Please try again."
        }
        this is FirebaseFirestoreException -> when (code) {
            FirebaseFirestoreException.Code.UNAVAILABLE ->
                "Network error. Check your connection and try again."
            FirebaseFirestoreException.Code.PERMISSION_DENIED ->
                "Firestore denied saving your profile. Check that the deployed Firestore rules allow profile creation."
            FirebaseFirestoreException.Code.UNAUTHENTICATED ->
                "Your session expired while saving your profile. Sign in again."
            else -> "Firestore could not save your profile (${code.name}). Please try again."
        }
        else -> "Something went wrong. Please try again."
    }

    private companion object {
        const val USERS_COLLECTION = "users"
        const val NOTIFICATIONS_COLLECTION = "notifications"
        const val ADMIN_NOTIFICATION_RECIPIENT = "ADMIN"
    }
}

