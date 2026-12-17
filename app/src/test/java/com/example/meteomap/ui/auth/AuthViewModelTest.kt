package com.example.meteomap.ui.auth

import com.example.meteomap.testing.FakeAuthSessionProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class AuthViewModelTest {

    private val dispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `successful login wipes typed credentials so they are not pre-filled after logout`() =
        runTest(dispatcher) {
            val auth = FakeAuthSessionProvider()
            val viewModel = AuthViewModel(auth)
            viewModel.onEmailChange("user@example.com")
            viewModel.onPasswordChange("secret123")

            viewModel.submit()
            advanceUntilIdle()
            auth.signOut()

            val state = viewModel.uiState.value
            assertEquals("", state.email)
            assertEquals("", state.password)
            assertEquals(false, state.isLoading)
        }

    @Test
    fun `failed login keeps the email for correction and shows an error`() = runTest(dispatcher) {
        val auth = FakeAuthSessionProvider().apply {
            nextAuthResult = Result.failure(IllegalStateException("boom"))
        }
        val viewModel = AuthViewModel(auth)
        viewModel.onEmailChange("user@example.com")
        viewModel.onPasswordChange("secret123")

        viewModel.submit()
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals("user@example.com", state.email)
        assertNotNull(state.errorMessage)
        assertNull(auth.currentUser)
    }

    @Test
    fun `invalid email is rejected before contacting Firebase`() = runTest(dispatcher) {
        val auth = FakeAuthSessionProvider()
        val viewModel = AuthViewModel(auth)
        viewModel.onEmailChange("not-an-email")
        viewModel.onPasswordChange("secret123")

        viewModel.submit()
        advanceUntilIdle()

        assertEquals("Please enter a valid email address.", viewModel.uiState.value.errorMessage)
        assertNull(auth.currentUser)
    }
}
