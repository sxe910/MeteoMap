package com.example.meteomap.data.remote

import com.example.meteomap.domain.model.UnauthorizedException
import com.example.meteomap.testing.FakeAuthSessionProvider
import com.example.meteomap.testing.FakeAuthSessionProvider.Companion.USER_A
import com.example.meteomap.testing.FakeAuthSessionProvider.Companion.USER_B
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.mockwebserver.Dispatcher
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class AuthGuardInterceptorTest {

    private lateinit var server: MockWebServer
    private lateinit var authSessionProvider: FakeAuthSessionProvider
    private lateinit var client: OkHttpClient

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
        authSessionProvider = FakeAuthSessionProvider()
        client = OkHttpClient.Builder()
            .addInterceptor(AuthGuardInterceptor(authSessionProvider))
            .build()
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    private fun stationsRequest() = Request.Builder().url(server.url("/v1/stations")).build()

    /** Server that changes the auth session while the request is being served. */
    private fun respondAfterSessionChange(newUser: com.example.meteomap.domain.model.AuthUser?) {
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                authSessionProvider.setUser(newUser)
                return MockResponse().setResponseCode(200).setBody("[]")
            }
        }
    }

    @Test(expected = UnauthorizedException::class)
    fun `blocks request and sends nothing to server when user is logged out`() {
        server.enqueue(MockResponse().setBody("[]"))

        try {
            client.newCall(stationsRequest()).execute()
        } finally {
            assertEquals(0, server.requestCount)
        }
    }

    @Test
    fun `allows request to proceed when user is logged in`() {
        authSessionProvider.setUser(USER_A)
        server.enqueue(MockResponse().setResponseCode(200).setBody("[]"))

        val response = client.newCall(stationsRequest()).execute()

        assertTrue(response.isSuccessful)
        assertEquals(1, server.requestCount)
    }

    @Test(expected = UnauthorizedException::class)
    fun `discards response when user signs out while request is in flight`() {
        authSessionProvider.setUser(USER_A)
        respondAfterSessionChange(newUser = null)

        client.newCall(stationsRequest()).execute()
    }

    @Test(expected = UnauthorizedException::class)
    fun `discards response when a different user signs in while request is in flight`() {
        authSessionProvider.setUser(USER_A)
        respondAfterSessionChange(newUser = USER_B)

        client.newCall(stationsRequest()).execute()
    }
}
