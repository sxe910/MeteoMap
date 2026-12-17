package com.example.meteomap.testing

import com.example.meteomap.data.auth.AuthSessionProvider
import com.example.meteomap.domain.model.AuthUser
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow

/** In-memory [AuthSessionProvider] whose session can be changed at any point in a test. */
class FakeAuthSessionProvider(initialUser: AuthUser? = null) : AuthSessionProvider {

    private val state = MutableStateFlow(initialUser)

    var signOutCalls = 0
        private set

    /** When set, signIn/register return this instead of succeeding. */
    var nextAuthResult: Result<AuthUser>? = null

    override val authState: Flow<AuthUser?> = state
    override val currentUser: AuthUser? get() = state.value
    override val isLoggedIn: Boolean get() = state.value != null

    fun setUser(user: AuthUser?) {
        state.value = user
    }

    override suspend fun signIn(email: String, password: String): Result<AuthUser> =
        (nextAuthResult ?: Result.success(AuthUser(uid = "uid-$email", email = email)))
            .onSuccess { state.value = it }

    override suspend fun register(email: String, password: String): Result<AuthUser> =
        signIn(email, password)

    override fun signOut() {
        signOutCalls++
        state.value = null
    }

    companion object {
        val USER_A = AuthUser(uid = "uid-a", email = "a@example.com")
        val USER_B = AuthUser(uid = "uid-b", email = "b@example.com")
    }
}
