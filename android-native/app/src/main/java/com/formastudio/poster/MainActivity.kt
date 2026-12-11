package com.formastudio.poster

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.remember
import com.formastudio.poster.state.PosterStudioState
import com.formastudio.poster.ui.FormaStudioScreen
import com.formastudio.poster.ui.theme.FormaStudioTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.parseColor("#0D0E12")),
            navigationBarStyle = SystemBarStyle.dark(Color.parseColor("#141720"))
        )

        setContent {
            val studioState = remember { PosterStudioState(applicationContext) }
            FormaStudioTheme {
                FormaStudioScreen(state = studioState)
            }
        }
    }
}
