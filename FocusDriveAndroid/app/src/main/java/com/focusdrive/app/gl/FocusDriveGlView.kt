package com.focusdrive.app.gl

import android.annotation.SuppressLint
import android.content.Context
import android.opengl.GLSurfaceView
import android.view.MotionEvent
import android.view.ViewConfiguration
import kotlin.math.hypot

@SuppressLint("ViewConstructor")
class FocusDriveGlView(
    context: Context,
    val renderer: FocusDriveRenderer
) : GLSurfaceView(context) {

    private var lastPointerX: Float? = null
    private var downX: Float = 0f
    private var downY: Float = 0f
    private var movedPastSlop: Boolean = false
    private val touchSlop: Float = ViewConfiguration.get(context).scaledTouchSlop.toFloat()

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
                downX = event.x
                downY = event.y
                movedPastSlop = false
                return true
            }
            MotionEvent.ACTION_MOVE -> {
                if (!movedPastSlop && hypot(event.x - downX, event.y - downY) > touchSlop) {
                    movedPastSlop = true
                }
                val prev = lastPointerX
                if (prev != null && width > 0) {
                    val deltaNorm = (event.x - prev) / width.toFloat()
                    renderer.addDragDeltaNorm(deltaNorm)
                }
                lastPointerX = event.x
                return true
            }
            MotionEvent.ACTION_UP -> {
                if (!movedPastSlop) {
                    renderer.handlePrematureTap()
                }
                lastPointerX = null
                return true
            }
            MotionEvent.ACTION_CANCEL -> {
                lastPointerX = null
                return true
            }
        }
        return super.onTouchEvent(event)
    }
}
