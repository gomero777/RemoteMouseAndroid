package com.example.remotemouse

import android.view.MotionEvent
import android.view.View
import kotlin.math.abs
import kotlin.math.hypot

/**
 * Обрабатывает жесты тачпада:
 *  - 1 палец: движение -> курсор, короткий тап -> левый клик
 *  - 2 пальца, двигаются вместе по вертикали -> скролл (как колёсико мыши)
 *  - 2 пальца, расстояние между ними меняется -> зум (Ctrl+колёсико)
 */
class TouchpadGestures(
    private val getClient: () -> NetworkClient?,
    private val sensitivity: Float = 1.8f
) : View.OnTouchListener {

    private var lastX = 0f
    private var lastY = 0f
    private var moved = false

    private var twoFingerLastDistance: Float? = null
    private var twoFingerLastY: Float? = null

    private fun distance(event: MotionEvent): Float {
        val dx = event.getX(0) - event.getX(1)
        val dy = event.getY(0) - event.getY(1)
        return hypot(dx, dy)
    }

    private fun averageY(event: MotionEvent): Float {
        return (event.getY(0) + event.getY(1)) / 2f
    }

    override fun onTouch(v: View, event: MotionEvent): Boolean {
        val client = getClient()

        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                lastX = event.x
                lastY = event.y
                moved = false
            }

            MotionEvent.ACTION_POINTER_DOWN -> {
                if (event.pointerCount == 2) {
                    twoFingerLastDistance = distance(event)
                    twoFingerLastY = averageY(event)
                    moved = true // второй палец - точно не одиночный тап
                }
            }

            MotionEvent.ACTION_MOVE -> {
                if (event.pointerCount >= 2) {
                    val dist = distance(event)
                    val avgY = averageY(event)
                    val prevDist = twoFingerLastDistance
                    val prevY = twoFingerLastY

                    if (prevDist != null && prevY != null) {
                        val distDelta = dist - prevDist
                        if (abs(distDelta) > 6f) {
                            // Жест "щипок" -> зум
                            val zoomAmount = (distDelta / 25f).toInt().coerceIn(-3, 3)
                            if (zoomAmount != 0) client?.zoom(zoomAmount)
                        } else {
                            val dyDelta = avgY - prevY
                            if (abs(dyDelta) > 4f) {
                                client?.scroll((-dyDelta / 6f).toInt())
                            }
                        }
                    }
                    twoFingerLastDistance = dist
                    twoFingerLastY = avgY
                } else {
                    val dx = (event.x - lastX) * sensitivity
                    val dy = (event.y - lastY) * sensitivity
                    if (dx != 0f || dy != 0f) {
                        client?.move(dx, dy)
                        moved = true
                    }
                }
                lastX = event.x
                lastY = event.y
            }

            MotionEvent.ACTION_POINTER_UP -> {
                twoFingerLastDistance = null
                twoFingerLastY = null
            }

            MotionEvent.ACTION_UP -> {
                if (!moved) client?.clickLeft()
                twoFingerLastDistance = null
                twoFingerLastY = null
            }
        }
        return true
    }
}
