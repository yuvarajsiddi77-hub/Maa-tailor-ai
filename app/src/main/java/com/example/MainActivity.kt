package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.core.configureAppCheck
import com.example.ui.navigation.MaaTailorApp
import com.example.ui.theme.MaaTailorTheme
import com.example.ui.viewmodel.TailorStudioViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Configure Firebase App Check with launch intent before any UI, ViewModels, or AI calls.
        configureAppCheck(this, intent)

        enableEdgeToEdge()

        setContent {
            MaaTailorTheme {
                val studioViewModel: TailorStudioViewModel = viewModel(
                    factory = TailorStudioViewModel.provideFactory(application)
                )
                MaaTailorApp(viewModel = studioViewModel)
            }
        }
    }
}
