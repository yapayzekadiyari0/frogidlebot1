package com.frogidle.bot

import android.app.Service
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.os.Build
import android.os.IBinder
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.LinearLayout

class FloatingControlService : Service() {

    companion object {
        @Volatile
        var instance: FloatingControlService? = null
    }

    private var windowManager: WindowManager? = null
    private var floatingView: View? = null
    private var toggleButton: Button? = null

    override fun onCreate() {
        super.onCreate()
        instance = this
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        showFloatingBubble()
    }

    private fun showFloatingBubble() {
        val layoutType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            layoutType,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = 40
            y = 320
        }

        val container = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setBackgroundColor(Color.parseColor("#CC1B1F24"))
            setPadding(12, 8, 12, 8)
        }

        val btnToggle = Button(this).apply {
            text = if (BotAccessibilityService.isRunning) "DURDUR" else "BAŞLAT"
            textSize = 11f
            setOnClickListener {
                if (BotAccessibilityService.isRunning) {
                    BotAccessibilityService.instance?.stopBot()
                } else {
                    BotAccessibilityService.instance?.startBot()
                }
                updateState(BotAccessibilityService.isRunning)
            }
        }

        val btnClose = Button(this).apply {
            text = "X"
            textSize = 11f
            setOnClickListener {
                BotAccessibilityService.instance?.stopBot()
                stopSelf()
            }
        }

        var initialX = 0
        var initialY = 0
        var initialTouchX = 0f
        var initialTouchY = 0f

        container.setOnTouchListener { _, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    initialX = params.x
                    initialY = params.y
                    initialTouchX = event.rawX
                    initialTouchY = event.rawY
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    params.x = initialX + (event.rawX - initialTouchX).toInt()
                    params.y = initialY + (event.rawY - initialTouchY).toInt()
                    windowManager?.updateViewLayout(container, params)
                    true
                }
                else -> false
            }
        }

        container.addView(btnToggle)
        container.addView(btnClose)

        toggleButton = btnToggle
        floatingView = container
        windowManager?.addView(container, params)
    }

    fun updateState(running: Boolean) {
        toggleButton?.post {
            toggleButton?.text = if (running) "DURDUR" else "BAŞLAT"
        }
    }

    override fun onDestroy() {
        floatingView?.let {
            try {
                windowManager?.removeView(it)
            } catch (_: Exception) {
            }
        }
        floatingView = null
        toggleButton = null
        if (instance == this) instance = null
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
