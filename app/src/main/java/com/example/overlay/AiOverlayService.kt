package com.example.overlay

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.util.Log
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.actions.PhoneActionManager
import com.example.data.model.ActionType
import com.example.data.model.PhoneAction
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.UUID
import kotlin.math.abs

private const val TAG = "AiOverlayService"
private const val CHANNEL_ID = "rahul_ai_overlay_channel"
private const val NOTIFICATION_ID = 2050
const val ACTION_STOP_OVERLAY = "com.example.overlay.ACTION_STOP_OVERLAY"
const val EXTRA_OPEN_VOICE_CALL = "extra_open_voice_call"

/**
 * Floating Display Overview / Quick-Shortcut Overlay bubble for RAHUL AI (2050 mode).
 * Can be dragged freely over any app, tapped to expand quick controls (Voice Call,
 * Flashlight, Camera, YouTube, Open App), or turned off right from the panel/notification.
 */
class AiOverlayService : Service() {

    private var windowManager: WindowManager? = null
    private var rootContainer: LinearLayout? = null
    private var panelView: LinearLayout? = null
    private var layoutParams: WindowManager.LayoutParams? = null
    private lateinit var phoneActionManager: PhoneActionManager
    private var isTorchOn = false
    private var isExpanded = false

    companion object {
        private val _isRunning = MutableStateFlow(false)
        val isRunning: StateFlow<Boolean> = _isRunning.asStateFlow()

        fun start(context: Context) {
            if (!Settings.canDrawOverlays(context)) {
                Toast.makeText(
                    context,
                    "Please allow Display Over Other Apps permission first.",
                    Toast.LENGTH_SHORT
                ).show()
                return
            }
            val intent = Intent(context, AiOverlayService::class.java)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, AiOverlayService::class.java))
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        phoneActionManager = PhoneActionManager(this)
        createNotificationChannel()

        val notification = buildNotification()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }

        if (!Settings.canDrawOverlays(this)) {
            Log.w(TAG, "Overlay permission missing; stopping service.")
            stopSelf()
            return
        }

        setupOverlayWindow()
        _isRunning.value = true
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP_OVERLAY) {
            stopSelf()
            return START_NOT_STICKY
        }
        return START_STICKY
    }

    private fun setupOverlayWindow() {
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager

        val overlayType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            overlayType,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = dp(16)
            y = dp(180)
        }
        layoutParams = params

        val container = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }

        // Draggable Floating 2050 Cosmic Orb Bubble
        val bubble = TextView(this).apply {
            text = "✦"
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 22f)
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            contentDescription = "RAHUL AI Floating Shortcut"
            val size = dp(56)
            layoutParams = LinearLayout.LayoutParams(size, size)
            background = GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                intArrayOf(
                    Color.parseColor("#FF4D8D"),
                    Color.parseColor("#A855F7"),
                    Color.parseColor("#3B82F6")
                )
            ).apply {
                shape = GradientDrawable.OVAL
                setStroke(dp(2), Color.parseColor("#FFE4EC"))
            }
            elevation = dp(10).toFloat()
        }

        // Expandable 2050 Compact Shortcut Panel
        val panel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            visibility = View.GONE
            setPadding(dp(12), dp(10), dp(12), dp(10))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                marginStart = dp(8)
            }
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#EE140826"))
                cornerRadius = dp(18).toFloat()
                setStroke(dp(1), Color.parseColor("#AAFF4D8D"))
            }
            elevation = dp(10).toFloat()

            // Header
            addView(TextView(this@AiOverlayService).apply {
                text = "RAHUL AI • 2050"
                setTextColor(Color.parseColor("#FFD6E7"))
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
                typeface = Typeface.DEFAULT_BOLD
                setPadding(dp(4), 0, dp(4), dp(6))
            })

            // Shortcut buttons
            addView(createPanelButton("🎙 Voice Talk", "#FF2E7E") {
                openApp(startVoiceCall = true)
                collapsePanel()
            })
            addView(createPanelButton("🔦 Flashlight", "#2B1445") {
                isTorchOn = !isTorchOn
                val type = if (isTorchOn) ActionType.FLASHLIGHT_ON else ActionType.FLASHLIGHT_OFF
                phoneActionManager.executeAction(
                    PhoneAction(UUID.randomUUID().toString(), type, "Flashlight", "Toggle torch")
                )
            })
            addView(createPanelButton("📷 Camera", "#2B1445") {
                phoneActionManager.executeAction(
                    PhoneAction(UUID.randomUUID().toString(), ActionType.OPEN_CAMERA, "Camera", "Open camera")
                )
                collapsePanel()
            })
            addView(createPanelButton("▶ YouTube", "#2B1445") {
                phoneActionManager.executeAction(
                    PhoneAction(
                        UUID.randomUUID().toString(),
                        ActionType.OPEN_YOUTUBE,
                        "YouTube",
                        "Open YouTube",
                        intentUri = "https://www.youtube.com",
                        packageName = "com.google.android.youtube"
                    )
                )
                collapsePanel()
            })
            addView(createPanelButton("⚡ Open RAHUL AI", "#2B1445") {
                openApp(startVoiceCall = false)
                collapsePanel()
            })
            addView(createPanelButton("✕ Turn Off Overlay", "#4A1525") {
                stopSelf()
            })
        }

        // Smooth drag + click detection
        var initialX = 0
        var initialY = 0
        var initialTouchX = 0f
        var initialTouchY = 0f
        var isDragging = false

        bubble.setOnTouchListener { _, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    initialX = params.x
                    initialY = params.y
                    initialTouchX = event.rawX
                    initialTouchY = event.rawY
                    isDragging = false
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = (event.rawX - initialTouchX).toInt()
                    val dy = (event.rawY - initialTouchY).toInt()
                    if (abs(dx) > dp(6) || abs(dy) > dp(6)) {
                        isDragging = true
                        params.x = (initialX + dx).coerceAtLeast(0)
                        params.y = (initialY + dy).coerceAtLeast(0)
                        runCatching { windowManager?.updateViewLayout(container, params) }
                    }
                    true
                }
                MotionEvent.ACTION_UP -> {
                    if (!isDragging) {
                        togglePanel()
                    }
                    true
                }
                else -> false
            }
        }

        container.addView(bubble)
        container.addView(panel)

        rootContainer = container
        panelView = panel

        try {
            windowManager?.addView(container, params)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to attach overlay window", e)
            stopSelf()
        }
    }

    private fun createPanelButton(label: String, bgHex: String, onClick: () -> Unit): TextView {
        return TextView(this).apply {
            text = label
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
            setPadding(dp(12), dp(8), dp(12), dp(8))
            minHeight = dp(40)
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                bottomMargin = dp(5)
            }
            background = GradientDrawable().apply {
                setColor(Color.parseColor(bgHex))
                cornerRadius = dp(12).toFloat()
            }
            setOnClickListener { onClick() }
        }
    }

    private fun togglePanel() {
        isExpanded = !isExpanded
        panelView?.visibility = if (isExpanded) View.VISIBLE else View.GONE
    }

    private fun collapsePanel() {
        isExpanded = false
        panelView?.visibility = View.GONE
    }

    private fun openApp(startVoiceCall: Boolean) {
        val intent = Intent(this, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            putExtra(EXTRA_OPEN_VOICE_CALL, startVoiceCall)
        }
        startActivity(intent)
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "RAHUL AI Display Overlay",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Keeps the RAHUL AI floating quick-shortcut active"
            }
            val nm = getSystemService(NotificationManager::class.java)
            nm?.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(): Notification {
        val openPending = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val stopPending = PendingIntent.getService(
            this,
            1,
            Intent(this, AiOverlayService::class.java).apply { action = ACTION_STOP_OVERLAY },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_btn_speak_now)
            .setContentTitle("RAHUL AI Overlay Active")
            .setContentText("Tap bubble for 2050 voice & phone shortcuts")
            .setContentIntent(openPending)
            .setOngoing(true)
            .addAction(android.R.drawable.ic_menu_close_clear_cancel, "Turn Off", stopPending)
            .build()
    }

    private fun dp(value: Int): Int {
        return TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            value.toFloat(),
            resources.displayMetrics
        ).toInt()
    }

    override fun onDestroy() {
        super.onDestroy()
        _isRunning.value = false
        rootContainer?.let { view ->
            runCatching { windowManager?.removeView(view) }
        }
        rootContainer = null
        panelView = null
    }
}
