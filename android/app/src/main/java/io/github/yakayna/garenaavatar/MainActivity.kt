package io.github.yakayna.garenaavatar

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import io.github.yakayna.garenaavatar.ui.AvatarApp
import io.github.yakayna.garenaavatar.ui.AvatarTheme

class MainActivity : ComponentActivity() {
    private val viewModel: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent {
            val isDark = viewModel.isDark
            val view = LocalView.current
            SideEffect {
                val controller = WindowCompat.getInsetsController(window, view)
                // Both light cobalt and dark burgundy headers are rich dark tones.
                controller.isAppearanceLightStatusBars = false
                controller.isAppearanceLightNavigationBars = !isDark
            }
            AvatarTheme(isDark = isDark) {
                AvatarApp(viewModel)
            }
        }
    }
}
