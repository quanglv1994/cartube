package com.cartube.app

import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.InputDevice
import android.view.MotionEvent
import android.view.View
import android.webkit.WebView

/** Converts the car host's gestures into touch events on the web view. */
class TouchBridge(private val target: () -> View?) {

    var area = Area(0, 0, 0, 0)

    private val handler = Handler(Looper.getMainLooper())
    private val drag = DragPlanner()
    private var downTime = 0L
    private val endDrag = Runnable { drag.end()?.let(::send) }

    fun click(x: Float, y: Float) {
        val point = area.toLocal(x, y) ?: return
        finishDrag()
        send(Step(Phase.DOWN, point.x, point.y))
        val pressedAt = downTime
        handler.postDelayed({ send(Step(Phase.UP, point.x, point.y), pressedAt) }, TAP_MS)
    }

    fun scroll(distanceX: Float, distanceY: Float) {
        handler.removeCallbacks(endDrag)
        drag.move(distanceX, distanceY, area.width, area.height).forEach(::send)
        // The host sends no "scroll finished" event, so lift the finger after a short pause.
        handler.postDelayed(endDrag, IDLE_MS)
    }

    /** Continues the drag at the fling speed and lifts, so the page keeps its own momentum. */
    fun fling(velocityX: Float, velocityY: Float) {
        handler.removeCallbacks(endDrag)
        for (frame in 1..FLING_FRAMES) {
            handler.postDelayed({
                val seconds = FRAME_MS / 1000f
                drag.move(-velocityX * seconds, -velocityY * seconds, area.width, area.height)
                    .forEach(::send)
            }, frame * FRAME_MS)
        }
        handler.postDelayed(endDrag, (FLING_FRAMES + 1) * FRAME_MS)
    }

    fun scale(factor: Float) {
        if (factor <= 0f || factor == 1f) return
        (target() as? WebView)?.zoomBy(factor.coerceIn(0.5f, 2f))
    }

    fun cancel() {
        handler.removeCallbacksAndMessages(null)
        drag.end()?.let(::send)
    }

    private fun finishDrag() {
        handler.removeCallbacksAndMessages(null)
        drag.end()?.let(::send)
    }

    private fun send(step: Step, startedAt: Long? = null) {
        val view = target() ?: return
        val now = SystemClock.uptimeMillis()
        if (step.phase == Phase.DOWN) downTime = now
        val action = when (step.phase) {
            Phase.DOWN -> MotionEvent.ACTION_DOWN
            Phase.MOVE -> MotionEvent.ACTION_MOVE
            Phase.UP -> MotionEvent.ACTION_UP
        }
        val event = MotionEvent.obtain(startedAt ?: downTime, now, action, step.x, step.y, 0)
        event.source = InputDevice.SOURCE_TOUCHSCREEN
        view.dispatchTouchEvent(event)
        event.recycle()
    }

    private companion object {
        const val TAP_MS = 60L
        const val IDLE_MS = 150L
        const val FRAME_MS = 12L
        const val FLING_FRAMES = 4
    }
}
