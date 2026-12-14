package com.platewise.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import com.platewise.app.ui.nav.PlateWiseApp
import com.platewise.app.ui.planner.PlateWiseViewModel
import com.platewise.app.ui.theme.PlateWiseTheme

class MainActivity : ComponentActivity() {

    // The ViewModel survives rotation, so the planner inputs and later screens keep state.
    private val viewModel: PlateWiseViewModel by viewModels {
        PlateWiseViewModel.Factory.from(applicationContext)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            PlateWiseTheme {
                PlateWiseApp(viewModel = viewModel)
            }
        }
    }
}
