package com.clubtrack.ai.data.auth

import com.clubtrack.ai.data.models.User
import com.clubtrack.ai.data.repository.ClubRepository
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.auth.FirebaseAuthWeakPasswordException
import com.google.firebase.firestore.FirebaseFirestoreException

class AuthManager(private val repository: ClubRepository) {

    fun getCurrentUserSnapshot(): User? = repository.getCurrentFirebaseUserSnapshot()

    suspend fun login(email: String, pass: String): Result<User> {
        val trimmedEmail = email.trim()
        val password = pass

        if (trimmedEmail.isEmpty() || password.isEmpty()) {
            return Result.failure(IllegalArgumentException("Email and password cannot be empty."))
        }
        if (!isValidEmailFormat(trimmedEmail)) {
            return Result.failure(IllegalArgumentException("Please enter a valid email address."))
        }

        val result = repository.loginWithEmail(trimmedEmail, password)
        return result.fold(
            onSuccess = { Result.success(it) },
            onFailure = { Result.failure(IllegalStateException(mapAuthError(it), it)) }
        )
    }

    suspend fun register(
        fullName: String,
        email: String,
        pass: String,
        confirmPass: String
    ): Result<User> {
        val trimmedName = fullName.trim()
        val trimmedEmail = email.trim()

        if (trimmedName.isBlank()) {
            return Result.failure(IllegalArgumentException("Full name is required."))
        }
        if (!isValidEmailFormat(trimmedEmail)) {
            return Result.failure(IllegalArgumentException("Valid email address is required."))
        }
        if (pass.length < 6) {
            return Result.failure(IllegalArgumentException("Password must be at least 6 characters."))
        }
        if (pass != confirmPass) {
            return Result.failure(IllegalArgumentException("Passwords do not match."))
        }

        val result = repository.registerWithEmail(trimmedName, trimmedEmail, pass)
        return result.fold(
            onSuccess = { Result.success(it) },
            onFailure = { Result.failure(IllegalStateException(mapAuthError(it), it)) }
        )
    }

    fun logout() {
        repository.logout()
    }

    private fun isValidEmailFormat(email: String): Boolean {
        val atIndex = email.indexOf('@')
        val dotIndex = email.lastIndexOf('.')
        return email.isNotBlank() && atIndex > 0 && dotIndex > atIndex + 1 && dotIndex < email.length - 1
    }

    private fun mapAuthError(throwable: Throwable): String {
        return when (throwable) {
            is FirebaseAuthWeakPasswordException ->
                "Password is too weak. Please choose at least 6 characters."
            is FirebaseAuthInvalidCredentialsException ->
                "Invalid email or password. Please check your credentials."
            is FirebaseAuthInvalidUserException ->
                "No account found for this email address."
            is FirebaseAuthUserCollisionException ->
                "An account with this email already exists. Please log in instead."
            is FirebaseNetworkException ->
                "Network error. Check your internet connection and try again."
            is FirebaseAuthException ->
                throwable.localizedMessage ?: "Authentication failed (${throwable.errorCode})."
            is FirebaseFirestoreException ->
                if (throwable.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
                    "Firestore permission denied. Ensure firestore.rules are published in Firebase Console → Firestore Database → Rules."
                } else {
                    throwable.localizedMessage ?: "Firestore profile sync failed."
                }
            else -> throwable.localizedMessage ?: "Authentication failed. Please try again."
        }
    }
}
