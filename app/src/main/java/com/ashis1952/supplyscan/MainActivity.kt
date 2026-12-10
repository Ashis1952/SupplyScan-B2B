package com.ashis1952.supplyscan

import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.ashis1952.supplyscan.data.model.UserProfile
import com.ashis1952.supplyscan.data.repository.AuthRepository
import com.ashis1952.supplyscan.ui.auth.AuthPortalScreen
import com.ashis1952.supplyscan.ui.dashboards.RoleDashboardRouter

class MainActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val authRepository = AuthRepository()

        setContent {
            MaterialTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    var currentUser by remember { mutableStateOf<UserProfile?>(null) }
                    var isCheckingSession by remember { mutableStateOf(true) }

                    LaunchedEffect(Unit) {
                        val uid = authRepository.getCurrentUid()
                        if (uid != null) {
                            currentUser = authRepository.fetchUserProfile(uid).getOrNull()
                        }
                        isCheckingSession = false
                    }

                    when {
                        isCheckingSession -> {
                            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                CircularProgressIndicator()
                            }
                        }
                        currentUser != null -> {
                            RoleDashboardRouter(
                                user = currentUser!!,
                                repository = authRepository,
                                onLogout = { currentUser = null }
                            )
                        }
                        else -> {
                            AuthPortalScreen(
                                repository = authRepository,
                                onAuthenticated = { profile -> currentUser = profile }
                            )
                        }
                    }
                }
            }
        }
    }
}
