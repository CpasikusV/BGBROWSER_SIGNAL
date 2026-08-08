package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import com.example.ui.BrowserScreen
import com.example.ui.theme.MyApplicationTheme

class MainActivity : ComponentActivity() {
    private val browserViewModel: BrowserViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        try {
            startService(Intent(this, AppCleanupService::class.java))
        } catch (e: Exception) {
            e.printStackTrace()
        }
        enableEdgeToEdge()
        setContent {
            val themeMode by browserViewModel.themeMode.collectAsState()
            MyApplicationTheme(themeMode = themeMode) {
                BrowserScreen(
                    viewModel = browserViewModel,
                    modifier = Modifier.fillMaxSize(),
                    onExitRequested = {
                        browserViewModel.clearAllSessions()
                        finish()
                    }
                )
            }
        }
    }

    override fun onDestroy() {
        if (isFinishing) {
            // Automatically and completely wipe history, cookies, and cache when the app is closed / destroyed
            browserViewModel.clearAllSessions()
        }
        super.onDestroy()
    }
}
