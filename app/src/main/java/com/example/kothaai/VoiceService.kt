package com.example.kothaai

import android.annotation.SuppressLint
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
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.provider.Settings
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.WindowManager
import android.widget.TextView
import android.widget.Toast
import kotlin.math.abs

/** ভাসমান বাবল: ট্যাপ = শোনো, টেনে সরাও, চেপে ধরলে অ্যাপ খোলে */
class VoiceService : Service() {

    companion object {
        var instance: VoiceService? = null
            private set
        private const val ACTION_STOP = "com.example.kothaai.STOP"
        private const val CHANNEL = "kotha_voice"
    }

    private lateinit var voice: VoiceEngine
    private lateinit var commands: Commands
    private var bubble: TextView? = null
    private val main = Handler(Looper.getMainLooper())

    private val windowManager get() = getSystemService(Context.WINDOW_SERVICE) as WindowManager

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        try {
            startInForeground()
        } catch (e: Exception) {
            Toast.makeText(this, "আগে মাইক্রোফোনের অনুমতি দাও", Toast.LENGTH_LONG).show()
            stopSelf()
            return
        }
        instance = this
        voice = VoiceEngine(this)
        commands = Commands(this)
        if (Settings.canDrawOverlays(this)) addBubble()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) stopSelf()
        return START_NOT_STICKY
    }

    private fun startInForeground() {
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL, "কথা AI", NotificationManager.IMPORTANCE_LOW)
        )
        val open = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE
        )
        val stop = PendingIntent.getService(
            this, 1, Intent(this, VoiceService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_IMMUTABLE
        )
        val notification = Notification.Builder(this, CHANNEL)
            .setSmallIcon(android.R.drawable.ic_btn_speak_now)
            .setContentTitle("কথা AI চালু আছে")
            .setContentText("বাবলে ট্যাপ করে কথা বলো")
            .setContentIntent(open)
            .addAction(Notification.Action.Builder(null, "বন্ধ করো", stop).build())
            .build()
        if (Build.VERSION.SDK_INT >= 30) {
            startForeground(1, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE)
        } else {
            startForeground(1, notification)
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun addBubble() {
        val density = resources.displayMetrics.density
        val size = (64 * density).toInt()
        val view = TextView(this).apply {
            text = Emotion.NORMAL.emoji
            textSize = 30f
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.rgb(255, 224, 240))
                setStroke((3 * density).toInt(), Color.rgb(233, 30, 140))
            }
            contentDescription = "কথা AI বাবল"
        }
        val params = WindowManager.LayoutParams(
            size, size,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = 0
            y = (200 * density).toInt()
        }

        val slop = ViewConfiguration.get(this).scaledTouchSlop
        var startX = 0
        var startY = 0
        var downX = 0f
        var downY = 0f
        var moved = false
        var longPressed = false
        val longPress = Runnable {
            longPressed = true
            startActivity(
                Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        }
        view.setOnTouchListener { _, e ->
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    startX = params.x
                    startY = params.y
                    downX = e.rawX
                    downY = e.rawY
                    moved = false
                    longPressed = false
                    main.postDelayed(longPress, 600)
                }
                MotionEvent.ACTION_MOVE -> {
                    if (abs(e.rawX - downX) > slop || abs(e.rawY - downY) > slop) {
                        moved = true
                        main.removeCallbacks(longPress)
                    }
                    if (moved) {
                        params.x = startX + (e.rawX - downX).toInt()
                        params.y = startY + (e.rawY - downY).toInt()
                        windowManager.updateViewLayout(view, params)
                    }
                }
                MotionEvent.ACTION_UP -> {
                    main.removeCallbacks(longPress)
                    if (!moved && !longPressed) listen()
                }
                MotionEvent.ACTION_CANCEL -> main.removeCallbacks(longPress)
            }
            true
        }
        windowManager.addView(view, params)
        bubble = view
    }

    fun setBubbleVisible(visible: Boolean) {
        bubble?.visibility = if (visible) View.VISIBLE else View.GONE
    }

    private fun listen() {
        voice.listen(
            onStart = { bubble?.text = "👂" },
            onResult = { heard ->
                bubble?.text = "🤔"
                commands.handle(heard) { show(it) }
            },
            onFail = { show(Reply(it, Emotion.SAD)) }
        )
    }

    private fun show(reply: Reply) {
        if (instance !== this) return
        bubble?.text = reply.emotion.emoji
        Toast.makeText(this, reply.text, Toast.LENGTH_LONG).show()
        voice.speak(reply)
    }

    override fun onDestroy() {
        if (instance === this) {
            bubble?.let { windowManager.removeView(it) }
            bubble = null
            voice.shutdown()
            instance = null
        }
        super.onDestroy()
    }
}
