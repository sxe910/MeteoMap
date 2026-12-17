package com.example.meteomap.data.auth

import com.example.meteomap.domain.model.AuthUser
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class FirebaseAuthSessionProvider @Inject constructor(
    private val firebaseAuth: FirebaseAuth
) : AuthSessionProvider {

    override val authState: Flow<AuthUser?> = callbackFlow {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            trySend(auth.currentUser?.toDomain())
        }
        firebaseAuth.addAuthStateListener(listener)
        awaitClose { firebaseAuth.removeAuthStateListener(listener) }
    }

    override val currentUser: AuthUser?
        get() = firebaseAuth.currentUser?.toDomain()

    override val isLoggedIn: Boolean
        get() = firebaseAuth.currentUser != null

    override suspend fun signIn(email: String, password: String): Result<AuthUser> {
        return runCatching {
            val result = firebaseAuth.signInWithEmailAndPassword(email.trim(), password).await()
            result.user?.toDomain() ?: error("Firebase returned null user after sign in.")
        }
    }

    override suspend fun register(email: String, password: String): Result<AuthUser> {
        return runCatching {
            val result = firebaseAuth.createUserWithEmailAndPassword(email.trim(), password).await()
            result.user?.toDomain() ?: error("Firebase returned null user after registration.")
        }
    }

    override fun signOut() {
        firebaseAuth.signOut()
    }

    private fun FirebaseUser.toDomain(): AuthUser = AuthUser(
        uid = uid,
        email = email
    )
}
