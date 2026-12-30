package com.focusdrive.app

import android.os.Bundle
import android.view.KeyEvent
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import com.focusdrive.app.game.ScreenId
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

    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean {
        val screen = viewModel.uiState.value.screen
        when (keyCode) {
            KeyEvent.KEYCODE_M -> {
                if (event.repeatCount == 0) {
                    viewModel.toggleMute()
                    return true
                }
            }
            KeyEvent.KEYCODE_P, KeyEvent.KEYCODE_ESCAPE -> {
                if (screen == ScreenId.PLAYING && event.repeatCount == 0) {
                    viewModel.togglePause()
                    return true
                }
            }
            KeyEvent.KEYCODE_SPACE, KeyEvent.KEYCODE_ENTER -> {
                if (screen == ScreenId.WELCOME && event.repeatCount == 0) {
                    viewModel.startSession()
                    return true
                }
                if (screen == ScreenId.PLAYING && event.repeatCount == 0) {
                    viewModel.renderer.handleTapPrompt()
                    return true
                }
            }
            KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_A -> {
                if (screen == ScreenId.PLAYING) {
                    if (event.repeatCount == 0) viewModel.renderer.setSteerHold(-1)
                    return true
                }
            }
            KeyEvent.KEYCODE_DPAD_RIGHT, KeyEvent.KEYCODE_D -> {
                if (screen == ScreenId.PLAYING) {
                    if (event.repeatCount == 0) viewModel.renderer.setSteerHold(1)
                    return true
                }
            }
            KeyEvent.KEYCODE_DPAD_DOWN, KeyEvent.KEYCODE_S -> {
                if (screen == ScreenId.PLAYING && event.repeatCount == 0) {
                    viewModel.renderer.steer(0)
                    return true
                }
            }
        }
        return super.onKeyDown(keyCode, event)
    }

    override fun onKeyUp(keyCode: Int, event: KeyEvent): Boolean {
        if (viewModel.uiState.value.screen == ScreenId.PLAYING) {
            when (keyCode) {
                KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_A,
                KeyEvent.KEYCODE_DPAD_RIGHT, KeyEvent.KEYCODE_D -> {
                    viewModel.renderer.setSteerHold(0)
                    return true
                }
            }
        }
        return super.onKeyUp(keyCode, event)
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
