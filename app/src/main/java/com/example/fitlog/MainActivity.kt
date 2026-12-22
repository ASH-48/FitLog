package com.example.fitlog

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import com.example.fitlog.ui.FitLogApp
import com.example.fitlog.ui.theme.FitLogTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val container = (application as FitLogApplication).container
        if (intent?.getBooleanExtra(EXTRA_OPEN_TODAY, false) == true) {
            container.requestOpenToday()
        }
        setContent {
            val settings by container.settingsRepository.settings.collectAsState()
            FitLogTheme(themeChoice = settings.theme) {
                FitLogApp(container = container)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (intent.getBooleanExtra(EXTRA_OPEN_TODAY, false)) {
            (application as FitLogApplication).container.requestOpenToday()
        }
    }

    companion object {
        const val EXTRA_OPEN_TODAY = "extra_open_today"
    }
}
