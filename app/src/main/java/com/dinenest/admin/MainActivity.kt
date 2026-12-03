package com.dinenest.admin

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.dinenest.admin.data.AdminRepository
import com.dinenest.admin.data.ThemePrefs
import com.dinenest.admin.ui.theme.AdminLoginScreen
import com.dinenest.admin.ui.theme.AdminMainScreen
import com.dinenest.admin.ui.theme.DineNestTheme
import com.google.firebase.auth.FirebaseAuth

enum class AdminStage { CHECKING, LOGIN, HOME }

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val systemDark = isSystemInDarkTheme()
            var darkMode by remember {
                mutableStateOf(ThemePrefs.load(this@MainActivity, systemDark))
            }

            DisposableEffect(darkMode) {
                val barStyle = if (darkMode) {
                    SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
                } else {
                    SystemBarStyle.light(
                        android.graphics.Color.TRANSPARENT,
                        android.graphics.Color.TRANSPARENT
                    )
                }
                enableEdgeToEdge(statusBarStyle = barStyle, navigationBarStyle = barStyle)
                onDispose { }
            }

            DineNestTheme(darkTheme = darkMode) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    // A saved session still has to be an admin account.
                    var stage by remember {
                        mutableStateOf(
                            if (FirebaseAuth.getInstance().currentUser == null) AdminStage.LOGIN
                            else AdminStage.CHECKING
                        )
                    }

                    LaunchedEffect(stage) {
                        if (stage == AdminStage.CHECKING) {
                            AdminRepository.checkAdmin { isAdmin ->
                                if (isAdmin) {
                                    stage = AdminStage.HOME
                                } else {
                                    AdminRepository.signOut()
                                    stage = AdminStage.LOGIN
                                }
                            }
                        }
                    }

                    when (stage) {
                        AdminStage.CHECKING -> Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) { CircularProgressIndicator() }

                        AdminStage.LOGIN -> AdminLoginScreen(
                            onLoggedIn = { stage = AdminStage.HOME }
                        )

                        AdminStage.HOME -> AdminMainScreen(
                            onLogout = {
                                AdminRepository.signOut()
                                stage = AdminStage.LOGIN
                            },
                            darkMode = darkMode,
                            onDarkModeChange = {
                                darkMode = it
                                ThemePrefs.save(this@MainActivity, it)
                            }
                        )
                    }
                }
            }
        }
    }
}
