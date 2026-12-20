package com.example.data

import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.auth.FirebaseAuthWeakPasswordException
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.UserProfileChangeRequest
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

private val EMAIL_REGEX = Regex("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")

object AuthValidator {
    fun validateEmail(email: String): String? {
        val trimmed = email.trim()
        return when {
            trimmed.isEmpty() -> "Email address is required."
            trimmed.length > 120 -> "Email address is too long."
            !EMAIL_REGEX.matches(trimmed) -> "Enter a valid email address."
            else -> null
        }
    }

    fun validateLoginPassword(password: String): String? {
        return when {
            password.isEmpty() -> "Password is required."
            password.length < 6 -> "Password must be at least 6 characters."
            else -> null
        }
    }

    fun validateRegistration(
        fullName: String,
        email: String,
        password: String,
        confirmPassword: String
    ): String? {
        val trimmedName = fullName.trim()
        if (trimmedName.length < 2) return "Full name must be at least 2 characters."
        if (trimmedName.length > 80) return "Full name must be 80 characters or fewer."
        validateEmail(email)?.let { return it }
        if (password.length < 8) return "Password must be at least 8 characters."
        if (!password.any { it.isLetter() } || !password.any { it.isDigit() }) {
            return "Password must include at least one letter and one number."
        }
        if (password != confirmPassword) return "Passwords do not match."
        return null
    }
}

suspend fun signInWithEmailPassword(
    email: String,
    password: String
): Result<FirebaseUser> {
    return try {
        val cleanEmail = email.trim()
        val authResult = Firebase.auth
            .signInWithEmailAndPassword(cleanEmail, password)
            .await()
        val user = authResult.user
            ?: return Result.failure(IllegalStateException("Unable to load signed-in account."))
        Result.success(user)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.w("Auth", "Email sign-in failed: ${e.javaClass.simpleName}")
        Result.failure(Exception(mapFirebaseAuthError(e)))
    }
}

suspend fun createUserWithEmailPassword(
    fullName: String,
    email: String,
    password: String
): Result<FirebaseUser> {
    return try {
        val cleanEmail = email.trim()
        val cleanName = fullName.trim()
        val authResult = Firebase.auth
            .createUserWithEmailAndPassword(cleanEmail, password)
            .await()
        val user = authResult.user
            ?: return Result.failure(IllegalStateException("Account creation failed."))
        runCatching {
            val profileUpdate = UserProfileChangeRequest.Builder()
                .setDisplayName(cleanName)
                .build()
            user.updateProfile(profileUpdate).await()
        }
        Result.success(user)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.w("Auth", "Email registration failed: ${e.javaClass.simpleName}")
        Result.failure(Exception(mapFirebaseAuthError(e)))
    }
}

private fun mapFirebaseAuthError(error: Exception): String {
    return when (error) {
        is FirebaseAuthUserCollisionException ->
            "An account with this email already exists."
        is FirebaseAuthWeakPasswordException ->
            "Password is too weak. Choose a stronger password."
        is FirebaseAuthInvalidUserException ->
            "No account found for this email address."
        is FirebaseAuthInvalidCredentialsException ->
            "Invalid email address or password."
        is FirebaseAuthException -> when (error.errorCode) {
            "ERROR_OPERATION_NOT_ALLOWED" ->
                "Email/Password sign-in is not enabled in Firebase Console."
            "ERROR_TOO_MANY_REQUESTS" ->
                "Too many attempts. Please wait a moment and try again."
            "ERROR_NETWORK_REQUEST_FAILED" ->
                "Network error. Check your internet connection."
            "ERROR_USER_DISABLED" ->
                "This account has been disabled."
            else -> error.localizedMessage ?: "Authentication failed. Please try again."
        }
        else -> error.localizedMessage ?: "Authentication failed. Please try again."
    }
}

fun signOutWithCleanup(
    credentialManager: CredentialManager,
    scope: CoroutineScope,
    onComplete: () -> Unit = {}
) {
    scope.launch {
        withContext(NonCancellable) {
            try {
                credentialManager.clearCredentialState(ClearCredentialStateRequest())
            } catch (e: Exception) {
                Log.w("Auth", "Failed to clear credential state: ${e.message}")
            } finally {
                Firebase.auth.signOut()
                onComplete()
            }
        }
    }
}
