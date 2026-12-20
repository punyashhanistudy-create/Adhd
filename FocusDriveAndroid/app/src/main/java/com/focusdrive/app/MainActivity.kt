package com.focusdrive.app

import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import com.focusdrive.app.gl.FocusDriveGlView
import com.focusdrive.app.ui.FocusDriveApp
import com.focusdrive.app.ui.FocusDriveTheme

class MainActivity : ComponentActivity() {
    private val viewModel: FocusDriveViewModel by viewModels()
    private var glView: FocusDriveGlView? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        val createdGlView = FocusDriveGlView(this, viewModel.renderer)
        glView = createdGlView

        setContent {
            FocusDriveTheme {
                FocusDriveApp(
                    glView = createdGlView,
                    viewModel = viewModel
                )
            }
        }
    }

    override fun onPause() {
        viewModel.onAppPause()
        glView?.onPause()
        super.onPause()
    }

    override fun onResume() {
        super.onResume()
        glView?.onResume()
        viewModel.onAppResume()
    }
}
