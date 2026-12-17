package com.example.kothaai

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.provider.Settings
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.app.NotificationCompat
import kotlin.math.abs

class VoiceService : Service() {

    companion object {
        const val ACTION_START = "com.example.kothaai.action.START"
        const val ACTION_STOP = "com.example.kothaai.action.STOP"
        const val ACTION_LISTEN_ONCE = "com.example.kothaai.action.LISTEN_ONCE"
        const val ACTION_PROCESS_TEXT = "com.example.kothaai.action.PROCESS_TEXT"
        const val EXTRA_TEXT = "extra_text"
        private const val NOTIF_ID = 1042

        @Volatile
        var isRunning = false
            private set
    }

    private val mainHandler = Handler(Looper.getMainLooper())
    private var windowManager: WindowManager? = null
    private var bubbleView: View? = null
    private var bubbleEmojiView: TextView? = null
    private var bubbleTitleView: TextView? = null
    private var bubbleLayoutParams: WindowManager.LayoutParams? = null
    private var voiceEngine: VoiceEngine? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        isRunning = true
        createNotificationChannel()
        startForeground(NOTIF_ID, buildNotification("বাংলায় কথা বলুন বা বাবলে ট্যাপ করুন"))

        voiceEngine = VoiceEngine(
            context = this,
            onTranscriptReceived = { transcript ->
                handleUserInput(transcript)
            },
            onListeningStateChanged = { listening ->
                updateBubbleVisual(listening = listening, sleeping = false)
            },
            onStatusUpdate = { status ->
                updateNotification(status)
            },
            onSpeechCompleted = { utteranceId ->
                if (utteranceId == "farewell_exit") {
                    stopSelf()
                }
            }
        )

        showFloatingBubble()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_LISTEN_ONCE -> {
                voiceEngine?.startListening()
            }
            ACTION_PROCESS_TEXT -> {
                val query = intent.getStringExtra(EXTRA_TEXT).orEmpty()
                if (query.isNotBlank()) {
                    handleUserInput(query)
                }
            }
        }
        return START_STICKY
    }

    private fun handleUserInput(rawText: String) {
        Prefs.saveChatEntry(
            this,
            ChatEntry("user", rawText, "USER", System.currentTimeMillis())
        )

        when (val result = Commands.parse(rawText)) {
            is CommandResult.DismissAssistant -> {
                Prefs.saveChatEntry(
                    this,
                    ChatEntry("ai", result.reply, EmotionTone.FAREWELL.name, System.currentTimeMillis())
                )
                updateBubbleVisual(listening = false, sleeping = true)
                voiceEngine?.speak(result.reply, EmotionTone.FAREWELL, "farewell_exit")
            }

            is CommandResult.PerformGlobalAction -> {
                val service = KothaAccessibilityService.instance
                val finalReply = if (service != null) {
                    service.executeGlobalNavigation(result.action)
                    result.reply
                } else {
                    "এই কাজটি করতে ফোনের Accessibility Settings থেকে কথা AI সার্ভিসটি চালু করে দিন।"
                }
                Prefs.saveChatEntry(
                    this,
                    ChatEntry("ai", finalReply, EmotionTone.NORMAL.name, System.currentTimeMillis())
                )
                voiceEngine?.speak(finalReply, EmotionTone.NORMAL)
            }

            is CommandResult.OpenApp -> {
                val launch = AppLauncher.openAppByQuery(this, result.query)
                val finalReply = if (launch.success) {
                    "আমি ${launch.appName} অ্যাপে এসে পড়েছি, এখন কী করবো?"
                } else {
                    "দুঃখিত, ফোনে \"${result.query}\" অ্যাপটি খুঁজে পাওয়া যায়নি।"
                }
                val tone = if (launch.success) EmotionTone.HAPPY else EmotionTone.SAD
                Prefs.saveChatEntry(
                    this,
                    ChatEntry("ai", finalReply, tone.name, System.currentTimeMillis())
                )
                voiceEngine?.speak(finalReply, tone)
            }

            is CommandResult.SpeakOnly -> {
                Prefs.saveChatEntry(
                    this,
                    ChatEntry("ai", result.reply, result.tone.name, System.currentTimeMillis())
                )
                voiceEngine?.speak(result.reply, result.tone)
            }
        }
    }

    private fun showFloatingBubble() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && !Settings.canDrawOverlays(this)) {
            return
        }
        if (bubbleView != null) return

        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        val (savedX, savedY) = Prefs.getBubblePosition(this)

        val layoutType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

        val sizePx = dpToPx(66)
        val params = WindowManager.LayoutParams(
            sizePx,
            sizePx,
            layoutType,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = savedX
            y = savedY
        }

        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            background = GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                intArrayOf(Color.parseColor("#2DD4BF"), Color.parseColor("#0284C7"))
            ).apply {
                shape = GradientDrawable.OVAL
                setStroke(dpToPx(2), Color.parseColor("#CCFFFFFF"))
            }
            elevation = dpToPx(8).toFloat()
        }

        val emojiTv = TextView(this).apply {
            text = "🎙️"
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 20f)
            gravity = Gravity.CENTER
        }

        val titleTv = TextView(this).apply {
            text = "কথা AI"
            setTextColor(Color.parseColor("#041318"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 10f)
            gravity = Gravity.CENTER
        }

        container.addView(emojiTv)
        container.addView(titleTv)

        var initialX = 0
        var initialY = 0
        var initialTouchX = 0f
        var initialTouchY = 0f
        var moved = false

        container.setOnTouchListener { _, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    initialX = params.x
                    initialY = params.y
                    initialTouchX = event.rawX
                    initialTouchY = event.rawY
                    moved = false
                    true
                }

                MotionEvent.ACTION_MOVE -> {
                    val dx = (event.rawX - initialTouchX).toInt()
                    val dy = (event.rawY - initialTouchY).toInt()
                    if (abs(dx) > 8 || abs(dy) > 8) {
                        moved = true
                    }
                    params.x = initialX + dx
                    params.y = initialY + dy
                    try {
                        windowManager?.updateViewLayout(container, params)
                    } catch (_: Exception) {
                    }
                    true
                }

                MotionEvent.ACTION_UP -> {
                    if (moved) {
                        Prefs.saveBubblePosition(this, params.x, params.y)
                    } else {
                        voiceEngine?.startListening()
                    }
                    true
                }

                else -> false
            }
        }

        bubbleView = container
        bubbleEmojiView = emojiTv
        bubbleTitleView = titleTv
        bubbleLayoutParams = params

        try {
            windowManager?.addView(container, params)
        } catch (_: Exception) {
        }
    }

    private fun updateBubbleVisual(listening: Boolean, sleeping: Boolean) {
        mainHandler.post {
            bubbleEmojiView?.text = when {
                sleeping -> "😴"
                listening -> "🛑"
                else -> "🎙️"
            }
            bubbleTitleView?.text = when {
                sleeping -> "বিদায়"
                listening -> "শুনছি..."
                else -> "কথা AI"
            }
        }
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                getString(R.string.notif_channel_id),
                getString(R.string.notif_channel_name),
                NotificationManager.IMPORTANCE_LOW
            )
            val nm = getSystemService(NotificationManager::class.java)
            nm?.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(contentText: String): Notification {
        val openAppIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val stopIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, VoiceService::class.java).apply { action = ACTION_STOP },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        return NotificationCompat.Builder(this, getString(R.string.notif_channel_id))
            .setSmallIcon(android.R.drawable.ic_btn_speak_now)
            .setContentTitle(getString(R.string.notif_title))
            .setContentText(contentText)
            .setContentIntent(openAppIntent)
            .addAction(android.R.drawable.ic_menu_close_clear_cancel, "বন্ধ করুন", stopIntent)
            .setOngoing(true)
            .build()
    }

    private fun updateNotification(contentText: String) {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
        nm?.notify(NOTIF_ID, buildNotification(contentText))
    }

    private fun dpToPx(dp: Int): Int {
        return TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            dp.toFloat(),
            resources.displayMetrics
        ).toInt()
    }

    override fun onDestroy() {
        isRunning = false
        voiceEngine?.shutdown()
        if (bubbleView != null) {
            try {
                windowManager?.removeView(bubbleView)
            } catch (_: Exception) {
            }
            bubbleView = null
        }
        super.onDestroy()
    }
}
