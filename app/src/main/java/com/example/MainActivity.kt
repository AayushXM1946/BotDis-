package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.security.configureAppCheck
import com.example.ui.DiscordBotStudioApp
import com.example.ui.StudioViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        configureAppCheck(this, intent)
        enableEdgeToEdge()
        val app = application as BotStudioApplication
        setContent {
            val studioViewModel: StudioViewModel = viewModel(
                factory = StudioViewModel.Factory(app.container)
            )
            DiscordBotStudioApp(viewModel = studioViewModel)
        }
    }
}
