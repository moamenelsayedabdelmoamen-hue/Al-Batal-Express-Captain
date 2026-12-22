package com.example

import android.content.Intent
import android.graphics.Color as AndroidColor
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.CaptainViewModel
import com.example.ui.navigation.AppNavigation
import com.example.ui.theme.AppThemePreferences
import com.example.ui.theme.ElBatalTheme

class MainActivity : ComponentActivity() {
    private val captainViewModel: CaptainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        AppThemePreferences.init(applicationContext)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT)
        )
        setContent {
            val isDarkTheme by AppThemePreferences.isDarkTheme.collectAsStateWithLifecycle()
            SideEffect {
                val barStyle = if (isDarkTheme) {
                    SystemBarStyle.dark(AndroidColor.TRANSPARENT)
                } else {
                    SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT)
                }
                enableEdgeToEdge(
                    statusBarStyle = barStyle,
                    navigationBarStyle = barStyle
                )
            }
            ElBatalTheme(darkTheme = isDarkTheme) {
                AppNavigation(viewModel = captainViewModel)
            }
        }
        runCatching { captainViewModel.handleNotificationIntent(intent) }
    }

    override fun onResume() {
        super.onResume()
        runCatching { captainViewModel.onAppForegrounded() }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        runCatching { captainViewModel.handleNotificationIntent(intent) }
    }
}

