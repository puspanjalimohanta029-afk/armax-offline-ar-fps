package com.promyth74.armax

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.promyth74.armax.render.ArCapabilityDetector
import com.promyth74.armax.ui.ArmaxLobbyRoot
import com.promyth74.armax.ui.theme.ArmaxTheme

/**
 * Armax — Made by promyth 74.
 * Locked strictly to sensorLandscape with immersive sticky fullscreen.
 */
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        hideSystemBars()

        val renderBackend = ArCapabilityDetector.selectBackend(
            context = this,
            userPrefersAutoArCore = true,
        )

        setContent {
            ArmaxTheme {
                ArmaxLobbyRoot(renderBackend = renderBackend)
            }
        }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) hideSystemBars()
    }

    private fun hideSystemBars() {
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        controller.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller.hide(WindowInsetsCompat.Type.systemBars())
    }
}
