package com.example.meteomap.data.remote

import com.example.meteomap.data.auth.AuthSessionProvider
import com.example.meteomap.domain.model.UnauthorizedException
import io.mockk.every
import io.mockk.mockk
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class AuthGuardInterceptorTest {

    private lateinit var server: MockWebServer
    private lateinit var authSessionProvider: AuthSessionProvider
    private lateinit var client: OkHttpClient

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
        authSessionProvider = mockk()
        client = OkHttpClient.Builder()
            .addInterceptor(AuthGuardInterceptor(authSessionProvider))
            .build()
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    @Test(expected = UnauthorizedException::class)
    fun `blocks request and sends nothing to server when user is logged out`() {
        every { authSessionProvider.isLoggedIn } returns false
        server.enqueue(MockResponse().setBody("[]"))

        try {
            client.newCall(Request.Builder().url(server.url("/v1/stations")).build()).execute()
        } finally {
            assertEquals(0, server.requestCount)
        }
    }

    @Test
    fun `allows request to proceed when user is logged in`() {
        every { authSessionProvider.isLoggedIn } returns true
        server.enqueue(MockResponse().setResponseCode(200).setBody("[]"))

        val response = client.newCall(
            Request.Builder().url(server.url("/v1/stations")).build()
        ).execute()

        assertTrue(response.isSuccessful)
        assertEquals(1, server.requestCount)
    }
}
