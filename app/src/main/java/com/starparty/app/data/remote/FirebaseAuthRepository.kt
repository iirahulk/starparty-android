package com.starparty.app.data.remote

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.GoogleAuthProvider
import com.starparty.app.core.common.EmailValidator
import com.starparty.app.domain.repository.AuthRepository
import kotlinx.coroutines.tasks.await

/**
 * Production Firebase Auth adapter supporting Google Sign-In (via ID token)
 * and real Email/Password authentication with email verification links.
 */
class FirebaseAuthRepository(
    private val auth: FirebaseAuth = FirebaseAuth.getInstance(),
) : AuthRepository {

    override fun currentUid(): String? = auth.currentUser?.uid

    override suspend fun sendEmailVerificationCode(email: String): Result<String> {
        if (!EmailValidator.isValid(email)) {
            return Result.failure(IllegalArgumentException("Please enter a valid email address."))
        }
        return Result.failure(
            IllegalStateException("Use Email & Password Sign-In or Google Sign-In with Firebase Auth.")
        )
    }

    override suspend fun verifyEmailCode(email: String, code: String): Result<String> =
        Result.failure(
            IllegalStateException("Legacy OTP code mode is replaced by Firebase Auth.")
        )

    override suspend fun signInWithEmailPassword(
        email: String,
        password: String,
    ): Result<Pair<String, Boolean>> = runCatching {
        val cleanEmail = email.trim().lowercase()
        require(EmailValidator.isValid(cleanEmail)) { "Please enter a valid email address." }
        require(password.length >= 6) { "Password must be at least 6 characters." }
        val res = auth.signInWithEmailAndPassword(cleanEmail, password).await()
        val user = res.user ?: error("Sign-in succeeded but Firebase user was null.")
        (user.email ?: cleanEmail) to user.isEmailVerified
    }

    override suspend fun createAccountWithEmailPassword(
        email: String,
        password: String,
    ): Result<String> = runCatching {
        val cleanEmail = email.trim().lowercase()
        require(EmailValidator.isValid(cleanEmail)) { "Please enter a valid email address." }
        require(password.length >= 6) { "Password must be at least 6 characters." }
        val res = auth.createUserWithEmailAndPassword(cleanEmail, password).await()
        val user = res.user ?: error("Account creation succeeded but Firebase user was null.")
        runCatching { user.sendEmailVerification().await() }
        user.email ?: cleanEmail
    }

    override suspend fun sendVerificationEmail(): Result<Unit> = runCatching {
        val user = auth.currentUser ?: error("Not signed in.")
        user.sendEmailVerification().await()
    }

    override suspend fun refreshEmailVerified(): Boolean {
        val user = auth.currentUser ?: return false
        runCatching { user.reload().await() }
        return auth.currentUser?.isEmailVerified == true
    }

    override suspend fun signInWithGoogleIdToken(idToken: String): Result<Pair<String, String>> =
        runCatching {
            val credential = GoogleAuthProvider.getCredential(idToken, null)
            val res = auth.signInWithCredential(credential).await()
            val user = res.user ?: error("Google Sign-In failed to return a Firebase user.")
            val email = user.email?.trim()?.lowercase() ?: error("Google account has no email.")
            val displayName = user.displayName?.trim().orEmpty().ifBlank { email.substringBefore("@") }
            email to displayName
        }
}
