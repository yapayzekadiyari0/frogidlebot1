package com.frogidle.bot

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.Path
import android.os.Handler
import android.os.Looper
import android.view.accessibility.AccessibilityEvent

class BotAccessibilityService : AccessibilityService() {

    companion object {
        @Volatile
        var instance: BotAccessibilityService? = null

        @Volatile
        var isRunning: Boolean = false
    }

    private val handler = Handler(Looper.getMainLooper())
    private var tickCount = 0

    private val hotBonusRatio = 0.84f to 0.67f
    private val modalCloseTopRightRatio = 0.91f to 0.365f
    private val bottomLeftActionRatio = 0.25f to 0.945f
    private val bottomMidLeftActionRatio = 0.43f to 0.945f
    private val bottomMidRightActionRatio = 0.61f to 0.945f
    private val bottomRightActionRatio = 0.82f to 0.945f
    private val upgradePopupConfirmRatio = 0.50f to 0.58f

    private val stationAndTableTargets = listOf(
        0.14f to 0.43f,
        0.34f to 0.36f,
        0.47f to 0.59f,
        0.52f to 0.42f,
        0.74f to 0.43f
    )

    private val botRunnable = object : Runnable {
        override fun run() {
            if (!isRunning) return

            tickCount++
            val frame = ScreenCaptureService.instance?.captureFrame()

            if (frame != null) {
                executeSmartStep(frame)
                frame.recycle()
            } else {
                executeFallbackStep()
            }

            if (isRunning) {
                handler.postDelayed(this, 1200L)
            }
        }
    }

    private fun executeSmartStep(frame: Bitmap) {
        val w = frame.width
        val h = frame.height

        if (hasHighSaturationCluster(frame, (w * 0.76f).toInt(), (h * 0.60f).toInt(), (w * 0.94f).toInt(), (h * 0.75f).toInt())) {
            tapRatio(hotBonusRatio.first, hotBonusRatio.second)
            return
        }

        if (tickCount % 3 == 0) {
            tapRatio(upgradePopupConfirmRatio.first, upgradePopupConfirmRatio.second)
        }

        when (tickCount % 6) {
            1 -> tapRatio(bottomMidRightActionRatio.first, bottomMidRightActionRatio.second)
            2 -> tapRatio(bottomMidLeftActionRatio.first, bottomMidLeftActionRatio.second)
            3 -> tapRatio(bottomRightActionRatio.first, bottomRightActionRatio.second)
            4 -> tapRatio(bottomLeftActionRatio.first, bottomLeftActionRatio.second)
            5 -> {
                val target = stationAndTableTargets[(tickCount / 6) % stationAndTableTargets.size]
                tapRatio(target.first, target.second)
            }
            0 -> {
                if (tickCount % 12 == 0) {
                    tapRatio(modalCloseTopRightRatio.first, modalCloseTopRightRatio.second)
                }
            }
        }
    }

    private fun executeFallbackStep() {
        when (tickCount % 5) {
            0 -> tapRatio(hotBonusRatio.first, hotBonusRatio.second)
            1 -> tapRatio(bottomMidRightActionRatio.first, bottomMidRightActionRatio.second)
            2 -> tapRatio(bottomMidLeftActionRatio.first, bottomMidLeftActionRatio.second)
            3 -> tapRatio(bottomRightActionRatio.first, bottomRightActionRatio.second)
            else -> {
                val target = stationAndTableTargets[tickCount % stationAndTableTargets.size]
                tapRatio(target.first, target.second)
            }
        }
    }

    private fun hasHighSaturationCluster(
        bitmap: Bitmap,
        startX: Int,
        startY: Int,
        endX: Int,
        endY: Int
    ): Boolean {
        val sx = startX.coerceIn(0, bitmap.width - 1)
        val sy = startY.coerceIn(0, bitmap.height - 1)
        val ex = endX.coerceIn(sx + 1, bitmap.width)
        val ey = endY.coerceIn(sy + 1, bitmap.height)

        var brightHits = 0
        val hsv = FloatArray(3)
        var x = sx
        while (x < ex) {
            var y = sy
            while (y < ey) {
                val px = bitmap.getPixel(x, y)
                Color.colorToHSV(px, hsv)
                if (hsv[1] > 0.65f && hsv[2] > 0.75f) {
                    brightHits++
                    if (brightHits >= 12) return true
                }
                y += 8
            }
            x += 8
        }
        return false
    }

    fun tapRatio(rx: Float, ry: Float, durationMs: Long = 55L) {
        val metrics = resources.displayMetrics
        val x = (metrics.widthPixels * rx).coerceIn(1f, metrics.widthPixels - 2f)
        val y = (metrics.heightPixels * ry).coerceIn(1f, metrics.heightPixels - 2f)
        tap(x, y, durationMs)
    }

    fun tap(x: Float, y: Float, durationMs: Long = 55L) {
        val path = Path().apply { moveTo(x, y) }
        val gesture = GestureDescription.Builder()
            .addStroke(GestureDescription.StrokeDescription(path, 0L, durationMs))
            .build()
        dispatchGesture(gesture, null, null)
    }

    fun startBot() {
        if (isRunning) return
        isRunning = true
        handler.removeCallbacks(botRunnable)
        handler.post(botRunnable)
        FloatingControlService.instance?.updateState(true)
    }

    fun stopBot() {
        isRunning = false
        handler.removeCallbacks(botRunnable)
        FloatingControlService.instance?.updateState(false)
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
    }

    override fun onInterrupt() {
        stopBot()
    }

    override fun onDestroy() {
        stopBot()
        if (instance == this) instance = null
        super.onDestroy()
    }
}
