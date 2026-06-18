package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import com.example.ui.screens.DashboardScreen
import com.example.ui.theme.MyApplicationTheme
import com.example.viewmodel.WeighbridgeViewModel
import com.example.viewmodel.WeighbridgeViewModelFactory

class MainActivity : ComponentActivity() {
    
    // Inject the factory to build our high-fidelity ViewModel containing database references
    private val viewModel: WeighbridgeViewModel by viewModels {
        WeighbridgeViewModelFactory(application)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        
        // Edge-to-Edge full bleed layout enabled
        enableEdgeToEdge()
        
        setContent {
            MyApplicationTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = androidx.compose.ui.graphics.Color(0xFF101317) // Theme background
                ) {
                    DashboardScreen(viewModel = viewModel)
                }
            }
        }
    }
}
