package com.nyosegawa.alarm

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import com.nyosegawa.alarm.ui.AppRoot
import com.nyosegawa.alarm.ui.MainViewModel
import com.nyosegawa.alarm.ui.theme.AlarmTheme

class MainActivity : ComponentActivity() {

    private val viewModel: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            AlarmTheme {
                AppRoot(viewModel)
            }
        }
    }

    override fun onStart() {
        super.onStart()
        viewModel.onStart()
    }

    override fun onResume() {
        super.onResume()
        // Permissions may have changed in a system dialog, which only pauses this activity.
        viewModel.reload()
    }

    override fun onStop() {
        viewModel.onStop()
        super.onStop()
    }
}
