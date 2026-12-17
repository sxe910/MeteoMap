package com.example.meteomap.data.remote

import com.example.meteomap.data.auth.AuthSessionProvider
import com.example.meteomap.domain.model.UnauthorizedException
import okhttp3.Interceptor
import okhttp3.Response
import javax.inject.Inject

/**
 * Enforces in the data/network layer that no HTTP request to the weather API
 * can be sent unless a user is currently authenticated.
 */
class AuthGuardInterceptor @Inject constructor(
    private val authSessionProvider: AuthSessionProvider
) : Interceptor {

    override fun intercept(chain: Interceptor.Chain): Response {
        if (!authSessionProvider.isLoggedIn) {
            throw UnauthorizedException(
                "Blocked API request to ${chain.request().url.encodedPath}: user is not logged in."
            )
        }
        return chain.proceed(chain.request())
    }
}
