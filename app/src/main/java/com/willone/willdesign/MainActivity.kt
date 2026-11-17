package com.willone.willdesign

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.ui.graphics.toArgb
import com.willone.willdesign.core.designsystem.WdColors
import com.willone.willdesign.core.designsystem.WillDesignTheme
import com.willone.willdesign.navigation.WillDesignNavHost
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Light page background with dark status-bar icons, as in the reference.
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(WdColors.Background.toArgb(), WdColors.Background.toArgb()),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
        )
        setContent {
            WillDesignTheme {
                WillDesignNavHost()
            }
        }
    }
}
