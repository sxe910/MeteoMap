package com.example.meteomap.data.remote

import com.example.meteomap.data.auth.AuthSessionProvider
import com.example.meteomap.domain.model.UnauthorizedException
import okhttp3.Interceptor
import okhttp3.Response
import javax.inject.Inject

/**
 * Enforces in the data/network layer that no HTTP request to the weather API
 * can be sent unless a user is currently authenticated.
 *
 * The session is checked twice:
 *  1. before the request is sent: no user, no request;
 *  2. after the response arrives: if the user signed out, or a different user
 *     signed in, while the request was in flight, the response is discarded so
 *     data fetched for one session is never handed to another.
 */
class AuthGuardInterceptor @Inject constructor(
    private val authSessionProvider: AuthSessionProvider
) : Interceptor {

    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        val sessionUid = authSessionProvider.currentUser?.uid
            ?: throw UnauthorizedException(
                "Blocked API request to ${request.url.encodedPath}: user is not logged in."
            )

        val response = chain.proceed(request)

        if (authSessionProvider.currentUser?.uid != sessionUid) {
            response.close()
            throw UnauthorizedException(
                "Discarded API response for ${request.url.encodedPath}: " +
                    "the auth session ended while the request was in flight."
            )
        }
        return response
    }
}
