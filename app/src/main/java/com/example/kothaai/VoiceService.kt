package com.example.kothaai

import android.content.BroadcastReceiver
import android.content.IntentFilter
import android.os.BatteryManager
import android.Manifest
import android.animation.ValueAnimator
import android.content.res.Configuration
import android.view.animation.DecelerateInterpolator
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
import android.os.SystemClock
import android.provider.Settings
import android.speech.SpeechRecognizer
import android.telephony.PhoneStateListener
import android.telephony.TelephonyCallback
import android.telephony.TelephonyManager
import java.util.Calendar
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.WindowManager
import android.widget.TextView
import android.widget.PopupMenu
import android.widget.Toast
import kotlin.math.abs

/**
 * ভাসমান বাবল + হ্যান্ডস-ফ্রি লুপ।
 * STANDBY: ছোট ছোট চক্রে শুধু "হেই কথা" শোনে। ACTIVE: প্রতিটা উত্তর বলা শেষ হলে নিজেই আবার শোনে।
 * বাবলে ট্যাপ করলে যেকোনো সময় সরাসরি শোনা শুরু হয়।
 */
class VoiceService : Service() {

    companion object {
        var instance: VoiceService? = null
            private set
        private const val ACTION_STOP = "com.example.kothaai.STOP"
        private const val CHANNEL = "kotha_voice"
        private const val MAX_SILENT_TURNS = 3
    }

    private enum class Mode { STANDBY, ACTIVE }

    private lateinit var voice: VoiceEngine
    private lateinit var commands: Commands
    private var bubble: TextView? = null
    private var stopBtn: TextView? = null
    private var stopParams: WindowManager.LayoutParams? = null
    private val main = Handler(Looper.getMainLooper())
    private var bubbleParams: WindowManager.LayoutParams? = null
    private var snap: ValueAnimator? = null
    private var pendingLongPress: Runnable? = null
    private var lastTapAt = 0L
    private var stops = 0            // STOP চাপলে বাড়ে; তার আগের দেরিতে আসা উত্তর আর বলা হয় না

    private var mode = Mode.STANDBY
    private var gen = 0                 // মোড বদলালে বাড়ে; পুরোনো কলব্যাক তখন বাতিল
    private var silentTurns = 0
    private var pausedUntil = 0L
    private var alive = false

    private val windowManager get() = getSystemService(Context.WINDOW_SERVICE) as WindowManager

    override fun onBind(intent: Intent?): IBinder? = null

    private var lastPlugged: Boolean? = null
    private var lowSaid = false
    private var fullSaid = false
    private var hotSaid = false

    private val batteryReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
            val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, 100)
            if (level < 0 || scale <= 0) return
            val percent = level * 100 / scale
            val plugged = intent.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) != 0
            val hot = intent.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) >= 430
            val before = lastPlugged
            lastPlugged = plugged
            if (before != null && before != plugged) {
                announce(if (plugged) "আহা, চার্জ পাচ্ছি! শক্তি ফিরছে।" else "চার্জার খুলে গেল।")
            }
            if (percent > 25 || plugged) lowSaid = false
            if (!plugged) fullSaid = false
            if (!hot) hotSaid = false
            if (hot && !hotSaid) {
                hotSaid = announce("ফোন খুব গরম হয়ে গেছে, একটু বিশ্রাম দিন।")
            } else if (percent < 20 && !plugged && !lowSaid) {
                lowSaid = announce("ব্যাটারি ২০ শতাংশের নিচে, চার্জে দিন।")
            } else if (percent >= 100 && plugged && !fullSaid) {
                fullSaid = announce("চার্জ ফুল! এবার চার্জার খুলতে পারেন।")
            }
        }
    }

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
        alive = true
        voice = VoiceEngine(this)
        commands = Commands(this)
        registerReceiver(batteryReceiver, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        if (Settings.canDrawOverlays(this)) addBubble()
        startStandby()
        main.postDelayed(ticker, 60_000L)
    }

    // ---------------- নিজে থেকে খোঁজ নেওয়া, অটো পাইলট ----------------

    private val ticker = object : Runnable {
        override fun run() {
            if (!alive) return
            try {
                tick()
            } catch (e: Exception) {
            }
            main.postDelayed(this, 60_000L)
        }
    }

    /**
     * প্রতি মিনিটে: (১) মিস-মোড চালু থাকলে আর অনেকক্ষণ সাড়া না পেলে মিষ্টি খোঁজ → অভিমান → শেষ ডাক (রাত ১১টা–সকাল ৭টা বাদ);
     * (২) অটো পাইলটে দুই ঘণ্টা পরপর বাকি কাজ মনে করানো; (৩) কলের খবরের শ্রোতা চালু/বন্ধ। কথোপকথনের মাঝখানে কিছু বলে না।
     */
    private fun startPulse(view: TextView) {
        var small = false
        val step = object : Runnable {
            override fun run() {
                if (bubble !== view) return
                val screenOn = (getSystemService(android.content.Context.POWER_SERVICE) as? android.os.PowerManager)?.isInteractive != false
                val active = screenOn && !UiState.batterySaver && view.visibility == View.VISIBLE &&
                    (UiState.orb == OrbState.LISTENING || UiState.orb == OrbState.SPEAKING)
                val wasSmall = small
                small = active && !small
                // অলস অবস্থায় বারবার অ্যানিমেশন চালানো হয় না (ব্যাটারি বাঁচে)
                if (active || wasSmall) {
                    val scale = if (small) 0.85f else 1f
                    view.animate().scaleX(scale).scaleY(scale).alpha(if (small) 0.7f else 1f).setDuration(450).start()
                }
                view.postDelayed(this, if (active) 450L else if (!screenOn || UiState.batterySaver) 3000L else 1000L)
            }
        }
        view.post(step)
    }

    private fun tick() {
        syncCallListener()
        val prefs = Prefs(this)
        val now = System.currentTimeMillis()
        // স্টাডি মোডের সময় শেষ হলে অবস্থা ঠিক করা (আমরা চালালে ডিস্টার্ব-করো-না ফেরানো)
        if (UiState.studyEnd != 0L && prefs.studyEnd == 0L) {
            UiState.studyEnd = 0L
            if (prefs.studyDnd) {
                PhoneTools.setDnd(this, false)
                prefs.studyDnd = false
            }
        }
        if (!quietLoop() && (mode != Mode.STANDBY || UiState.orb != OrbState.READY)) return

        // শেখানো দৈনিক রুটিন: শুধু বাবল স্ট্যান্ডবাইয়ে থাকলে, প্রতিদিন একবার বলে।
        val routineCal = Calendar.getInstance()
        val routineHour = routineCal.get(Calendar.HOUR_OF_DAY)
        val routineMinute = routineCal.get(Calendar.MINUTE)
        val dayKey = java.text.SimpleDateFormat("yyyyMMdd", java.util.Locale.US).format(routineCal.time)
        val nowMinutes = routineHour * 60 + routineMinute
        if (prefs.morningBriefingOn && nowMinutes - (prefs.morningBriefingHour * 60 + prefs.morningBriefingMinute) in 0..2 &&
            !prefs.routineAlreadyAnnounced("morning", dayKey)) {
            if (announce(commands.briefingText(false))) {
                prefs.markRoutineAnnounced("morning", dayKey)
                return
            }
        }
        if (routineMinute <= 1 && routineHour == prefs.studyRoutineHour &&
            !prefs.routineAlreadyAnnounced("study", dayKey)) {
            if (announce("বস, তোমার পড়ার সময় হয়েছে। ফোনটা একটু পাশে রেখে মন দিয়ে পড়তে বসো।")) {
                prefs.markRoutineAnnounced("study", dayKey)
                return
            }
        }
        if (prefs.nightBriefingOn && nowMinutes - (prefs.sleepRoutineHour * 60 + prefs.sleepRoutineMinute) in 0..2 &&
            !prefs.routineAlreadyAnnounced("sleep", dayKey)) {
            if (announce(commands.briefingText(true))) {
                prefs.markRoutineAnnounced("sleep", dayKey)
                return
            }
        }

        // রিমাইন্ডার: AlarmManager দেরি করলে বা ফোন রিস্টার্ট হলে এখান থেকে ধরা হয় (রাতেও বলে, কারণ নিজে সেট করা)
        prefs.reminders().firstOrNull { it.dueAt <= now }?.let { due ->
            if (announce(BanglaBrain.reminderAlert(due.text, prefs.personality))) {
                prefs.removeReminder(due.id)
                return
            }
        }
        if (prefs.lastInteraction == 0L) {
            prefs.lastInteraction = now
            return
        }
        val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        if (hour >= 23 || hour < 7) return
        // ব্যাটারি ও গরমের পাহারাদার: ১৫%-এর নিচে (চার্জে না থাকলে) বা ৪২°C-এর বেশি হলে ৩০ মিনিটে একবার সতর্ক করে
        if (prefs.guardian && now - prefs.lastGuardWarn >= 30 * 60_000L) {
            val st = PhoneTools.status(this)
            val hot = !st.tempC.isNaN() && st.tempC >= 42f
            val low = st.percent in 0..14 && !st.charging
            if (hot || low) {
                val line = if (hot) {
                    "বস, ফোনটা বেশ গরম হয়ে গেছে, প্রায় ${BanglaBrain.toBnDigits(String.format(java.util.Locale.US, "%.0f", st.tempC))} ডিগ্রি। " +
                        "কভার খুলে ঠান্ডা জায়গায় রাখো, ভারী অ্যাপ বন্ধ করো। চাইলে বলো: সব অ্যাপ বন্ধ করো।"
                } else {
                    "বস, ব্যাটারি মাত্র ${BanglaBrain.toBnDigits(st.percent.toString())} শতাংশ। চার্জে দাও। এখনই না পারলে ব্রাইটনেস কমাও, " +
                        "ব্যাটারি সেভার চালু করো, আর বলো: সব অ্যাপ বন্ধ করো, আমি ব্যাকগ্রাউন্ড অ্যাপ বন্ধ করে দেবো।"
                }
                if (announce(line)) prefs.lastGuardWarn = now
                return
            }
        }
        // পড়াশোনার মোডে নিজে থেকে খোঁজ বা কাজ মনে করানো নয়
        if (UiState.studyEnd > now) return
        val idleMin = (now - prefs.lastInteraction) / 60_000L
        if (prefs.missMode) {
            val level = prefs.missLevel
            if (level < 3 && idleMin >= prefs.missMinutes.toLong() * (level + 1)) {
                if (announce(BanglaBrain.missLine(level + 1, prefs.personality))) prefs.missLevel = level + 1
                return
            }
        }
        if (prefs.autopilot && now - prefs.lastTaskNag >= 2 * 3_600_000L) {
            val open = prefs.tasks().filter { !it.done }
            if (open.isNotEmpty()) {
                val first = open.take(2).joinToString(", ") { it.text }
                val line = "বস, আজকের ${BanglaBrain.toBnDigits(open.size.toString())}টা কাজ এখনো বাকি। যেমন: ${first}।"
                if (announce(line)) prefs.lastTaskNag = now
            } else {
                prefs.lastTaskNag = now
            }
        }
    }

    private var callCallback: Any? = null

    private fun onCallState(state: Int) {
        if (state == TelephonyManager.CALL_STATE_RINGING) {
            // নোটিফিকেশন থেকে কলারের নাম আসতে একটু সময় লাগে, তাই সামান্য অপেক্ষা
            main.postDelayed({
                val fresh = System.currentTimeMillis() - UiState.lastCallerAt < 20_000L
                val who = if (fresh && UiState.lastCaller.isNotBlank()) "${UiState.lastCaller} কল করছে।" else "ফোনে কল আসছে।"
                announce("$who ধরতে বলো, হেই কথা, কল ধরো। কাটতে বলো, হেই কথা, কল কেটে দাও। ব্যস্ত থাকলে বলো, হেই কথা, কল কেটে মেসেজ দাও।")
            }, 1200L)
        }
    }

    /** অটো পাইলট চালু আর ফোনের অনুমতি থাকলে কল আসার খবর শোনার জন্য শ্রোতা বসায়, নইলে সরায় */
    @SuppressLint("MissingPermission")
    private fun syncCallListener() {
        val want = Prefs(this).autopilot && PhoneTools.has(this, Manifest.permission.READ_PHONE_STATE)
        val tm = getSystemService(Context.TELEPHONY_SERVICE) as? TelephonyManager ?: return
        if (want && callCallback == null) {
            if (Build.VERSION.SDK_INT >= 31) {
                val cb = object : TelephonyCallback(), TelephonyCallback.CallStateListener {
                    override fun onCallStateChanged(state: Int) = onCallState(state)
                }
                tm.registerTelephonyCallback(mainExecutor, cb)
                callCallback = cb
            } else {
                @Suppress("DEPRECATION")
                val l = object : PhoneStateListener() {
                    @Deprecated("Deprecated in Java")
                    override fun onCallStateChanged(state: Int, phoneNumber: String?) = onCallState(state)
                }
                @Suppress("DEPRECATION")
                tm.listen(l, PhoneStateListener.LISTEN_CALL_STATE)
                callCallback = l
            }
        } else if (!want && callCallback != null) {
            stopCallListener()
        }
    }

    private fun stopCallListener() {
        val cb = callCallback ?: return
        callCallback = null
        try {
            val tm = getSystemService(Context.TELEPHONY_SERVICE) as? TelephonyManager ?: return
            if (Build.VERSION.SDK_INT >= 31 && cb is TelephonyCallback) tm.unregisterTelephonyCallback(cb)
            else if (cb is PhoneStateListener) {
                @Suppress("DEPRECATION")
                tm.listen(cb, PhoneStateListener.LISTEN_NONE)
            }
        } catch (e: Exception) {
        }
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
            .setContentTitle("কথা AI শুনছে")
            .setContentText("\"হেই কথা\" বলে ডাকো, অথবা বাবলে ট্যাপ করো")
            .setContentIntent(open)
            .addAction(Notification.Action.Builder(null, "বন্ধ করো", stop).build())
            .build()
        if (Build.VERSION.SDK_INT >= 30) {
            startForeground(1, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE)
        } else {
            startForeground(1, notification)
        }
    }

    // ---------------- বাবল ----------------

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
            val menu = PopupMenu(this, view)
            menu.menu.add("🎙 শুনুন").setOnMenuItemClickListener { onBubbleTap(); true }
            menu.menu.add("👁 স্ক্রিন পড়ুন").setOnMenuItemClickListener { runQuick("স্ক্রিনে কী আছে"); true }
            menu.menu.add("📷 ক্যামেরা").setOnMenuItemClickListener {
                interrupt()
                open(CameraActivity::class.java)
                true
            }
            menu.menu.add("🎨 AI Studio").setOnMenuItemClickListener {
                UiState.openStudio = true
                open(MainActivity::class.java)
                true
            }
            menu.menu.add("🎮 Gaming Mode").setOnMenuItemClickListener {
                runQuick(if (UiState.gamingMode) "গেমিং মোড বন্ধ করো" else "গেমিং মোড চালু করো")
                true
            }
            menu.menu.add("⏹ থামান").setOnMenuItemClickListener { interrupt(); true }
            menu.menu.add("🙈 বাবল লুকান").setOnMenuItemClickListener { setBubbleVisible(false); true }
            menu.menu.add("⚙️ ড্যাশবোর্ড").setOnMenuItemClickListener { open(MainActivity::class.java); true }
            try {
                menu.show()
            } catch (e: Exception) {
                open(MainActivity::class.java)
            }
        }
        pendingLongPress = longPress
        view.setOnTouchListener { _, e ->
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    snap?.cancel()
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
                        val screen = resources.displayMetrics
                        params.x = (startX + (e.rawX - downX).toInt()).coerceIn(0, (screen.widthPixels - size).coerceAtLeast(0))
                        params.y = (startY + (e.rawY - downY).toInt()).coerceIn(0, (screen.heightPixels - size).coerceAtLeast(0))
                        moveBubble(params, size, density)
                    }
                }
                MotionEvent.ACTION_UP -> {
                    main.removeCallbacks(longPress)
                    val now = SystemClock.uptimeMillis()
                    if (moved) {
                        snapToEdge(params, size, density)
                    } else if (!longPressed && now - lastTapAt > 350L) {
                        lastTapAt = now
                        onBubbleTap()
                    }
                }
                MotionEvent.ACTION_CANCEL -> {
                    main.removeCallbacks(longPress)
                    if (moved) snapToEdge(params, size, density)
                }
            }
            true
        }
        try {
            windowManager.addView(view, params)
        } catch (e: Exception) {
            // বাবলের অনুমতি তুলে নেওয়া হলে সার্ভিস ভয়েস দিয়ে চলতে থাকে
            return
        }
        bubble = view
        bubbleParams = params
        startPulse(view)
        addStopButton(params, size, density)
    }

    /** বাবলের পাশে সবসময় একটা ছোট জ্বলজ্বলে লাল STOP: চলমান বলা/শোনা/স্বয়ংক্রিয় কাজ এখনই বাতিল */
    @SuppressLint("ClickableViewAccessibility")
    private fun addStopButton(bubbleParams: WindowManager.LayoutParams, bubbleSize: Int, density: Float) {
        val s = (34 * density).toInt()
        val stop = TextView(this).apply {
            text = "⏹"
            textSize = 15f
            gravity = Gravity.CENTER
            setTextColor(Color.WHITE)
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.rgb(229, 57, 53))
                setStroke((2 * density).toInt(), Color.rgb(255, 205, 210))
            }
            contentDescription = "থামাও"
            elevation = 8 * density
        }
        val sp = WindowManager.LayoutParams(
            s, s,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = stopX(bubbleParams, bubbleSize, density)
            y = bubbleParams.y - (6 * density).toInt()
        }
        stop.setOnClickListener {
            interrupt()
            Toast.makeText(this, "থামালাম", Toast.LENGTH_SHORT).show()
        }
        try {
            windowManager.addView(stop, sp)
            stopBtn = stop
            stopParams = sp
        } catch (e: Exception) {
            stopBtn = null
        }
    }

    private fun syncStopButton(bubbleParams: WindowManager.LayoutParams, bubbleSize: Int, density: Float) {
        val v = stopBtn ?: return
        val sp = stopParams ?: return
        sp.x = stopX(bubbleParams, bubbleSize, density)
        sp.y = bubbleParams.y - (6 * density).toInt()
        try {
            windowManager.updateViewLayout(v, sp)
        } catch (e: Exception) {
        }
    }

    /** ডান কিনারায় গেলে STOP বোতাম বাবলের বাঁ পাশে চলে আসে, যাতে পর্দার বাইরে না যায় */
    private fun stopX(params: WindowManager.LayoutParams, bubbleSize: Int, density: Float): Int {
        val stopSize = (34 * density).toInt()
        val right = params.x + bubbleSize - (8 * density).toInt()
        return if (right + stopSize <= resources.displayMetrics.widthPixels) right
        else (params.x - stopSize + (8 * density).toInt()).coerceAtLeast(0)
    }

    private fun moveBubble(params: WindowManager.LayoutParams, size: Int, density: Float) {
        val view = bubble ?: return
        try {
            windowManager.updateViewLayout(view, params)
        } catch (e: Exception) {
            return
        }
        syncStopButton(params, size, density)
    }

    /** ছেড়ে দিলে কাছের কিনারায় মসৃণভাবে আটকায় */
    private fun snapToEdge(params: WindowManager.LayoutParams, size: Int, density: Float) {
        val width = resources.displayMetrics.widthPixels
        val target = if (params.x + size / 2 < width / 2) 0 else (width - size).coerceAtLeast(0)
        snap?.cancel()
        snap = ValueAnimator.ofInt(params.x, target).apply {
            duration = 180L
            interpolator = DecelerateInterpolator()
            addUpdateListener {
                params.x = it.animatedValue as Int
                moveBubble(params, size, density)
            }
            start()
        }
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        val params = bubbleParams ?: return
        val screen = resources.displayMetrics
        val size = (64 * screen.density).toInt()
        params.y = params.y.coerceIn(0, (screen.heightPixels - size).coerceAtLeast(0))
        snapToEdge(params, size, screen.density)
    }

    private fun open(activity: Class<*>) {
        try {
            startActivity(Intent(this, activity).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (e: Exception) {
            Toast.makeText(this, "খুলতে পারলাম না", Toast.LENGTH_SHORT).show()
        }
    }

    /** মেনুর কাজ: চলমান শোনা/বলা থামিয়ে সাথে সাথে শুরু */
    private fun runQuick(command: String) {
        gen++
        voice.stop()
        voice.cancelListening()
        mode = Mode.ACTIVE
        silentTurns = 0
        pausedUntil = 0L
        process(command)
    }

    fun setBubbleVisible(visible: Boolean) {
        bubble?.visibility = if (visible) View.VISIBLE else View.GONE
        stopBtn?.visibility = if (visible) View.VISIBLE else View.GONE
    }

    private fun face(text: String) {
        bubble?.text = text
    }

    // ---------------- মোড ----------------

    /** অ্যাপের ভেতর থেকে মাইক ব্যবহার করার সময় লুপ কিছুক্ষণ থেমে থাকে */
    fun pauseFor(ms: Long) {
        pausedUntil = SystemClock.uptimeMillis() + ms
        voice.cancelListening()
    }

    /** অরবের বোতামে: শুনতে থাকলে থামায়, নইলে সরাসরি শোনা শুরু করে */
    fun toggleListening() {
        if (UiState.orb == OrbState.LISTENING) {
            gen++
            voice.cancelListening()
            startStandby()
        } else {
            onBubbleTap()
        }
    }

    /** ড্যাশবোর্ডের STOP বোতাম: বলা আর শোনা দুটোই থামিয়ে স্ট্যান্ডবাইয়ে ফেরে */
    fun interrupt() {
        stops++
        Commands.stopAll()
        gen++
        voice.stop()
        voice.cancelListening()
        UiState.orb = OrbState.READY
        startStandby()
    }

    /** নোটিফিকেশন পাঠক: কথোপকথনের মাঝখানে নয়, শুধু স্ট্যান্ডবাইয়ে বলে */
    fun announce(text: String): Boolean {
        if (!alive || (mode == Mode.ACTIVE && !quietLoop())) return false
        if (UiState.orb == OrbState.SPEAKING || UiState.orb == OrbState.THINKING) return false
        gen++
        voice.cancelListening()
        deliver(Reply(text, Emotion.NORMAL, Next.STANDBY), gen, false)
        return true
    }

    /** একটানা মোডে অনেকক্ষণ চুপ থাকলে নোটিফিকেশন/ব্রিফিং বলা যাবে */
    private fun quietLoop() =
        mode == Mode.ACTIVE && silentTurns >= MAX_SILENT_TURNS && Prefs(this).continuousListen &&
            UiState.orb != OrbState.SPEAKING && UiState.orb != OrbState.THINKING

    private fun startStandby() {
        if (!alive) return
        gen++
        mode = Mode.STANDBY
        silentTurns = 0
        if (UiState.orb != OrbState.SPEAKING) UiState.orb = OrbState.READY
        face("💤")
        val g = gen
        main.postDelayed({ listenOnce(g) }, 500)
    }

    private fun onBubbleTap() {
        gen++
        voice.stop()
        voice.cancelListening()
        mode = Mode.ACTIVE
        silentTurns = 0
        pausedUntil = 0L
        listenOnce(gen)
    }

    private fun listenOnce(g: Int) {
        if (!alive || g != gen) return
        if (SystemClock.uptimeMillis() < pausedUntil) {
            main.postDelayed({ listenOnce(g) }, 1000)
            return
        }
        voice.listen(
            onStart = { if (g == gen) face(if (mode == Mode.ACTIVE) "👂" else "💤") },
            onResult = { heard -> if (g == gen) onHeard(heard, g) },
            onFail = { message, code -> if (g == gen) onListenFail(message, code, g) },
            showState = mode == Mode.ACTIVE && !quietLoop()
        )
    }

    private fun onHeard(heard: List<String>, g: Int) {
        if (mode == Mode.STANDBY) {
            for (h in heard) {
                val rest = BanglaBrain.wakeRemainder(h) ?: continue
                wake(rest)
                return
            }
            main.postDelayed({ listenOnce(g) }, 300)
        } else {
            silentTurns = 0
            process(heard.first())
        }
    }

    private fun wake(rest: String) {
        gen++
        mode = Mode.ACTIVE
        silentTurns = 0
        if (rest.isEmpty()) {
            deliver(Reply(BanglaBrain.greeting(Prefs(this).personality), Emotion.AFFECTIONATE, Next.LISTEN), gen)
        } else {
            process(rest)
        }
    }

    private fun process(text: String) {
        face("🤔")
        val g = gen
        val s = stops
        commands.handle(text) { if (s == stops) deliver(it, g) }
    }

    private fun onListenFail(message: String, code: Int, g: Int) {
        val fatal = code == VoiceEngine.ERR_UNAVAILABLE ||
            code == SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS
        val offlinePack = code == VoiceEngine.ERR_OFFLINE_PACK
        val network = offlinePack || code == SpeechRecognizer.ERROR_NETWORK ||
            code == SpeechRecognizer.ERROR_NETWORK_TIMEOUT
        val busy = code == SpeechRecognizer.ERROR_RECOGNIZER_BUSY
        when {
            fatal -> {
                // অনুমতি বা সার্ভিস নেই: লুপ বন্ধ, ট্যাপ করলে আবার চেষ্টা হবে
                gen++
                face("⛔")
                Toast.makeText(this, message, Toast.LENGTH_LONG).show()
            }
            mode == Mode.STANDBY ->
                main.postDelayed({ listenOnce(g) }, if (busy) 1500L else if (offlinePack) 15000L else if (network) 4000L else if (UiState.batterySaver) 1500L else 350L)
            network || busy -> {
                deliver(Reply(message, Emotion.SAD, Next.STANDBY), g)
            }
            ++silentTurns >= MAX_SILENT_TURNS && !Prefs(this).continuousListen -> {
                deliver(
                    Reply("ঠিক আছে, তুমি ব্যস্ত মনে হচ্ছে। ডাকলেই আসবো।", Emotion.FAREWELL, Next.STANDBY),
                    g
                )
            }
            silentTurns == 1 -> deliver(
                Reply("ঠিক বুঝিনি, আবার বলো। যেমন: সময় কত, বা ক্যামেরা খোলো।", Emotion.NORMAL, Next.LISTEN), g
            )
            else -> main.postDelayed({ listenOnce(g) }, 300)
        }
    }

    /** উত্তর দেখায় ও বলে; বলা শেষ হলে reply.next অনুযায়ী এগোয় */
    private fun deliver(reply: Reply, g: Int, toast: Boolean = true) {
        if (!alive) return
        face(reply.emotion.emoji)
        if (toast) Toast.makeText(this, if (HtmlApps.extract(reply.text) != null) HtmlApps.withoutCode(reply.text) else reply.text, Toast.LENGTH_LONG).show()
        voice.speak(reply) {
            if (g != gen || !alive) return@speak
            when (reply.next) {
                Next.LISTEN -> if (mode == Mode.ACTIVE) listenOnce(g) else startStandby()
                Next.STANDBY ->
                    if (mode == Mode.ACTIVE && reply.emotion != Emotion.FAREWELL && Prefs(this).continuousListen) listenOnce(g)
                    else startStandby()
                Next.WAIT -> {}
            }
        }
    }

    override fun onDestroy() {
        try {
            unregisterReceiver(batteryReceiver)
        } catch (e: IllegalArgumentException) {
        }
        alive = false
        gen++
        main.removeCallbacks(ticker)
        stopCallListener()
        snap?.cancel()
        pendingLongPress?.let { main.removeCallbacks(it) }
        if (instance === this) {
            bubble?.let { runCatching { windowManager.removeView(it) } }
            bubble = null
            bubbleParams = null
            try {
                stopBtn?.let { windowManager.removeView(it) }
            } catch (e: Exception) {
            }
            stopBtn = null
            if (::voice.isInitialized) voice.shutdown()
            instance = null
        }
        super.onDestroy()
    }
}

/** নোটিফিকেশনের ভাসমান প্রিভিউ: শুধু দেখায় ও শোনায়, কোনো উত্তর পাঠায় না */
object ReplyPopup {
    private var current: View? = null
    private val main = Handler(Looper.getMainLooper())
    private var hideTask: Runnable? = null

    fun show(context: Context, app: String, sender: String, text: String, onListen: () -> Unit): Boolean {
        if (!Settings.canDrawOverlays(context)) return false
        val wm = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
        hide(wm)
        val pad = (16 * context.resources.displayMetrics.density).toInt()
        fun label(value: String, size: Float) = TextView(context).apply {
            this.text = value
            textSize = size
            setTextColor(Color.WHITE)
            setPadding(0, pad / 4, pad, pad / 4)
        }
        val box = android.widget.LinearLayout(context).apply {
            orientation = android.widget.LinearLayout.VERTICAL
            setPadding(pad, pad, pad, pad)
            background = GradientDrawable().apply {
                setColor(Color.rgb(24, 24, 48))
                cornerRadius = pad.toFloat()
                setStroke(3, Color.rgb(233, 30, 140))
            }
        }
        box.addView(label("💬 $app • $sender", 14f))
        box.addView(label(text, 16f))
        val row = android.widget.LinearLayout(context)
        row.addView(label("🔊 শোনাও", 16f).apply { setOnClickListener { hide(wm); onListen() } })
        row.addView(label("✖ বন্ধ", 16f).apply { setOnClickListener { hide(wm) } })
        box.addView(row)
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP
            y = pad * 3
        }
        return try {
            wm.addView(box, params)
            current = box
            hideTask = Runnable { hide(wm) }.also { main.postDelayed(it, 12_000L) }
            true
        } catch (e: Exception) {
            false
        }
    }

    private fun hide(wm: WindowManager) {
        hideTask?.let { main.removeCallbacks(it) }
        current?.let {
            try {
                wm.removeView(it)
            } catch (e: Exception) {
            }
        }
        current = null
    }
}
