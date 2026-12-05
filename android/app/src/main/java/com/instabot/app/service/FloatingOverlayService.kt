package com.instabot.app.service

import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.IBinder
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.app.NotificationCompat
import com.instabot.app.MainActivity
import com.instabot.app.R
import com.instabot.app.data.model.DailyGoal
import com.instabot.app.data.repository.ReelsTrackerRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collect

class FloatingOverlayService : Service() {

    private lateinit var windowManager: WindowManager
    private var overlayView: LinearLayout? = null
    private var pillContainer: LinearLayout? = null
    private var pillText: TextView? = null
    private var expandedPanel: LinearLayout? = null
    private var remainingText: TextView? = null
    private var statusText: TextView? = null
    private var isExpanded = false
    private var isDraggable = true

    private lateinit var repository: ReelsTrackerRepository
    private val scope = CoroutineScope(Dispatchers.Main + Job())

    private var initialX = 0
    private var initialY = 0
    private var initialTouchX = 0f
    private var initialTouchY = 0f

    companion object {
        const val CHANNEL_ID = "instabot_overlay_channel"
        const val NOTIFICATION_ID = 2001
        const val ACTION_START = "ACTION_START"
        const val ACTION_STOP = "ACTION_STOP"
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        repository = ReelsTrackerRepository.getInstance(applicationContext)
        windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        createNotificationChannel()
        startForeground(NOTIFICATION_ID, buildForegroundNotification())
        if (!android.provider.Settings.canDrawOverlays(this)) {
            stopSelf()
            return
        }
        repository.overlayRunning.value = true
        createOverlayPill()
        observeData()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Floating Assistant",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Shows live Instagram Reels usage"
            }
            val nm = getSystemService(NotificationManager::class.java)
            nm.createNotificationChannel(channel)
        }
    }

    private fun buildForegroundNotification(): Notification {
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("Insta Bot Assistant Active")
            .setContentText("Monitoring intentional reel consumption")
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun createOverlayPill() {
        val dp2 = dpToPx(2)
        val dp8 = dpToPx(8)
        val dp12 = dpToPx(12)
        val dp16 = dpToPx(16)

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O)
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
            else
                @Suppress("DEPRECATION") WindowManager.LayoutParams.TYPE_PHONE,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            y = dpToPx(38) // Position near top below camera cutout
        }

        overlayView = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
        }

        // Pill shape styling inspired by Dynamic Island
        val pillBg = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dpToPx(24).toFloat()
            setColor(Color.parseColor("#121316"))
            setStroke(dp2, Color.parseColor("#373A40"))
        }

        pillContainer = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = pillBg
            setPadding(dp16, dp8, dp16, dp8)
            contentDescription = "Insta Bot Floating Assistant"
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_YES
        }

        pillText = TextView(this).apply {
            text = "0 / 50 reels"
            setTextColor(Color.parseColor("#F8F9FA"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
            typeface = android.graphics.Typeface.DEFAULT_BOLD
        }
        pillContainer?.addView(pillText)

        // Expanded Panel
        val expandedBg = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dpToPx(16).toFloat()
            setColor(Color.parseColor("#1E2024"))
            setStroke(dp2, Color.parseColor("#2DD4BF"))
        }

        expandedPanel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = expandedBg
            setPadding(dp16, dp12, dp16, dp12)
            visibility = View.GONE
            val lp = LinearLayout.LayoutParams(dpToPx(220), LinearLayout.LayoutParams.WRAP_CONTENT)
            lp.topMargin = dp8
            layoutParams = lp
        }

        statusText = TextView(this).apply {
            text = "● Tracking Active"
            setTextColor(Color.parseColor("#34D399"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
        }
        expandedPanel?.addView(statusText)

        remainingText = TextView(this).apply {
            text = "50 reels remaining today"
            setTextColor(Color.parseColor("#F8F9FA"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
            setPadding(0, dp8, 0, dp8)
        }
        expandedPanel?.addView(remainingText)

        val breakButton = TextView(this).apply {
            text = "Take a break"
            setTextColor(Color.parseColor("#121316"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            gravity = Gravity.CENTER
            val btnBg = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dpToPx(10).toFloat()
                setColor(Color.parseColor("#2DD4BF"))
            }
            background = btnBg
            setPadding(dp12, dp8, dp12, dp8)
            setOnClickListener {
                performGentleHaptic()
                val mainIntent = Intent(this@FloatingOverlayService, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                }
                startActivity(mainIntent)
                toggleExpansion(false)
            }
        }
        expandedPanel?.addView(breakButton)

        overlayView?.addView(pillContainer)
        overlayView?.addView(expandedPanel)

        // Drag and click handling
        pillContainer?.setOnTouchListener { _, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    initialX = params.x
                    initialY = params.y
                    initialTouchX = event.rawX
                    initialTouchY = event.rawY
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = (event.rawX - initialTouchX).toInt()
                    val dy = (event.rawY - initialTouchY).toInt()
                    params.x = initialX + dx
                    params.y = (initialY + dy).coerceAtLeast(dpToPx(24))
                    windowManager.updateViewLayout(overlayView, params)
                    true
                }
                MotionEvent.ACTION_UP -> {
                    val dx = Math.abs(event.rawX - initialTouchX)
                    val dy = Math.abs(event.rawY - initialTouchY)
                    if (dx < 10 && dy < 10) {
                        performGentleHaptic()
                        toggleExpansion(!isExpanded)
                    }
                    true
                }
                else -> false
            }
        }

        try {
            windowManager.addView(overlayView, params)
        } catch (e: Exception) {
            scope.launch { repository.logDiagnostic("OVERLAY_FAILED", e.javaClass.simpleName) }
            stopSelf()
        }
    }

    private fun toggleExpansion(expand: Boolean) {
        isExpanded = expand
        expandedPanel?.visibility = if (expand) View.VISIBLE else View.GONE
    }

    private fun observeData() {
        scope.launch {
            repository.isInstagramInForeground.collect { foreground ->
                overlayView?.visibility = if (foreground) View.VISIBLE else View.GONE
            }
        }
        scope.launch {
            repository.observeTodayGoal().collectLatest { goal ->
                updateUsageDisplay(goal)
            }
        }
    }

    private fun updateUsageDisplay(goal: DailyGoal?) {
        if (goal == null) {
            pillText?.text = "Tracking unavailable"
            statusText?.text = "○ Tracking Unavailable"
            statusText?.setTextColor(Color.parseColor("#9CA3AF"))
            return
        }

        if (!android.provider.Settings.canDrawOverlays(this)) { stopSelf(); return }
        val observed = goal.observedCount
        val limit = goal.committedLimit
        val ratio = if (limit > 0) observed.toFloat() / limit else 1.0f

        pillText?.text = "$observed / $limit reels"
        remainingText?.text = "${(limit - observed).coerceAtLeast(0)} reels remaining"

        // Warning color transitions
        val bgDrawable = pillContainer?.background as? GradientDrawable
        when {
            ratio >= 1.0f -> {
                bgDrawable?.setColor(Color.parseColor("#EF4444")) // Rose / Red cap reached
                statusText?.text = "● Daily Limit Reached"
                statusText?.setTextColor(Color.parseColor("#EF4444"))
            }
            ratio >= 0.9f -> {
                bgDrawable?.setColor(Color.parseColor("#F59E0B")) // Amber warning at 90%
                statusText?.text = "● 90% Limit Warning"
                statusText?.setTextColor(Color.parseColor("#F59E0B"))
            }
            ratio >= 0.8f -> {
                bgDrawable?.setColor(Color.parseColor("#D97706")) // Amber warning at 80%
                statusText?.text = "● 80% Limit Warning"
                statusText?.setTextColor(Color.parseColor("#D97706"))
            }
            else -> {
                bgDrawable?.setColor(Color.parseColor("#121316")) // Normal Charcoal
                statusText?.text = "● Tracking Active"
                statusText?.setTextColor(Color.parseColor("#34D399"))
            }
        }
        bgDrawable?.invalidateSelf()
    }

    private fun performGentleHaptic() {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val vibratorManager = getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                vibratorManager?.defaultVibrator?.vibrate(VibrationEffect.createPredefined(VibrationEffect.EFFECT_CLICK))
            } else {
                @Suppress("DEPRECATION")
                val vibrator = getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
                vibrator?.vibrate(30L)
            }
        } catch (e: Exception) {
            // Ignore if vibration disallowed
        }
    }

    private fun dpToPx(dp: Int): Int {
        return (dp * resources.displayMetrics.density).toInt()
    }

    override fun onDestroy() {
        super.onDestroy()
        repository.overlayRunning.value = false
        scope.cancel()
        if (overlayView != null) {
            try {
                windowManager.removeView(overlayView)
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }
}
