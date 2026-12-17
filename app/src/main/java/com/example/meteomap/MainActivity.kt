package com.example.meteomap

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.example.meteomap.data.auth.AuthSessionProvider
import com.example.meteomap.domain.model.AuthUser
import com.example.meteomap.ui.auth.AuthScreen
import com.example.meteomap.ui.map.MapScreen
import com.example.meteomap.ui.theme.MeteoMapTheme
import dagger.hilt.android.AndroidEntryPoint
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

@HiltViewModel
class MainViewModel @Inject constructor(
    authSessionProvider: AuthSessionProvider
) : ViewModel() {
    val authUser: StateFlow<AuthUser?> = authSessionProvider.authState
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = authSessionProvider.currentUser
        )
}

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MeteoMapTheme {
                val mainViewModel: MainViewModel = hiltViewModel()
                val currentUser by mainViewModel.authUser.collectAsStateWithLifecycle()

                if (currentUser == null) {
                    AuthScreen()
                } else {
                    MapScreen(userEmail = currentUser?.email.orEmpty())
                }
            }
        }
    }
}
