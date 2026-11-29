package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ui.BableApp
import com.example.ui.theme.BableTheme
import com.example.viewmodel.BableViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val bableViewModel: BableViewModel = viewModel()
            val prefs by bableViewModel.appPreferences.collectAsStateWithLifecycle()
            BableTheme(
                themeMode = prefs.themeMode,
                glowIntensity = prefs.glowIntensity,
            ) {
                BableApp(viewModel = bableViewModel)
            }
        }
    }
}
