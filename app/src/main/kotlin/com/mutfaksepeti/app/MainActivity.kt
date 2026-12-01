package com.mutfaksepeti.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.mutfaksepeti.app.navigation.MutfakSepetiAppShell
import com.mutfaksepeti.core.designsystem.theme.MutfakSepetiTheme
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent {
            MutfakSepetiTheme {
                MutfakSepetiAppShell()
            }
        }
    }
}
