package com.example.meteomap.data.auth

import com.example.meteomap.domain.model.AuthUser
import kotlinx.coroutines.flow.Flow

interface AuthSessionProvider {
    val authState: Flow<AuthUser?>
    val currentUser: AuthUser?
    val isLoggedIn: Boolean

    suspend fun signIn(email: String, password: String): Result<AuthUser>
    suspend fun register(email: String, password: String): Result<AuthUser>
    fun signOut()
}
