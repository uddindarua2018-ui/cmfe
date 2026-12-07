package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.theme.CmfeTheme
import com.example.ui.AttendDeskApp
import com.example.update.UpdateCheckerHost
import com.example.viewmodel.MainViewModel

class MainActivity : ComponentActivity() {
    private val viewModel: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            CmfeTheme {
                val updateState by viewModel.updateState.collectAsStateWithLifecycle()
                AttendDeskApp(viewModel = viewModel)
                UpdateCheckerHost(
                    updateState = updateState,
                    onAutoCheckLaunch = { viewModel.triggerStartupUpdateCheck() },
                    onDismissDialog = { viewModel.dismissUpdateDialog() }
                )
            }
        }
    }
}
