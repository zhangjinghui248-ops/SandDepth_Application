package com.sand_depth.application

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.sand_depth.application.ui.SandPatchApp
import com.sand_depth.application.ui.theme.Application01Theme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            Application01Theme {
                SandPatchApp()
            }
        }
    }
}

