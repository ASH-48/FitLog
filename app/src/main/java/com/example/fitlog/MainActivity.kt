package com.example.fitlog

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import com.example.fitlog.ui.FitLogApp
import com.example.fitlog.ui.theme.FitLogTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val container = (application as FitLogApplication).container
        if (intent?.getBooleanExtra(EXTRA_OPEN_TODAY, false) == true) {
            container.requestOpenToday()
        }
        if (intent?.getBooleanExtra(EXTRA_OPEN_UPDATE_DIALOG, false) == true) {
            container.requestOpenUpdate()
        }
        setContent {
            val settings by container.settingsRepository.settings.collectAsState()
            FitLogTheme(themeChoice = settings.theme) {
                FitLogApp(container = container)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        (application as FitLogApplication).container.fillMissedPlansNow()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        val container = (application as FitLogApplication).container
        if (intent.getBooleanExtra(EXTRA_OPEN_TODAY, false)) {
            container.requestOpenToday()
        }
        if (intent.getBooleanExtra(EXTRA_OPEN_UPDATE_DIALOG, false)) {
            container.requestOpenUpdate()
        }
    }

    companion object {
        const val EXTRA_OPEN_TODAY = "extra_open_today"
        const val EXTRA_OPEN_UPDATE_DIALOG = "open_update_dialog"
    }
}
