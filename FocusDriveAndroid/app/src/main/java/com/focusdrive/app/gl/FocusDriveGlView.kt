package com.focusdrive.app.gl

import android.annotation.SuppressLint
import android.content.Context
import android.opengl.GLSurfaceView
import android.view.MotionEvent

@SuppressLint("ViewConstructor")
class FocusDriveGlView(
    context: Context,
    val renderer: FocusDriveRenderer
) : GLSurfaceView(context) {

    private var lastPointerX: Float? = null

    init {
        setEGLContextClientVersion(2)
        preserveEGLContextOnPause = true
        setRenderer(renderer)
        renderMode = RENDERMODE_CONTINUOUSLY
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                lastPointerX = event.x
                return true
            }
            MotionEvent.ACTION_MOVE -> {
                val prev = lastPointerX
                if (prev != null && width > 0) {
                    val deltaNorm = (event.x - prev) / width.toFloat()
                    renderer.addDragDeltaNorm(deltaNorm)
                }
                lastPointerX = event.x
                return true
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                lastPointerX = null
                return true
            }
        }
        return super.onTouchEvent(event)
    }
}
