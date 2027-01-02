package com.example.kothaai

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.animation.ValueAnimator
import android.graphics.PixelFormat
import android.graphics.Point
import android.graphics.Rect
import android.graphics.RectF
import android.view.animation.LinearInterpolator
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.Button
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast

/** স্ক্রিনে ক্লিকের ফল। notFound হলে লেখাটা স্ক্রিনে ছিলই না (তখন নিচে স্ক্রল করে খোঁজা যায়)। */
class ClickResult(val reply: Reply, val notFound: Boolean = false)

/** স্ক্রিনে এখন কী আছে: অ্যাপের নাম, ইউটিউবের ভিডিওর নাম বা সাধারণ আইটেম */
class ScreenSnapshot(
    val appName: String,
    /** items আসলে ভিডিওর নাম (ইউটিউবের কার্ড থেকে) */
    val videos: Boolean,
    val home: Boolean,
    val items: List<String>
)

class KothaAccessibilityService : AccessibilityService() {

    companion object {
        var instance: KothaAccessibilityService? = null
            private set
    }

    private val main = Handler(Looper.getMainLooper())
    private var overlay: View? = null
    private var busy = false
    private var highlight: View? = null

    override fun onServiceConnected() {
        instance = this
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        // স্ক্রিনের কোনো লেখা পড়ে রাখা বা পাঠানো হয় না
    }

    override fun onInterrupt() {}

    /** ফোন সার্ভিস খুলে নিলে সাথে সাথে "বন্ধ" ধরা হয়, যাতে পুরোনো instance-এ কাজ না যায় */
    override fun onUnbind(intent: android.content.Intent?): Boolean {
        removeHighlight()
        removeOverlay()
        if (instance === this) instance = null
        return super.onUnbind(intent)
    }

    // ---------------- নিরাপদ পড়া: স্ক্রিন বদলালে ভিউ হারিয়ে যেতে পারে ----------------

    private fun root(): AccessibilityNodeInfo? = try {
        rootInActiveWindow
    } catch (e: Exception) {
        null
    }

    private fun childOf(node: AccessibilityNodeInfo, index: Int): AccessibilityNodeInfo? = try {
        node.getChild(index)
    } catch (e: Exception) {
        null
    }

    /** হোম/ব্যাক/রিসেন্ট: একবার না হলে কখনো ক্র্যাশ নয়, false */
    fun globalAction(action: Int): Boolean = try {
        performGlobalAction(action)
    } catch (e: Exception) {
        false
    }

    override fun onDestroy() {
        removeHighlight()
        removeOverlay()
        instance = null
        super.onDestroy()
    }

    private fun currentPackage(): String? = root()?.packageName?.toString()

    private val windowManager get() = getSystemService(Context.WINDOW_SERVICE) as WindowManager

    @Suppress("DEPRECATION")
    private fun screenSize(): Point {
        val p = Point()
        windowManager.defaultDisplay.getRealSize(p)
        return p
    }

    // ---------------- স্ক্রিনের উপাদান ----------------

    private fun nodes(limit: Int = 600): List<AccessibilityNodeInfo> {
        val result = mutableListOf<AccessibilityNodeInfo>()
        val queue = ArrayDeque<AccessibilityNodeInfo>()
        root()?.let { queue.add(it) }
        while (queue.isNotEmpty() && result.size < limit) {
            val node = queue.removeFirst()
            result.add(node)
            for (i in 0 until node.childCount) childOf(node, i)?.let { queue.add(it) }
        }
        return result
    }

    /** লক স্ক্রিন চেনার জন্য ভিউ আইডি আর লেখার হ্যাশ */
    private fun signature(): List<Int> = nodes()
        .filter { it.isVisibleToUser }
        .flatMap {
            listOfNotNull(
                it.viewIdResourceName,
                it.text?.toString()?.takeIf { s -> s.length in 1..40 && ':' !in s },
                it.contentDescription?.toString()?.takeIf { s -> s.length in 1..40 && ':' !in s }
            )
        }
        .map { it.hashCode() }
        .distinct()
        .take(60)

    // ---------------- লক রেকর্ড ----------------

    private fun homePackage(): String? = packageManager.resolveActivity(
        Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME), 0
    )?.activityInfo?.packageName

    fun startRecording(target: AppInfo?, done: (Reply) -> Unit, launched: Boolean = false) {
        if (overlay != null) return done(Reply("রেকর্ডিং তো চলছেই।"))
        val lockPackage = currentPackage()
        // অ্যাপের নাম বলা হলে আর সেটা সামনে না থাকলে আগে খুলে নেওয়া হয়
        if (!launched && target != null && lockPackage != target.packageName && !isLocker(lockPackage)) {
            if (!AppLauncher.launch(this, target.packageName)) {
                return done(Reply("${target.label} খুলতে পারলাম না।", Emotion.SAD))
            }
            main.postDelayed({ startRecording(target, done, true) }, 3000)
            return
        }
        if (lockPackage == null || lockPackage == packageName || lockPackage == homePackage() ||
            lockPackage == "com.android.systemui"
        ) {
            return done(Reply("আগে যে অ্যাপের লক শেখাবে, সেই লক স্ক্রিনটা খোলো।", Emotion.SAD))
        }
        val appInfo = target
            ?: AppLauncher.installed(this).firstOrNull { it.packageName == lockPackage }
            ?: return done(Reply("কোন অ্যাপের লক সেটা বলো, যেমন: ফেসবুকের লক দেখাচ্ছি।", Emotion.SAD))

        val lockSignature = signature()
        val size = screenSize()
        VoiceService.instance?.setBubbleVisible(false)

        val recorder = RecorderView(this)
        val bar = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.argb(230, 90, 30, 110))
            setPadding(24, 72, 24, 16)
        }
        bar.addView(TextView(this).apply {
            text = "${appInfo.label}: প্যাটার্ন আঁকো বা PIN চাপো, তারপর সেভ"
            setTextColor(Color.WHITE)
            textSize = 15f
        })
        val buttons = LinearLayout(this)
        fun button(label: String, action: () -> Unit) {
            buttons.addView(Button(this).apply {
                text = label
                setOnClickListener { action() }
            })
        }
        button("✅ সেভ") {
            if (recorder.strokes.isEmpty()) {
                Toast.makeText(this, "এখনো কিছু আঁকোনি", Toast.LENGTH_SHORT).show()
            } else {
                Prefs(this).saveGesture(
                    appInfo.packageName, appInfo.label, lockPackage,
                    GestureLock(recorder.strokes.toList(), size.x, size.y, lockSignature)
                )
                removeOverlay()
                done(Reply("${appInfo.label} এর লক শিখে নিলাম!", Emotion.HAPPY))
            }
        }
        button("↺ আবার") { recorder.clear() }
        button("✖ বাতিল") {
            removeOverlay()
            done(Reply("আচ্ছা, বাতিল করলাম।"))
        }
        bar.addView(buttons)

        val root = FrameLayout(this)
        root.addView(recorder, FrameLayout.LayoutParams(-1, -1))
        root.addView(bar, FrameLayout.LayoutParams(-1, -2, Gravity.TOP))

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        )
        if (Build.VERSION.SDK_INT >= 28) {
            params.layoutInDisplayCutoutMode =
                WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
        }
        if (Build.VERSION.SDK_INT >= 30) params.fitInsetsTypes = 0
        windowManager.addView(root, params)
        overlay = root
    }

    private fun removeOverlay() {
        overlay?.let { windowManager.removeView(it) }
        overlay = null
        VoiceService.instance?.setBubbleVisible(true)
    }

    private class RecorderView(context: Context) : View(context) {
        val strokes = mutableListOf<Stroke>()
        private val paths = mutableListOf<Path>()
        private val points = mutableListOf<Pair<Float, Float>>()
        private var path = Path()
        private var downTime = 0L
        private var lastUp = 0L
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(233, 30, 140)
            style = Paint.Style.STROKE
            strokeWidth = 14f
            strokeCap = Paint.Cap.ROUND
        }

        fun clear() {
            strokes.clear()
            paths.clear()
            points.clear()
            path = Path()
            lastUp = 0L
            invalidate()
        }

        @SuppressLint("ClickableViewAccessibility")
        override fun onTouchEvent(event: MotionEvent): Boolean {
            val x = event.rawX.coerceAtLeast(0f)
            val y = event.rawY.coerceAtLeast(0f)
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    downTime = event.eventTime
                    points.clear()
                    points.add(x to y)
                    path = Path().apply { moveTo(event.x, event.y) }
                    paths.add(path)
                }
                MotionEvent.ACTION_MOVE -> {
                    points.add(x to y)
                    path.lineTo(event.x, event.y)
                }
                MotionEvent.ACTION_UP -> {
                    points.add(x to y)
                    path.lineTo(event.x + 1, event.y)
                    val delay = if (lastUp == 0L) 0L else (downTime - lastUp).coerceIn(150L, 1500L)
                    val duration = (event.eventTime - downTime).coerceIn(60L, 5000L)
                    if (strokes.size < 40) strokes.add(Stroke(delay, duration, points.toList()))
                    lastUp = event.eventTime
                }
            }
            invalidate()
            return true
        }

        override fun onDraw(canvas: Canvas) {
            canvas.drawColor(Color.argb(40, 0, 0, 0))
            paths.forEach { canvas.drawPath(it, paint) }
        }
    }

    // ---------------- লক খোলা ----------------

    private fun isLocker(pkg: String?): Boolean {
        if (pkg == null || pkg == "com.android.systemui") return false
        return "applock" in pkg.lowercase() || pkg.lowercase().endsWith(".lock") ||
            pkg in setOf(
                "com.miui.securitycenter", "com.coloros.safecenter",
                "com.oplus.safecenter", "com.domobile.applockwatcher"
            )
    }

    private fun matches(lock: AppLock, pkg: String?): Boolean =
        pkg == lock.packageName || pkg == lock.lockPackage || (lock.pin != null && isLocker(pkg))

    fun unlock(target: AppInfo?, done: (Reply) -> Unit) {
        if (busy) return done(Reply("একটু দাঁড়াও, খুলছি তো।"))
        val locks = Prefs(this).locks()
        if (locks.isEmpty()) {
            return done(Reply("আমাকে এখনো কোনো লক শেখাওনি।", Emotion.SAD))
        }
        val foreground = currentPackage()
        val lock = if (target != null) {
            locks.firstOrNull { it.packageName == target.packageName }
                ?: return done(Reply("${target.label} এর লক আমাকে শেখাওনি।", Emotion.SAD))
        } else {
            locks.firstOrNull { it.packageName == foreground || it.lockPackage == foreground }
                ?: locks.singleOrNull()?.takeIf { matches(it, foreground) }
                ?: return done(Reply("কোন অ্যাপের লক খুলবো, নামটা বলো।"))
        }

        busy = true
        val finish: (Reply) -> Unit = {
            busy = false
            VoiceService.instance?.setBubbleVisible(true)
            done(it)
        }
        VoiceService.instance?.setBubbleVisible(false)

        if (target != null && !matches(lock, foreground)) {
            if (!AppLauncher.launch(this, lock.packageName)) {
                return finish(Reply("${lock.label} খুলতে পারলাম না।", Emotion.SAD))
            }
        }
        waitForLock(lock, 12, finish)
    }

    private fun waitForLock(lock: AppLock, attempts: Int, finish: (Reply) -> Unit) {
        main.postDelayed({
            if (matches(lock, currentPackage())) {
                when {
                    lock.pin != null -> enterPin(lock.pin, finish)
                    lock.gesture != null -> replay(lock, lock.gesture, finish)
                    else -> finish(Reply("সেভ করা লকটা পড়তে পারছি না, আবার শেখাও।", Emotion.SAD))
                }
            } else if (attempts > 1) {
                waitForLock(lock, attempts - 1, finish)
            } else {
                finish(Reply("${lock.label} এর লক স্ক্রিন দেখতে পেলাম না।", Emotion.SAD))
            }
        }, 600)
    }

    private fun replay(lock: AppLock, gesture: GestureLock, finish: (Reply) -> Unit) {
        val size = screenSize()
        if (size.x != gesture.screenWidth || size.y != gesture.screenHeight) {
            return finish(Reply("স্ক্রিন ঘোরানো বা সাইজ বদলানো আছে, তাই চাপলাম না।", Emotion.SAD))
        }
        // অ্যাপ আগে থেকেই খোলা থাকলে ভুল জায়গায় চাপ পড়া ঠেকায়
        if (gesture.signature.isNotEmpty()) {
            val now = signature().toSet()
            val same = gesture.signature.count { it in now }
            if (same * 2 < gesture.signature.size) {
                return finish(Reply("আগের লক স্ক্রিনটা দেখছি না, তাই কিছু চাপিনি।"))
            }
        }
        playStroke(lock, gesture.strokes, 0, finish)
    }

    private fun playStroke(lock: AppLock, strokes: List<Stroke>, index: Int, finish: (Reply) -> Unit) {
        val success = Reply("${lock.label} এর লক খুলে দিলাম!", Emotion.HAPPY, Next.STANDBY)
        if (index >= strokes.size) return finish(success)
        val foreground = currentPackage()
        if (index > 0 && foreground != null && foreground != lock.lockPackage &&
            foreground != lock.packageName
        ) {
            return finish(Reply("লক স্ক্রিন সরে গেছে, তাই থামলাম।"))
        }
        val stroke = strokes[index]
        main.postDelayed({
            val path = Path()
            val first = stroke.points.first()
            path.moveTo(first.first, first.second)
            stroke.points.drop(1).forEach { path.lineTo(it.first, it.second) }
            if (stroke.points.size == 1) path.lineTo(first.first + 1, first.second)
            gesture(path, stroke.durationMs) { ok ->
                if (ok) playStroke(lock, strokes, index + 1, finish)
                else finish(Reply("জেসচারটা চালাতে পারলাম না।", Emotion.SAD))
            }
        }, stroke.delayMs)
    }

    private fun gesture(path: Path, duration: Long, after: (Boolean) -> Unit) {
        val sent = try {
            val description = GestureDescription.Builder()
                .addStroke(GestureDescription.StrokeDescription(path, 0, duration))
                .build()
            dispatchGesture(description, object : GestureResultCallback() {
                override fun onCompleted(gestureDescription: GestureDescription?) = after(true)
                override fun onCancelled(gestureDescription: GestureDescription?) = after(false)
            }, main)
        } catch (e: Exception) {
            false
        }
        if (!sent) after(false)
    }

    // ---------------- ফোনের Pattern / PIN আনলক ----------------

    /** 1..9 ঘরের কেন্দ্র; লক-স্ক্রিনের প্যাটার্ন ঘর পাওয়া গেলে সেটা ধরে, নইলে সেটিংসের শতাংশ ধরে */
    private fun patternDots(prefs: Prefs, useNode: Boolean): List<Pair<Float, Float>> {
        val size = screenSize()
        var cx = size.x / 2f
        var cy = size.y * prefs.patternCenterY / 100f
        var side = size.x * prefs.patternWidth / 100f
        if (useNode) {
            val node = nodes().firstOrNull { n ->
                n.viewIdResourceName?.endsWith("lockPatternView") == true ||
                    n.contentDescription?.toString()?.lowercase()?.let { "pattern" in it || "প্যাটার্ন" in it } == true
            }
            if (node != null) {
                val r = bounds(node)
                val s = minOf(r.width(), r.height())
                if (s > size.x / 3) {
                    cx = r.exactCenterX()
                    cy = r.exactCenterY()
                    side = s.toFloat()
                }
            }
        }
        val gap = side / 3f
        return (0 until 9).map { i -> (cx + (i % 3 - 1) * gap) to (cy + (i / 3 - 1) * gap) }
    }

    private fun patternPath(digits: String, dots: List<Pair<Float, Float>>): Path {
        val path = Path()
        digits.forEachIndexed { i, c ->
            val p = dots[c - '1']
            if (i == 0) path.moveTo(p.first, p.second) else path.lineTo(p.first, p.second)
        }
        return path
    }

    /** ঘোরানো স্ক্রিনে বিন্দু বাইরে চলে গেলে জেসচার বানানো যায় না */
    private fun dotsOnScreen(dots: List<Pair<Float, Float>>): Boolean {
        val size = screenSize()
        return dots.all { it.first >= 0f && it.second >= 0f && it.first < size.x && it.second < size.y }
    }

    private fun isPhoneLocked(): Boolean =
        (getSystemService(Context.KEYGUARD_SERVICE) as android.app.KeyguardManager).isKeyguardLocked

    @Suppress("DEPRECATION")
    private fun wakeScreen() {
        val pm = getSystemService(Context.POWER_SERVICE) as android.os.PowerManager
        pm.newWakeLock(
            android.os.PowerManager.SCREEN_BRIGHT_WAKE_LOCK or android.os.PowerManager.ACQUIRE_CAUSES_WAKEUP,
            "kothaai:unlock"
        ).acquire(8000L)
    }

    /** একবারই চেষ্টা করে; পরপর দুবার ব্যর্থ হলে ফিচার বন্ধ হয়, যাতে ফোন লকআউট না হয় */
    fun unlockPhone(done: (Reply) -> Unit) {
        val prefs = Prefs(this)
        if (busy) return done(Reply("একটু দাঁড়াও, আরেকটা কাজ চলছে।"))
        val secret = prefs.phoneSecret()
        if (!prefs.phoneUnlockEnabled || secret == null) return done(Reply("ফোন আনলক চালু নেই।", Emotion.SAD))
        if (!isPhoneLocked()) return done(Reply("ফোন আগেই খোলা আছে বস।"))
        busy = true
        val finish: (Reply) -> Unit = {
            busy = false
            done(it)
        }
        wakeScreen()
        main.postDelayed({
            val size = screenSize()
            val swipe = Path().apply {
                moveTo(size.x / 2f, size.y * 0.85f)
                lineTo(size.x / 2f, size.y * 0.2f)
            }
            gesture(swipe, 300) { _ ->
                main.postDelayed({ fillPhoneLock(prefs, secret, finish) }, 1000)
            }
        }, 800)
    }

    private fun fillPhoneLock(prefs: Prefs, secret: String, finish: (Reply) -> Unit) {
        val pkg = currentPackage()
        if (!isPhoneLocked()) return finish(Reply("ফোন খুলে গেছে বস।", Emotion.HAPPY, Next.STANDBY))
        if (pkg != null && "systemui" !in pkg && "keyguard" !in pkg) {
            return finish(Reply("লক স্ক্রিনটা চিনতে পারলাম না, তাই কিছু বসাইনি।", Emotion.SAD))
        }
        fun verify() {
            main.postDelayed({
                if (!isPhoneLocked()) {
                    prefs.phoneUnlockFails = 0
                    finish(Reply("ফোন আনলক করে দিলাম।", Emotion.HAPPY, Next.STANDBY))
                } else {
                    prefs.phoneUnlockFails = prefs.phoneUnlockFails + 1
                    if (prefs.phoneUnlockFails >= 2) {
                        prefs.phoneUnlockEnabled = false
                        finish(Reply("দুবার খুলল না, তাই লকআউট এড়াতে ফোন আনলক বন্ধ করে দিলাম। সেটিংসে মিলিয়ে দেখো।", Emotion.SAD))
                    } else {
                        finish(Reply("ফোন খুলল না। সেভ করা লক আর অবস্থান মিলিয়ে দেখো।", Emotion.SAD))
                    }
                }
            }, 1800)
        }
        if (prefs.phoneUnlockType == "PIN") {
            enterPin(secret) { r -> if (r.emotion == Emotion.SAD) finish(r) else verify() }
        } else {
            val dots = patternDots(prefs, true)
            if (!dotsOnScreen(dots)) return finish(Reply("স্ক্রিন ঘোরানো আছে, তাই চাপলাম না।", Emotion.SAD))
            val path = patternPath(secret, dots)
            gesture(path, (prefs.patternStepMs * (secret.length - 1)).toLong()) { ok ->
                if (ok) verify() else finish(Reply("প্যাটার্নটা আঁকতে পারলাম না।", Emotion.SAD))
            }
        }
    }

    /** সেটিংসের Test Unlock: অনুশীলনের পর্দায় সেভ করা প্যাটার্ন এঁকে মিলিয়ে দেখে; আসল লক ছোঁয় না */
    fun testPhonePattern(done: (String) -> Unit) {
        val prefs = Prefs(this)
        if (busy) return done("আরেকটা কাজ চলছে।")
        val secret = prefs.phoneSecret() ?: return done("আগে প্যাটার্ন বা PIN সেভ করো।")
        if (prefs.phoneUnlockType == "PIN") {
            return done("PIN সেভ আছে (${BanglaBrain.toBnDigits(secret.length.toString())} অঙ্ক)। আঁকার পরীক্ষা শুধু প্যাটার্নে হয়।")
        }
        removeOverlay()
        val dots = patternDots(prefs, false)
        if (!dotsOnScreen(dots)) return done("ফোন সোজা করে ধরো, অথবা অবস্থান আর চওড়া কমাও।")
        val view = PatternTestView(this, dots)
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        )
        if (Build.VERSION.SDK_INT >= 30) params.fitInsetsTypes = 0
        try {
            windowManager.addView(view, params)
        } catch (e: Exception) {
            return done("পরীক্ষার পর্দা খুলতে পারলাম না।")
        }
        overlay = view
        busy = true
        fun close(message: String) {
            busy = false
            if (overlay === view) removeOverlay()
            done(message)
        }
        main.postDelayed({
            gesture(patternPath(secret, dots), (prefs.patternStepMs * (secret.length - 1)).toLong()) { ok ->
                main.postDelayed({
                    val expected = BanglaBrain.expandPattern(secret)
                    close(
                        if (ok && view.hits == expected) "পরীক্ষা সফল: সব বিন্দু ঠিক ক্রমে আঁকা হয়েছে। আসল লক-স্ক্রিনে অবস্থান মেলে কি না আলাদা করে দেখো।"
                        else "পরীক্ষা ব্যর্থ। গতি একটু কমিয়ে আবার চেষ্টা করো।"
                    )
                }, 1500)
            }
        }, 700)
    }

    /** ৯টা বিন্দু আর আঙুলের দাগ আঁকে, কোন বিন্দু ছোঁয়া হলো মনে রাখে */
    private class PatternTestView(context: Context, private val dots: List<Pair<Float, Float>>) : View(context) {
        var hits = ""
            private set
        private val trail = Path()
        private val offset = IntArray(2)
        private val density = resources.displayMetrics.density
        private val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
        private val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(233, 30, 140)
            style = Paint.Style.STROKE
            strokeWidth = 6f * density
        }

        override fun onTouchEvent(event: MotionEvent): Boolean {
            val x = event.rawX
            val y = event.rawY
            getLocationOnScreen(offset)
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    hits = ""
                    trail.reset()
                    trail.moveTo(x - offset[0], y - offset[1])
                    mark(x, y)
                }
                MotionEvent.ACTION_MOVE, MotionEvent.ACTION_UP -> {
                    val dx = x - event.x
                    val dy = y - event.y
                    var lastX = x
                    var lastY = y
                    for (h in 0 until event.historySize) {
                        lastX = event.getHistoricalX(h) + dx
                        lastY = event.getHistoricalY(h) + dy
                        mark(lastX, lastY)
                        trail.lineTo(lastX - offset[0], lastY - offset[1])
                    }
                    mark(x, y)
                    trail.lineTo(x - offset[0], y - offset[1])
                }
            }
            invalidate()
            return true
        }

        /** দুই নমুনার মাঝের বিন্দুও ধরা পড়ে, তাই আগের অবস্থান থেকে ছোট ধাপে হাঁটি */
        private var prevX = Float.NaN
        private var prevY = Float.NaN

        private fun mark(x: Float, y: Float) {
            val fromX = if (hits.isEmpty() || prevX.isNaN()) x else prevX
            val fromY = if (hits.isEmpty() || prevY.isNaN()) y else prevY
            val radius = (dots[1].first - dots[0].first) * 0.25f
            for (step in 1..40) {
                val px = fromX + (x - fromX) * step / 40f
                val py = fromY + (y - fromY) * step / 40f
                dots.forEachIndexed { i, d ->
                    val c = ('1' + i)
                    if (hits.indexOf(c) < 0 && kotlin.math.hypot(px - d.first, py - d.second) <= radius) hits += c
                }
            }
            prevX = x
            prevY = y
        }

        override fun onDraw(canvas: Canvas) {
            canvas.drawColor(Color.argb(235, 10, 10, 20))
            getLocationOnScreen(offset)
            dots.forEach { canvas.drawCircle(it.first - offset[0], it.second - offset[1], 10f * density, dotPaint) }
            canvas.drawPath(trail, linePaint)
        }
    }

    // ---------------- PIN বসানো ----------------

    private fun enterPin(pin: String, finish: (Reply) -> Unit) {
        val done = Reply("লক খোলার PIN বসিয়ে দিলাম।", Emotion.HAPPY, Next.STANDBY)

        // শুধু পাসওয়ার্ড ঘরেই লেখা হয়, অন্য কোনো ঘরে নয়
        val field = nodes().firstOrNull { it.isPassword && it.isEditable && it.isVisibleToUser }
        if (field != null) {
            val args = Bundle().apply {
                putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, pin)
            }
            field.performAction(AccessibilityNodeInfo.ACTION_FOCUS)
            if (!field.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)) {
                return finish(Reply("পাসওয়ার্ড ঘরে লিখতে দিচ্ছে না।", Emotion.SAD))
            }
            main.postDelayed({
                if (!pressConfirm() && Build.VERSION.SDK_INT >= 30) {
                    field.performAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_IME_ENTER.id)
                }
                finish(done)
            }, 400)
            return
        }

        val digits = BanglaBrain.toAsciiDigits(pin)
        if (digits.all { it in '0'..'9' } && keypad().size >= 9) {
            pressDigit(digits, 0, finish, done)
        } else {
            finish(Reply("PIN বসানোর ঘর বা কিপ্যাড খুঁজে পেলাম না।", Emotion.SAD))
        }
    }

    private fun label(node: AccessibilityNodeInfo): String =
        (node.text ?: node.contentDescription)?.toString()?.trim() ?: ""

    private fun keypad(): Map<Char, AccessibilityNodeInfo> {
        val keys = mutableMapOf<Char, AccessibilityNodeInfo>()
        nodes().filter { it.isVisibleToUser }.forEach { node ->
            val text = BanglaBrain.toAsciiDigits(label(node))
            // "2" বা "2 ABC" দুটোই ধরা হয়
            if (text.matches(Regex("\\d(\\s+[A-Za-z]+)?"))) keys.putIfAbsent(text[0], node)
        }
        return keys
    }

    private fun bounds(node: AccessibilityNodeInfo): Rect {
        val r = Rect()
        node.getBoundsInScreen(r)
        return r
    }

    /**
     * node নিজে বা তার উপরের parents (সর্বোচ্চ parents স্তর) থেকে প্রথম ক্লিক-করা-যায় এমনটায় ACTION_CLICK দেয়।
     * পুরো স্ক্রিন জোড়া কোনো বড় container-এ চাপে না। কিছুতেই না হলে node-এর দৃশ্যমান অংশের
     * ঠিক মাঝখানে আঙুলের ট্যাপ (dispatchGesture) পাঠায়।
     */
    /** node বা তার উপরের parents স্তর পর্যন্ত প্রথম ক্লিক-করা-যায় এমনটায় ACTION_CLICK; পুরো স্ক্রিন জোড়া container বাদ */
    private fun performClick(node: AccessibilityNodeInfo, parents: Int): Boolean = try {
        val size = screenSize()
        val maxArea = size.x.toLong() * size.y * 85 / 100
        var target: AccessibilityNodeInfo? = node
        var level = 0
        var clicked = false
        while (!clicked && target != null && level <= parents) {
            val t = target
            val r = bounds(t)
            val tooBig = level > 0 && r.width().toLong() * r.height() > maxArea
            if (!tooBig && t.isClickable && t.performAction(AccessibilityNodeInfo.ACTION_CLICK)) clicked = true
            target = t.parent
            level++
        }
        clicked
    } catch (e: Exception) {
        false
    }

    /** node-এর দৃশ্যমান অংশের ঠিক মাঝখানে আঙুলের ট্যাপ (dispatchGesture) */
    private fun tapCenter(node: AccessibilityNodeInfo, after: (Boolean) -> Unit) {
        val size = screenSize()
        val r = bounds(node)
        // স্ক্রিনের বাইরে বেরিয়ে থাকা অংশ বাদ দিয়ে শুধু যেটুকু দেখা যায় তার মাঝখানে
        if (!r.intersect(0, 0, size.x, size.y) || r.isEmpty) return after(false)
        val path = Path()
        path.moveTo(r.exactCenterX(), r.exactCenterY())
        path.lineTo(r.exactCenterX() + 1, r.exactCenterY())
        gesture(path, 60, after)
    }

    /** আগে ACTION_CLICK (parents স্তর উপর পর্যন্ত), না হলে মাঝখানে ট্যাপ */
    private fun tap(node: AccessibilityNodeInfo, parents: Int = 2, after: (Boolean) -> Unit) {
        if (performClick(node, parents)) return after(true)
        tapCenter(node, after)
    }

    private fun pressDigit(pin: String, index: Int, finish: (Reply) -> Unit, done: Reply) {
        if (index >= pin.length) {
            main.postDelayed({
                pressConfirm()
                finish(done)
            }, 300)
            return
        }
        val key = keypad()[pin[index]]
            ?: return finish(
                if (index > 0) Reply("কিপ্যাড সরে গেছে, তাই থামলাম।")
                else Reply("কিপ্যাডের বোতাম পেলাম না।", Emotion.SAD)
            )
        tap(key) { ok ->
            if (ok) main.postDelayed({ pressDigit(pin, index + 1, finish, done) }, 250)
            else finish(Reply("বোতাম চাপতে পারলাম না।", Emotion.SAD))
        }
    }

    private fun pressConfirm(): Boolean {
        val words = listOf("ok", "okay", "enter", "unlock", "done", "confirm", "ঠিক আছে", "আনলক", "নিশ্চিত")
            .map { BanglaBrain.norm(it) }
        val button = nodes().firstOrNull {
            it.isVisibleToUser && it.isClickable && BanglaBrain.norm(label(it)) in words
        } ?: return false
        return button.performAction(AccessibilityNodeInfo.ACTION_CLICK)
    }

    // ---------------- অপেক্ষা করে খোঁজা ----------------

    fun isBusy() = busy

    /**
     * STOP / Take-Over: চলমান সব স্বয়ংক্রিয় ধাপ (হোয়াটসঅ্যাপ, টাইপ, ক্লিক, স্ক্রল, রেকর্ডার, হাইলাইট) এখনই বাতিল।
     * বাকি থাকা কলব্যাক আর ডাকা হয় না, তাই এই কাজের "শেষ" উত্তর আসবে না।
     */
    fun cancelAutomation() {
        main.removeCallbacksAndMessages(null)
        busy = false
        removeHighlight()
        if (overlay != null) removeOverlay()
    }

    // ---------------- স্ক্রিন-গাইড: বোতাম হাইলাইট ----------------

    /** স্ক্রিনে ক্লিক-করা-যায় এমন বোতাম/লেখার নাম (পাসওয়ার্ড, টাইপের ঘর বাদ), সর্বোচ্চ ৬০টা। AI-কে দেওয়ার আগে Commands ঢেকে নেয় */
    fun clickableLabels(limit: Int = 60): List<String> {
        val out = LinkedHashSet<String>()
        for (n in walk()) {
            if (!n.isVisibleToUser || n.isPassword || n.isEditable) continue
            if (!(n.isClickable || hasClickableAncestor(n))) continue
            val label = (n.text ?: n.contentDescription)?.toString()?.replace(Regex("\\s+"), " ")?.trim().orEmpty()
            if (label.length in 2..40) out.add(label)
            if (out.size >= limit) break
        }
        return out.toList()
    }

    /**
     * query-র সাথে মেলে এমন বোতাম/লেখার চারপাশে কয়েক সেকেন্ডের জন্য স্পন্দিত রিং আঁকে (ক্লিক করে না)।
     * ওভারলে ছোঁয়া আটকায় না, তাই ব্যবহারকারী নিজেই চাপতে পারে। পাওয়া গেলে ঠিক লেখাটা ফেরত, নইলে null।
     */
    fun highlightTarget(query: String): String? {
        if (currentPackage() == packageName) return null
        val hit = findHits(query).firstOrNull() ?: return null
        val rect = Rect(bounds(clickContainer(hit.node) ?: hit.node))
        if (rect.isEmpty) return null
        showRing(rect)
        return BanglaBrain.shortTitle(hit.text)
    }

    private fun showRing(r: Rect) {
        removeHighlight()
        val view = RingView(this, RectF(r))
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        )
        if (Build.VERSION.SDK_INT >= 28) {
            params.layoutInDisplayCutoutMode =
                WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
        }
        if (Build.VERSION.SDK_INT >= 30) params.fitInsetsTypes = 0
        try {
            windowManager.addView(view, params)
            highlight = view
            main.postDelayed({ removeHighlight() }, 7000)
        } catch (e: Exception) {
            highlight = null
        }
    }

    private fun removeHighlight() {
        val v = highlight ?: return
        highlight = null
        (v as? RingView)?.stop()
        try {
            windowManager.removeView(v)
        } catch (e: Exception) {
        }
    }

    /** স্পন্দিত গোলাপি রিং; ছোঁয়া নেয় না */
    private class RingView(context: Context, private val target: RectF) : View(context) {
        private var phase = 0f
        private val density = resources.displayMetrics.density
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 4f * density
        }
        private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        private val animator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 1100
            repeatCount = ValueAnimator.INFINITE
            interpolator = LinearInterpolator()
            addUpdateListener {
                phase = it.animatedValue as Float
                invalidate()
            }
        }

        override fun onAttachedToWindow() {
            super.onAttachedToWindow()
            animator.start()
        }

        fun stop() {
            animator.cancel()
        }

        override fun onDetachedFromWindow() {
            animator.cancel()
            super.onDetachedFromWindow()
        }

        override fun onDraw(canvas: Canvas) {
            val grow = (6f + 14f * phase) * density
            val alpha = (255 * (1f - phase * 0.7f)).toInt()
            val rr = RectF(target.left - grow, target.top - grow, target.right + grow, target.bottom + grow)
            val corner = 18f * density
            fill.color = Color.argb(40, 233, 30, 140)
            canvas.drawRoundRect(RectF(target.left - 4 * density, target.top - 4 * density, target.right + 4 * density, target.bottom + 4 * density), corner, corner, fill)
            paint.color = Color.argb(alpha, 233, 30, 140)
            canvas.drawRoundRect(rr, corner + grow * 0.5f, corner + grow * 0.5f, paint)
            paint.color = Color.argb(255, 255, 255, 255)
            val inner = RectF(target.left - 4 * density, target.top - 4 * density, target.right + 4 * density, target.bottom + 4 * density)
            paint.strokeWidth = 2f * density
            canvas.drawRoundRect(inner, corner, corner, paint)
            paint.strokeWidth = 4f * density
        }
    }

    fun foregroundPackage(): String? = currentPackage()

    /** check কিছু পেলে (বা সময় শেষ হলে null নিয়ে) after ডাকে */
    private fun <T : Any> waitFor(timeoutMs: Long, check: () -> T?, after: (T?) -> Unit) {
        val deadline = SystemClock.uptimeMillis() + timeoutMs
        fun poll() {
            val found = try {
                check()
            } catch (e: Exception) {
                null
            }
            when {
                found != null -> after(found)
                SystemClock.uptimeMillis() >= deadline -> after(null)
                else -> main.postDelayed({ poll() }, 400)
            }
        }
        poll()
    }

    /** পড়ার ক্রমে (উপর থেকে নিচে) সব ভিউ */
    private fun walk(limit: Int = 1500): List<AccessibilityNodeInfo> {
        val out = ArrayList<AccessibilityNodeInfo>()
        fun visit(node: AccessibilityNodeInfo, depth: Int) {
            if (out.size >= limit || depth > 60) return
            out.add(node)
            val count = try { node.childCount } catch (e: Exception) { 0 }
            for (i in 0 until count) {
                val child = childOf(node, i) ?: continue
                visit(child, depth + 1)
            }
        }
        root()?.let { visit(it, 0) }
        return out
    }

    /** স্ক্রিনে দেখা যাচ্ছে এমন লেখা। পাসওয়ার্ড আর টাইপ করার ঘর বাদ। */
    fun screenLines(): List<String> = walk()
        .filter { it.isVisibleToUser && !it.isPassword && !it.isEditable }
        .mapNotNull { (it.text ?: it.contentDescription)?.toString() }

    /** দৃশ্যমান সব লেখা (text আর contentDescription দুটোই), উপর থেকে নিচে, বাঁ থেকে ডানে। পাসওয়ার্ড আর টাইপের ঘর বাদ। */
    private fun screenLabels(): List<String> = walk()
        .filter { it.isVisibleToUser && !it.isPassword && !it.isEditable }
        .flatMap { n ->
            listOfNotNull(n.text?.toString(), n.contentDescription?.toString())
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .map { bounds(n) to it }
        }
        .sortedWith(compareBy({ it.first.top }, { it.first.left }))
        .map { it.second }

    /**
     * স্ক্রিনের উপর থেকে নিচে দেখা যাচ্ছে এমন প্রধান শিরোনাম/আইটেম (সর্বোচ্চ limit টা)।
     * পাসওয়ার্ড আর টাইপ করার ঘর বাদ, সংখ্যা-চিহ্ন আর পুনরাবৃত্তিও বাদ। লেখা শুধু ফোনেই থাকে, কোথাও পাঠানো হয় না।
     */
    fun visibleTexts(limit: Int = 5): List<String> = BanglaBrain.cleanScreenItems(screenLabels(), limit)

    /** স্ক্রিনের তথ্য পড়া যাচ্ছে কি না (rootInActiveWindow আছে কি) */
    fun screenReady(): Boolean = root() != null

    private fun isYouTube(pkg: String?) = pkg == "com.google.android.youtube"

    /**
     * সামনের অ্যাপের নাম আর স্ক্রিনের প্রধান আইটেম। ইউটিউবে কার্ডের contentDescription থেকে ভিডিওর
     * পরিষ্কার নাম (সময়/ভিউ/চ্যানেল বাদ) আর মেনুর লেখা (Home, Shorts, Subscribe ...) বাদ। পড়া না গেলে null।
     */
    fun screenSnapshot(): ScreenSnapshot? {
        val root = root() ?: return null
        val pkg = root.packageName?.toString()
        val labels = screenLabels()
        val home = pkg != null && pkg == homePackage()
        val appName = when {
            home -> "হোম স্ক্রিন"
            else -> foregroundAppLabel() ?: "এই অ্যাপ"
        }
        if (isYouTube(pkg)) {
            // "প্রথম/দ্বিতীয়" ক্লিকে যে কার্ডগুলো গোনা হয়, শিরোনামও সেই কার্ড থেকেই: বিজ্ঞাপন আর উপরের চিপ বাদ
            val fromCards = cards()
                .mapNotNull { BanglaBrain.pickCardTitle(deepLabels(it, 40)) }
                .distinct()
                .take(3)
            if (fromCards.isNotEmpty()) return ScreenSnapshot(appName, true, false, fromCards)
            val videos = BanglaBrain.cleanVideoTitles(labels, 3)
            if (videos.isNotEmpty()) return ScreenSnapshot(appName, true, false, videos)
            return ScreenSnapshot(appName, false, false, BanglaBrain.cleanYouTubeItems(labels, 5))
        }
        return ScreenSnapshot(appName, false, home, BanglaBrain.cleanScreenItems(labels, 5))
    }

    /**
     * স্ক্রিনের প্রধান ৩-৫টা আইটেম কমা দিয়ে জুড়ে (ইউটিউবে ভিডিওর নাম)।
     * পড়া না গেলে বা কিছু না পেলে কারণ বুঝিয়ে বলে।
     */
    fun describeScreen(): String {
        val snap = screenSnapshot()
            ?: return "এই মুহূর্তে স্ক্রিনের তথ্য পাচ্ছি না। স্ক্রিন বদলাচ্ছে বা ফোনটা পড়তে দিচ্ছে না, একটু পরে আবার বলো।"
        val cleaned = snap.items.filterNot { item ->
            val n = BanglaBrain.norm(item)
            n.length < 2 || listOf("sponsored", "বিজ্ঞাপন", "ad choices", "skip ad", "subscribe", "cookie", "accept all", "sign in", "log in", "reels", "shorts shelf").any { n == it || n.startsWith("$it ") }
        }.distinct().take(6)
        return if (cleaned.isEmpty()) "বিজ্ঞাপন বা অপ্রয়োজনীয় অংশ বাদ দিয়ে পড়ার মতো মূল লেখা পেলাম না।" else cleaned.joinToString(", ")
    }

    /** দৃশ্যমান বোতাম/লেখার অবস্থান হাইলাইট করে hands-free নির্দেশনা দেয়। */
    fun whereToClick(query: String = ""): String {
        val root = root() ?: return "স্ক্রিন পড়তে পারছি না। আগে অ্যাক্সেসিবিলিটি অনুমতি চালু করো।"
        val wanted = BanglaBrain.norm(query)
        val found = mutableListOf<Pair<String, Rect>>()
        fun visit(node: AccessibilityNodeInfo?, depth: Int) {
            if (node == null || depth > 18 || found.size >= 40) return
            val label = listOfNotNull(node.text?.toString(), node.contentDescription?.toString()).joinToString(" ").trim()
            val norm = BanglaBrain.norm(label)
            if (label.isNotBlank() && (wanted.isBlank() || norm.contains(wanted) || wanted.contains(norm)) && (node.isClickable || node.isFocusable)) {
                val bounds = Rect(); node.getBoundsInScreen(bounds); if (!bounds.isEmpty) found.add(label.take(50) to bounds)
            }
            for (i in 0 until node.childCount) visit(childOf(node, i), depth + 1)
        }
        visit(root, 0)
        val target = found.firstOrNull() ?: return "যে বোতামটি খুঁজছ, সেটি স্ক্রিনে পাচ্ছি না।"
        showRing(target.second)
        return "${target.first} বোতামটি ${BanglaBrain.toBnDigits(target.second.centerY().toString())} উচ্চতায় হাইলাইট করেছি।"
    }

    /** সামনের অ্যাপের নাম: পরিচিত হলে YouTube/WhatsApp/Facebook/Chrome-এর মতো নাম, নইলে ফোনের লেবেল; না জানলে null */
    @Suppress("DEPRECATION")
    fun foregroundAppLabel(): String? {
        val pkg = currentPackage() ?: return null
        BanglaBrain.knownAppName(pkg)?.let { return it }
        return try {
            packageManager.getApplicationLabel(packageManager.getApplicationInfo(pkg, 0)).toString()
        } catch (e: Exception) {
            null
        }
    }

    private fun top(node: AccessibilityNodeInfo): Int {
        val r = Rect()
        node.getBoundsInScreen(r)
        return r.top
    }

    // ---------------- ব্যাকগ্রাউন্ড অ্যাপ ক্লিয়ার ----------------

    private val clearIds = listOf("clear_all", "clearanimview", "btn_clear_all")
    private val clearWords = listOf(
        "clear all", "close all", "dismiss all", "সব মুছুন", "সব বন্ধ করুন", "সব সাফ করুন",
        "সবগুলো মুছুন", "সবগুলো বন্ধ করুন", "সব মুছে ফেলুন"
    ).map { BanglaBrain.norm(it) }

    private fun findClearAll(): AccessibilityNodeInfo? = nodes().firstOrNull { n ->
        val id = n.viewIdResourceName?.lowercase() ?: ""
        n.isVisibleToUser && (clearIds.any { it in id } || BanglaBrain.norm(label(n)) in clearWords)
    }

    fun clearRecents(done: (Reply) -> Unit) {
        if (busy) return done(Reply("একটু দাঁড়াও, আরেকটা কাজ চলছে।"))
        if (!performGlobalAction(GLOBAL_ACTION_RECENTS)) {
            return done(Reply("ফোন রিসেন্ট অ্যাপের স্ক্রিন খুলতে দিল না।", Emotion.SAD))
        }
        busy = true
        val finish: (Reply) -> Unit = {
            busy = false
            done(it)
        }
        main.postDelayed({
            waitFor(2500, { findClearAll() }) { button ->
                if (button == null) {
                    finish(
                        Reply(
                            "রিসেন্ট স্ক্রিনে ক্লিয়ার-অল বোতাম পেলাম না। হয়তো কোনো অ্যাপ খোলা নেই, " +
                                "বা এই ফোন বোতামটা পড়তে দেয় না। তাই কিছু ক্লিয়ার করিনি।", Emotion.SAD
                        )
                    )
                } else {
                    tap(button) { ok ->
                        finish(
                            if (ok) Reply("ব্যাকগ্রাউন্ডের সব অ্যাপ আমি ক্লিয়ার করে দিয়েছি বস!", Emotion.HAPPY)
                            else Reply("ক্লিয়ার-অল বোতামটা চাপতে পারলাম না।", Emotion.SAD)
                        )
                    }
                }
            }
        }, 700)
    }

    // ---------------- হোয়াটসঅ্যাপে মেসেজ ----------------

    private val waPackages = listOf("com.whatsapp", "com.whatsapp.w4b")
    private val sendWords = listOf("send", "পাঠান", "পাঠাও").map { BanglaBrain.norm(it) }

    fun whatsAppPackage(): String? =
        waPackages.firstOrNull { packageManager.getLaunchIntentForPackage(it) != null }

    private fun isMessageBox(n: AccessibilityNodeInfo): Boolean {
        if (!n.isEditable || !n.isVisibleToUser) return false
        val id = n.viewIdResourceName?.lowercase() ?: ""
        val hint = BanglaBrain.norm(n.hintText?.toString() ?: "")
        return id.endsWith(":id/entry") || hint.contains("message") ||
            hint.contains(BanglaBrain.norm("মেসেজ")) || hint.contains(BanglaBrain.norm("বার্তা"))
    }

    private fun findSearch(): AccessibilityNodeInfo? {
        val words = listOf("search", "সার্চ", "খুঁজুন", "অনুসন্ধান").map { BanglaBrain.norm(it) }
        return nodes().firstOrNull { n ->
            if (!n.isVisibleToUser || n.isEditable) return@firstOrNull false
            val id = n.viewIdResourceName?.lowercase() ?: ""
            val l = BanglaBrain.norm(label(n))
            "search" in id || (l.length <= 40 && words.any { l.contains(it) })
        }
    }

    private fun findSearchField(): AccessibilityNodeInfo? =
        nodes().firstOrNull { it.isEditable && it.isVisibleToUser && !isMessageBox(it) }

    private fun findContact(name: String): AccessibilityNodeInfo? {
        val target = BanglaBrain.norm(name)
        val rows = nodes().filter { it.isVisibleToUser && !it.isEditable && !it.isPassword }
        val exact = rows.filter { BanglaBrain.norm(label(it)) == target }
        val loose = rows.filter {
            val l = BanglaBrain.norm(label(it))
            l.contains(target) && l.length <= target.length + 25
        }
        return exact.ifEmpty { loose }.minByOrNull { top(it) }
    }

    private fun findSend(): AccessibilityNodeInfo? = nodes().firstOrNull { n ->
        val id = n.viewIdResourceName?.lowercase() ?: ""
        n.isVisibleToUser && !n.isEditable &&
            (id.endsWith(":id/send") || BanglaBrain.norm(label(n)) in sendWords)
    }

    /** টাইপ সম্পন্ন হলে নির্দিষ্ট বোতাম/লেবেল খুঁজে চাপার নিরাপদ ধারাবাহিক helper। */
    fun typeAndClick(text: String, target: String, done: (Reply) -> Unit) {
        typeText(text) { typed ->
            if (typed.emotion == Emotion.SAD) done(typed)
            else findAndClick(target, 1) { result -> done(result.reply) }
        }
    }

    private fun setText(node: AccessibilityNodeInfo, text: String): Boolean {
        val args = Bundle().apply {
            putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, text)
        }
        node.performAction(AccessibilityNodeInfo.ACTION_FOCUS)
        return node.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)
    }

    /**
     * প্রতিটা ধাপ যাচাই করে এগোয়। কোনো ধাপ না মিললে থামে, আর বলে মেসেজ যায়নি।
     * "পাঠানো হয়েছে" বলা হয় শুধু বক্স খালি হয়ে যাওয়া দেখে।
     */
    fun sendWhatsApp(name: String, message: String, done: (Reply) -> Unit) {
        if (busy) return done(Reply("একটু দাঁড়াও, আরেকটা কাজ চলছে।"))
        val pkg = whatsAppPackage()
            ?: return done(Reply("এই ফোনে হোয়াটসঅ্যাপ খুঁজে পেলাম না।", Emotion.SAD))
        busy = true
        VoiceService.instance?.setBubbleVisible(false)
        val finish: (Reply) -> Unit = {
            busy = false
            VoiceService.instance?.setBubbleVisible(true)
            done(it)
        }
        fun fail(why: String) =
            finish(Reply("$why তাই কোনো মেসেজ পাঠাইনি।", Emotion.SAD))

        if (!AppLauncher.launch(this, pkg)) return fail("হোয়াটসঅ্যাপ খুলতে পারলাম না।")

        waitFor(9000, { if (currentPackage() == pkg) true else null }) { opened ->
            if (opened == null) return@waitFor fail("হোয়াটসঅ্যাপ সামনে আসেনি।")
            main.postDelayed({
                waOpenSearch(false) { search ->
                    if (search == null) return@waOpenSearch fail("সার্চ বোতাম পেলাম না।")
                    val typeName = {
                        waitFor(3000, { findSearchField() }) { field ->
                            if (field == null) return@waitFor fail("সার্চের ঘর খুলল না।")
                            if (!setText(field, name)) return@waitFor fail("সার্চে নাম লিখতে পারলাম না।")
                            main.postDelayed({ waPickContact(name, message, ::fail, finish) }, 1500)
                        }
                    }
                    if (search.isEditable) typeName()
                    else tap(search) { ok ->
                        if (ok) typeName() else fail("সার্চ বোতাম চাপতে পারলাম না।")
                    }
                }
            }, 800)
        }
    }

    private fun waOpenSearch(retry: Boolean, after: (AccessibilityNodeInfo?) -> Unit) {
        waitFor(5000, { findSearch() ?: findSearchField() }) { found ->
            if (found != null || retry) {
                after(found)
            } else {
                // হয়তো কোনো চ্যাটের ভেতরে আছি, একধাপ পিছনে গিয়ে আবার চেষ্টা
                performGlobalAction(GLOBAL_ACTION_BACK)
                main.postDelayed({ waOpenSearch(true, after) }, 900)
            }
        }
    }

    private fun waPickContact(
        name: String,
        message: String,
        fail: (String) -> Unit,
        finish: (Reply) -> Unit
    ) {
        waitFor(5000, { findContact(name) }) { contact ->
            if (contact == null) {
                return@waitFor fail("\"$name\" নামে কোনো চ্যাট বা কনট্যাক্ট পেলাম না।")
            }
            tap(contact) { ok ->
                if (!ok) return@tap fail("চ্যাটটা খুলতে পারলাম না।")
                waitFor(6000, { nodes().firstOrNull { isMessageBox(it) } }) { box ->
                    if (box == null) {
                        return@waitFor fail("চ্যাট খুলেছে কিনা নিশ্চিত হতে পারিনি।")
                    }
                    val target = BanglaBrain.norm(name)
                    val header = nodes().any {
                        it.isVisibleToUser && !it.isEditable &&
                            BanglaBrain.norm(label(it)).contains(target)
                    }
                    if (!header) return@waitFor fail("ঠিক ব্যক্তির চ্যাট খুলেছে কিনা নিশ্চিত হতে পারিনি।")
                    if (!setText(box, message)) return@waitFor fail("মেসেজ লিখতে পারলাম না।")
                    main.postDelayed({ waPressSend(name, message, finish) }, 500)
                }
            }
        }
    }

    private fun waPressSend(name: String, message: String, finish: (Reply) -> Unit) {
        waitFor(3000, { findSend() }) { send ->
            if (send == null) {
                return@waitFor finish(
                    Reply(
                        "মেসেজ লিখেছি, কিন্তু পাঠানোর বোতাম পেলাম না। পাঠানো হয়নি, " +
                            "চ্যাটে গিয়ে নিজে চাপো।", Emotion.SAD
                    )
                )
            }
            tap(send) { ok ->
                if (!ok) {
                    return@tap finish(
                        Reply("পাঠানোর বোতাম চাপতে পারলাম না। মেসেজ পাঠানো হয়নি।", Emotion.SAD)
                    )
                }
                main.postDelayed({
                    waitFor(2500, {
                        val box = nodes().firstOrNull { isMessageBox(it) }
                        if (box != null && box.text?.toString()?.contains(message) != true) true else null
                    }) { cleared ->
                        finish(
                            if (cleared != null) {
                                Reply("বস, অলরেডি $name-এর কাছে মেসেজ পাঠানো হয়ে গেছে!", Emotion.HAPPY)
                            } else {
                                Reply(
                                    "পাঠানোর বোতাম চাপলাম, কিন্তু মেসেজ গেছে কিনা নিশ্চিত না। " +
                                        "চ্যাটটা একবার দেখে নাও।"
                                )
                            }
                        )
                    }
                }, 900)
            }
        }
    }

    // ---------------- স্ক্রিনের যেকোনো লেখা/ভিডিও/বোতামে ক্লিক ----------------

    private class Hit(
        val node: AccessibilityNodeInfo,
        val text: String,
        val tier: Int,
        val clickable: Boolean
    )

    /** node বা তার ৫ স্তর উপরের প্রথম ক্লিক-করা-যায় এমন container (পুরো স্ক্রিন জোড়া বাদ); না থাকলে null */
    private fun clickContainer(node: AccessibilityNodeInfo, parents: Int = 5): AccessibilityNodeInfo? {
        val size = screenSize()
        val maxArea = size.x.toLong() * size.y * 85 / 100
        var t: AccessibilityNodeInfo? = node
        var level = 0
        while (t != null && level <= parents) {
            val r = bounds(t)
            if (t.isClickable && (level == 0 || r.width().toLong() * r.height() <= maxArea)) return t
            t = t.parent
            level++
        }
        return null
    }

    /** node বা তার ৫ স্তর উপর পর্যন্ত parent-এর মধ্যে ক্লিক-করা-যায় এমন কিছু আছে কি */
    private fun hasClickableAncestor(node: AccessibilityNodeInfo): Boolean {
        val size = screenSize()
        val maxArea = size.x.toLong() * size.y * 85 / 100
        var t: AccessibilityNodeInfo? = node
        var level = 0
        while (t != null && level <= 5) {
            val r = bounds(t)
            if (t.isClickable && (level == 0 || r.width().toLong() * r.height() <= maxArea)) return true
            t = t.parent
            level++
        }
        return false
    }

    /** node আর তার ভেতরের কয়েকটা ভিউয়ের লেখা জুড়ে (ছোট হাতের, নরমালাইজড) */
    private fun deepText(node: AccessibilityNodeInfo, maxNodes: Int = 12): String {
        val parts = ArrayList<String>()
        var count = 0
        fun visit(n: AccessibilityNodeInfo) {
            if (count++ >= maxNodes) return
            label(n).takeIf { it.isNotEmpty() }?.let { parts.add(it) }
            for (i in 0 until n.childCount) childOf(n, i)?.let { visit(it) }
        }
        visit(node)
        return BanglaBrain.norm(parts.joinToString(" "))
    }

    /** node আর তার ভেতরের ভিউগুলোর text ও contentDescription (node-এর নিজেরটা আগে), পাসওয়ার্ড বাদ */
    private fun deepLabels(node: AccessibilityNodeInfo, maxNodes: Int = 40): List<String> {
        val out = ArrayList<String>()
        var count = 0
        fun visit(n: AccessibilityNodeInfo) {
            if (count++ >= maxNodes || n.isPassword) return
            n.text?.toString()?.trim()?.takeIf { it.isNotEmpty() }?.let { out.add(it) }
            n.contentDescription?.toString()?.trim()?.takeIf { it.isNotEmpty() }?.let { out.add(it) }
            for (i in 0 until n.childCount) childOf(n, i)?.let { visit(it) }
        }
        visit(node)
        return out
    }

    /** ক্লিকের আগের স্ক্রিনের লেখার ছাপ */
    private fun screenKeys(): Set<Int> = nodes(800)
        .filter { it.isVisibleToUser }
        .flatMap { listOfNotNull(it.text?.toString(), it.contentDescription?.toString()) }
        .map { it.hashCode() }
        .toSet()

    private fun screenChanged(pkg: String?, before: Set<Int>): Boolean {
        if (currentPackage() != pkg) return true
        val now = screenKeys()
        if (before.isEmpty() && now.isEmpty()) return false
        val common = before.intersect(now).size
        return common.toDouble() / maxOf(before.size, now.size) < 0.85
    }

    /** text আর contentDescription দুটোতেই query খোঁজা; ক্লিক-করা-যায় এমনগুলো আগে, তারপর ভালো মিল, তারপর উপরেরগুলো */
    private fun findHits(query: String): List<Hit> {
        val hits = ArrayList<Hit>()
        for (n in nodes(1500)) {
            if (!n.isVisibleToUser || n.isPassword) continue
            var best: Int? = null
            var bestText = ""
            for (s in listOfNotNull(n.text?.toString(), n.contentDescription?.toString())) {
                val tier = BanglaBrain.matchTier(s, query) ?: continue
                if (best == null || tier < best) {
                    best = tier
                    bestText = s
                }
            }
            if (best != null) hits.add(Hit(n, bestText, best, hasClickableAncestor(n)))
        }
        return hits
            .sortedWith(
                compareBy<Hit>({ if (it.clickable) 0 else 1 }, { it.tier }, { bounds(it.node).top }, { bounds(it.node).left })
            )
            // একই কার্ডের শিরোনাম আর কার্ড নিজে যেন দুবার না গোনা হয়
            .distinctBy { h ->
                var t: AccessibilityNodeInfo = h.node
                var level = 0
                while (level < 5 && !t.isClickable) {
                    t = t.parent ?: break
                    level++
                }
                bounds(if (t.isClickable) t else h.node).flattenToString()
            }
    }

    /** বড় কার্ড/ভিডিওর মতো (ছোট বোতাম বা সুইচ নয়): এতে দ্বিতীয় পদ্ধতিতে আবার চেষ্টা নিরাপদ */
    private fun cardLike(r: Rect): Boolean {
        val size = screenSize()
        return r.width() >= size.x * 0.38f && r.height() >= size.y * 0.06f
    }

    /**
     * node-এর ক্লিক-করা-যায় এমন container-এ চাপে, তারপর ১-৩ সেকেন্ডের মধ্যে স্ক্রিন সত্যিই বদলালো কি না দেখে।
     * বড় কার্ড বদলালো না হলে অন্য পদ্ধতিতে (ACTION_CLICK <-> কার্ডের মাঝখানে ট্যাপ) আরেকবার চেষ্টা করে;
     * ছোট বোতাম/সুইচে দুবার চাপে না, যাতে চালু-বন্ধ উল্টে না যায়। ফল সৎভাবে জানায়।
     */
    private fun clickAndVerify(
        node: AccessibilityNodeInfo,
        title: String,
        gestureFirst: Boolean,
        done: (ClickResult) -> Unit
    ) {
        val target = clickContainer(node, 5) ?: node
        val beforePackage = currentPackage()
        val before = screenKeys()
        val canRetry = cardLike(bounds(target))
        var dispatched = false
        busy = true

        fun finish(changed: Boolean) {
            busy = false
            done(
                ClickResult(
                    when {
                        changed -> Reply("ঠিক আছে বস, '$title' ওপেন করে দিয়েছি!", Emotion.HAPPY)
                        !dispatched -> Reply("\"$title\" পেয়েছি, কিন্তু চাপতে পারলাম না।", Emotion.SAD)
                        else -> Reply(
                            "'$title'-এ চাপ দিলাম, কিন্তু স্ক্রিনে কোনো বদল দেখলাম না। " +
                                "হয়তো লোড হচ্ছে, একবার দেখে নাও।"
                        )
                    }
                )
            )
        }

        fun attempt(useGesture: Boolean, after: (Boolean) -> Unit) {
            if (useGesture) {
                target.refresh()
                tapCenter(target, after)
            } else {
                after(performClick(target, 0))
            }
        }

        fun verify(onUnchanged: () -> Unit) {
            main.postDelayed({
                waitFor(2200, { if (screenChanged(beforePackage, before)) true else null }) { changed ->
                    if (changed != null) finish(true) else onUnchanged()
                }
            }, 500)
        }

        fun second(useGesture: Boolean) {
            attempt(useGesture) { ok ->
                if (ok) dispatched = true
                if (ok) verify { finish(false) } else finish(false)
            }
        }

        attempt(gestureFirst) { ok1 ->
            if (ok1) dispatched = true
            if (!ok1) {
                // প্রথম পদ্ধতি চালানোই গেল না: অন্যটা চেষ্টা
                second(!gestureFirst)
            } else {
                verify {
                    // দেরিতে বদলে থাকলে আবার চাপা যাবে না
                    if (canRetry && !screenChanged(beforePackage, before)) second(!gestureFirst)
                    else finish(screenChanged(beforePackage, before))
                }
            }
        }
    }

    private fun ownScreenReply() =
        Reply("আমার নিজের স্ক্রিনের কিছু আমি চাপি না। যে অ্যাপে চাপবো সেটা খুলে বলো।")

    // ---------------- ইউটিউব / ইউটিউব স্টুডিওর সংখ্যা আর কমেন্ট পড়া ----------------

    private val ytStudioPackage = "com.google.android.apps.youtube.creator"

    private val nextButtonWords = listOf("next", "next video", "next short", "পরবর্তী", "পরের ভিডিও").map { BanglaBrain.norm(it) }

    /**
     * "পরের ভিডিও": ইউটিউব শর্টস বা রিল-জাতীয় ফিডে উপরে সোয়াইপ। সাধারণ ভিডিওর পাতায় প্লেয়ারের Next বোতাম
     * (প্লেলিস্ট থাকলে থাকে)। বোতাম না পেলে বানিয়ে বলে না, সৎভাবে জানায়।
     */
    fun nextVideo(done: (Reply) -> Unit) {
        val pkg = currentPackage()
            ?: return done(Reply("স্ক্রিনের তথ্য এখনো পাচ্ছি না বস, একটু পরে আবার বলো।", Emotion.SAD))
        if (pkg == packageName) return done(Reply("এখন আমার নিজের স্ক্রিন সামনে। ভিডিওর অ্যাপ খুলে আবার বলো।"))
        if (isYouTube(pkg) && !isShorts()) {
            val button = nodes(1500).firstOrNull { n ->
                n.isVisibleToUser && hasClickableAncestor(n) &&
                    listOfNotNull(n.text?.toString(), n.contentDescription?.toString())
                        .any { l -> BanglaBrain.norm(l).let { k -> nextButtonWords.any { k == it || k.startsWith("$it ") } } }
            }
            if (button == null) {
                return done(
                    Reply(
                        "এই ভিডিওতে পরের ভিডিওর বোতাম পেলাম না বস। প্লেয়ারে একবার ট্যাপ করে বোতাম আনো, " +
                            "নয়তো নিচের তালিকা থেকে বলো: প্রথম ভিডিওটা ওপেন করো।",
                        Emotion.SAD
                    )
                )
            }
            val before = screenKeys()
            tap(button, 5) {
                main.postDelayed({
                    done(
                        if (screenChanged(pkg, before)) Reply("পরের ভিডিওতে গেলাম।", Emotion.HAPPY)
                        else Reply("বোতাম চাপলাম, কিন্তু ভিডিও বদলালো কি না নিশ্চিত না।", Emotion.NORMAL)
                    )
                }, 1500)
            }
            return
        }
        scroll(true) { ok ->
            done(
                if (ok) Reply("পরের ভিডিওর দিকে সোয়াইপ করলাম।", Emotion.HAPPY)
                else Reply("সোয়াইপ করতে পারলাম না বস।", Emotion.SAD)
            )
        }
    }

    /**
     * AI-কে পাঠানোর জন্য স্ক্রিনের লেখা। পাসওয়ার্ড আর টাইপের ঘর আগেই বাদ (screenLabels), কার্ড-নম্বরের মতো লম্বা
     * সংখ্যা ঢাকা, সর্বোচ্চ ৬০০০ অক্ষর। কখন পাঠানো যাবে সেই সিদ্ধান্ত Commands নেয় (সুইচ, Key, গোপনীয় অ্যাপ)।
     */
    fun screenContextText(): String = BanglaBrain.redactForAi(screenLabels())

    /** "কত ভিউ?", "সাবস্ক্রাইবার কত?", "কত লাইক?", "কমেন্ট দেখাও": ইউটিউব বা ইউটিউব স্টুডিওর স্ক্রিন থেকে পড়ে শোনায় */
    fun readStats(kind: StatKind, done: (Reply) -> Unit) {
        val pkg = currentPackage()
            ?: return done(Reply("স্ক্রিনের তথ্য এখনো পাচ্ছি না বস, একটু পরে আবার বলো।", Emotion.SAD))
        if (pkg == packageName) {
            return done(Reply("এখন আমার নিজের স্ক্রিন সামনে। ইউটিউব বা ইউটিউব স্টুডিও খুলে আবার বলো।"))
        }
        val studio = pkg == ytStudioPackage
        if (!studio && !isYouTube(pkg)) {
            return done(Reply("ভিউ, সাবস্ক্রাইবার বা কমেন্ট পড়তে ইউটিউব বা ইউটিউব স্টুডিও খুলে বলো বস।"))
        }
        if (kind == StatKind.COMMENTS) return readComments(studio, true, done)
        val raw = BanglaBrain.extractMetric(screenLabels(), kind)
        if (raw != null) return done(Reply(BanglaBrain.statReply(kind, raw), Emotion.HAPPY))
        done(
            Reply(
                "স্ক্রিনে ${BanglaBrain.statName(kind)}-এর সংখ্যা পেলাম না বস। " +
                    if (studio) "স্টুডিওর ড্যাশবোর্ড বা অ্যানালিটিক্সের পাতা খুলে, দরকারে একটু নিচে স্ক্রল করে আবার বলো।"
                    else "ভিডিওর পাতা খোলা থাকলে ভিডিওর বর্ণনা বা চ্যানেলের অংশ স্ক্রিনে এনে আবার বলো।",
                Emotion.SAD
            )
        )
    }

    /** কমেন্ট পড়ে। স্ক্রিনে না থাকলে "Comments" অংশে একবার চেপে খুলে, দেড় সেকেন্ড পরে আবার পড়ে */
    private fun readComments(studio: Boolean, canOpen: Boolean, done: (Reply) -> Unit) {
        val labels = screenLabels()
        if (BanglaBrain.commentsOff(labels)) return done(Reply("এই ভিডিওর কমেন্ট বন্ধ করা আছে বস।"))
        val list = BanglaBrain.extractComments(labels)
        if (list.isNotEmpty()) return done(Reply(BanglaBrain.commentsReply(list), Emotion.NORMAL))
        if (canOpen) {
            val opener = nodes(1500).firstOrNull { n ->
                n.isVisibleToUser && !n.isPassword && hasClickableAncestor(n) &&
                    listOfNotNull(n.text?.toString(), n.contentDescription?.toString()).any {
                        val k = BanglaBrain.norm(it)
                        k.startsWith("comments") || k.startsWith(BanglaBrain.norm("কমেন্ট"))
                    }
            }
            if (opener != null) {
                tap(opener, 5) { main.postDelayed({ readComments(studio, false, done) }, 1500) }
                return
            }
        }
        done(
            Reply(
                "কমেন্ট পড়তে পারলাম না বস। " +
                    if (studio) "স্টুডিওর কমেন্ট ট্যাব খুলে আবার বলো।"
                    else "ভিডিওর নিচের কমেন্টের অংশটা স্ক্রিনে এনে আবার বলো; লোড হতে একটু সময়ও লাগে।",
                Emotion.SAD
            )
        )
    }

    /**
     * লেখা বা বোতামের নাম (আংশিক মিললেও চলে) স্ক্রিনে খুঁজে, লেখার উপরের ক্লিক-করা-যায় এমন কার্ড/বোতামে
     * চাপে; না পেলে সেই জায়গায় আঙুলের ট্যাপ। nth = একাধিক মিললে কত নম্বরটা (১ থেকে)।
     * টাকা-পয়সা, কেনাকাটা বা মুছে ফেলার বোতাম চাপে না।
     */
    fun clickByText(query: String, done: (Reply) -> Unit) = findAndClick(query, 1) { done(it.reply) }

    /** স্ক্রিনের n-তম কার্ড/ভিডিও/শর্টসে চাপে: ১ = উপরের-বামের, ২ = ডানের বা নিচের পরের কার্ড (ছোট টপ-বার আইকন বাদ) */
    fun clickOrdinalItem(index: Int, done: (Reply) -> Unit) = clickNth(index) { done(it.reply) }

    fun findAndClick(target: String, nth: Int = 1, done: (ClickResult) -> Unit) {
        if (busy) return done(ClickResult(Reply("একটু দাঁড়াও, আরেকটা কাজ চলছে।")))
        if (currentPackage() == packageName) return done(ClickResult(ownScreenReply()))
        if (BanglaBrain.isRisky(target)) return done(ClickResult(riskyReply()))
        val all = findHits(target)
        if (all.isEmpty()) {
            return done(
                ClickResult(
                    Reply("স্ক্রিনে '$target' খুঁজে পেলাম না বস, একটু নিচে স্ক্রল করে দেখবো?", Emotion.SAD),
                    notFound = true
                )
            )
        }
        // ভিডিও-কার্ড খোলা নিরাপদ; শিরোনামে "pay/delete" থাকলেও আটকানো হয় না
        val safe = all.filter { BanglaBrain.youTubeVideoTitle(it.text) != null || !BanglaBrain.isRisky(it.text) }
        if (safe.isEmpty()) return done(ClickResult(riskyReply()))
        val pick = safe.getOrNull(nth - 1) ?: return done(
            ClickResult(
                Reply(
                    "স্ক্রিনে '$target' মাত্র ${BanglaBrain.toBnDigits(safe.size.toString())}টা পেয়েছি, " +
                        "তাই ${BanglaBrain.ordinalWord(nth)}টা ওপেন করতে পারলাম না।", Emotion.SAD
                )
            )
        )
        val title = BanglaBrain.youTubeVideoTitle(pick.text) ?: BanglaBrain.shortTitle(pick.text)
        clickAndVerify(pick.node, title, false, done)
    }

    /**
     * স্ক্রিনের মূল ফিডের কার্ড/ভিডিও থাম্বনেইল, ক্রম: উপর থেকে নিচে, একই সারিতে বাম থেকে ডানে।
     * পুরো-চওড়া ভিডিও কার্ড আর শর্টসের ২x২ গ্রিডের কার্ড, দুটোই ধরে:
     *  - ইউটিউব: চওড়া ≥ স্ক্রিনের ৩৮%, উঁচু ≥ ১৬০dp, top ≥ ১৮০px, bottom ≤ স্ক্রিনের উচ্চতা − ১২০px।
     *  - সাধারণ অ্যাপ: চওড়া ≥ ৪৫%, উঁচু ≥ ১০০dp, top ≥ ১৮০px (ছোট স্ক্রিনে ১০%), মাঝ-বিন্দু নেভিগেশন বারের উপরে।
     * কার্ডের ভেতরে কোথাও Sponsored/Ad ·/Install/Shop now থাকলে বিজ্ঞাপন, তাই বাদ।
     * যে বড় ভিউয়ের ভেতরে দুটো আলাদা কার্ড আছে (শর্টস শেলফ, পুরো ফিড) সেটা কার্ড নয়, গ্রুপ: বাদ।
     * ক্লিক-করা-যায় এমন, বা ইউটিউবের ভিডিও-কার্ডের বর্ণনা আছে এমন ভিউ।
     */
    private fun cards(): List<AccessibilityNodeInfo> {
        val size = screenSize()
        val density = resources.displayMetrics.density
        val yt = isYouTube(currentPackage())
        val minW = size.x * (if (yt) 0.38f else 0.45f)
        val minH = (if (yt) 160f else 100f) * density
        val maxH = size.y * 0.65f
        val minTop = if (yt) 180 else minOf(180, (size.y * 0.1f).toInt())
        val navTop = size.y - 80f * density
        val candidates = nodes(1500).filter { n ->
            if (!n.isVisibleToUser || n.isScrollable || n.isPassword) return@filter false
            val r = bounds(n)
            if (r.width() < minW || r.height() < minH || r.height() > maxH) return@filter false
            if (r.top < minTop) return@filter false
            if (yt) {
                if (r.bottom > size.y - 120) return@filter false
            } else if (r.centerY() >= navTop) return@filter false
            val labels = deepLabels(n, 40)
            if (labels.isEmpty() || labels.any { BanglaBrain.isAdLabel(it) }) return@filter false
            val looksLikeVideo = BanglaBrain.youTubeVideoTitle(n.contentDescription?.toString() ?: "") != null
            n.isClickable || looksLikeVideo
        }
        val rects = candidates.map { bounds(it) }

        // গ্রুপ বাদ: ভেতরে দুটো পাশাপাশি/উপর-নিচের আলাদা (অমিল) কার্ড থাকলে এটা শেলফ বা ফিড-ভিউ
        val single = ArrayList<AccessibilityNodeInfo>()
        val singleRects = ArrayList<Rect>()
        for ((i, n) in candidates.withIndex()) {
            val r = rects[i]
            val inner = rects.filterIndexed { j, o -> j != i && r.contains(o) && o != r }
            val isGroup = inner.indices.any { a -> (a + 1 until inner.size).any { b -> !Rect.intersects(inner[a], inner[b]) } }
            if (!isGroup) {
                single.add(n)
                singleRects.add(r)
            }
        }

        // বড় কার্ডের ভেতরের কার্ড আলাদা করে গোনা হয় না: বড় থেকে ছোট ক্রমে দেখে ভেতরেরগুলো ফেলি
        val byArea = single.indices.sortedByDescending { singleRects[it].width().toLong() * singleRects[it].height() }
        val kept = ArrayList<Int>()
        for (i in byArea) {
            if (kept.none { singleRects[it].contains(singleRects[i]) }) kept.add(i)
        }

        // সারি ধরে সাজাই: উপর থেকে নিচে; একই সারিতে (top প্রায় সমান) বাম থেকে ডানে
        val rowGap = (24f * density).toInt().coerceAtLeast(40)   // ≈৬০px: একই সারির top-এর সহ্য-সীমা
        val byTop = kept.sortedWith(compareBy({ singleRects[it].top }, { singleRects[it].left }))
        val ordered = ArrayList<AccessibilityNodeInfo>()
        var row = ArrayList<Int>()
        var rowTop = Int.MIN_VALUE
        fun flush() {
            row.sortedBy { singleRects[it].left }.forEach { ordered.add(single[it]) }
            row = ArrayList()
        }
        for (i in byTop) {
            if (row.isNotEmpty() && singleRects[i].top - rowTop > rowGap) flush()
            if (row.isEmpty()) rowTop = singleRects[i].top
            row.add(i)
        }
        flush()
        return ordered
    }

    /** "প্রথম ভিডিওটা ওপেন করো": স্ক্রিনের n-তম কার্ডে আগে মাঝখানে ট্যাপ, না খুললে ACTION_CLICK */
    fun clickNth(n: Int, done: (ClickResult) -> Unit) {
        if (busy) return done(ClickResult(Reply("একটু দাঁড়াও, আরেকটা কাজ চলছে।")))
        if (currentPackage() == packageName) return done(ClickResult(ownScreenReply()))
        val list = cards()
        if (list.isEmpty()) {
            return done(
                ClickResult(
                    Reply("স্ক্রিনে কোনো ভিডিও বা কার্ড বুঝতে পারলাম না। নাম বলে দাও, যেমন: গজল ওপেন করো।", Emotion.SAD)
                )
            )
        }
        val card = list.getOrNull(n - 1) ?: return done(
            ClickResult(
                Reply(
                    "স্ক্রিনে মাত্র ${BanglaBrain.toBnDigits(list.size.toString())}টা কার্ড দেখছি, " +
                        "তাই ${BanglaBrain.ordinalWord(n)}টা ওপেন করতে পারলাম না।", Emotion.SAD
                )
            )
        )
        val labels = deepLabels(card, 40)
        val videoTitle = BanglaBrain.pickCardTitle(labels)
        // সাধারণ অ্যাপে টাকা-পয়সা/মুছে ফেলার কার্ড চাপা হয় না; ভিডিওর নাম চিনলে নিরাপদ
        if (videoTitle == null && BanglaBrain.isRisky(labels.joinToString(" "))) {
            return done(ClickResult(riskyReply()))
        }
        val title = (videoTitle ?: BanglaBrain.shortTitle(labels.firstOrNull() ?: ""))
            .ifEmpty { "${BanglaBrain.ordinalWord(n)}টা" }
        clickAndVerify(card, title, true, done)
    }

    // ---------------- ভিডিও কন্ট্রোল: লাইক, সাবস্ক্রাইব, পজ/প্লে ----------------

    private fun statusBarHeight(): Int {
        val id = resources.getIdentifier("status_bar_height", "dimen", "android")
        return if (id > 0) resources.getDimensionPixelSize(id) else 0
    }

    private fun tapAt(x: Float, y: Float, after: (Boolean) -> Unit) {
        val path = Path()
        path.moveTo(x, y)
        path.lineTo(x + 1, y)
        gesture(path, 60, after)
    }

    /** ইউটিউবের প্লেয়ারের ভিউ (ছোট মিনি-প্লেয়ার আর ফিডের ইনলাইন প্রিভিউ বাদ); সবচেয়ে ছোটটা, যেটা শুধু ভিডিওর অংশ */
    private fun playerNode(): AccessibilityNodeInfo? {
        if (!isYouTube(currentPackage())) return null
        val size = screenSize()
        val landscape = size.x > size.y
        return nodes(1500).filter { n ->
            val id = n.viewIdResourceName?.lowercase() ?: return@filter false
            if (!id.contains("player") || id.contains("mini") || id.contains("inline")) return@filter false
            if (!n.isVisibleToUser) return@filter false
            val r = bounds(n)
            r.width() >= size.x * 0.8f && r.height() >= size.y * 0.12f && (landscape || r.height() <= size.y * 0.65f)
        }.minByOrNull { bounds(it).width().toLong() * bounds(it).height() }
    }

    private fun isShorts(): Boolean = isYouTube(currentPackage()) && nodes(1500).any { n ->
        n.isVisibleToUser && (n.viewIdResourceName?.lowercase()?.contains("reel") == true)
    }

    /** প্লেয়ারের Pause/Play বোতাম (দেখা যাচ্ছে এমন)। second = true হলে ভিডিও এখন চলছে */
    private fun playbackButton(): Pair<AccessibilityNodeInfo, Boolean>? {
        for (n in nodes(1500)) {
            if (!n.isVisibleToUser) continue
            for (s in listOfNotNull(n.text?.toString(), n.contentDescription?.toString())) {
                val playing = BanglaBrain.playbackButtonState(s) ?: continue
                if (hasClickableAncestor(n)) return n to playing
            }
        }
        return null
    }

    /** প্লেয়ারের Pause/Play বোতাম এখন স্ক্রিনে ভাসছে কি */
    fun playbackControlsVisible(): Boolean = playbackButton() != null

    /** ভিডিও দেখার পাতা/প্লেয়ার এখন সামনে আছে কি */
    fun isWatching(): Boolean = playerNode() != null || playbackButton() != null

    private fun tapPlayer(shorts: Boolean, after: (Boolean) -> Unit) {
        val size = screenSize()
        if (shorts || size.x > size.y) return tapAt(size.x * 0.5f, size.y * 0.5f, after)
        val player = playerNode()
        if (player != null) return tapCenter(player, after)
        // প্লেয়ার চেনা না গেলে: স্ট্যাটাস বারের নিচে ১৬:৯ ভিডিওর ঠিক মাঝখান
        tapAt(size.x * 0.5f, statusBarHeight() + size.x * 9f / 16f / 2f, after)
    }

    private fun pressPlayback(
        button: Pair<AccessibilityNodeInfo, Boolean>,
        play: Boolean,
        done: (Reply) -> Unit
    ) {
        val playing = button.second
        if (playing == play) {
            return done(Reply(if (play) "ভিডিও তো চলছেই বস।" else "ভিডিও আগেই থেমে আছে বস।"))
        }
        tap(button.first, 5) { ok ->
            if (!ok) return@tap done(Reply("প্লেয়ারের বোতাম চাপতে পারলাম না।", Emotion.SAD))
            main.postDelayed({
                // বোতামের লেখা উল্টে গেলে (Pause <-> Play) তবেই কাজ হয়েছে ধরা হয়
                val now = playbackButton()?.second
                done(
                    when (now) {
                        play -> Reply(
                            if (play) "ভিডিও আবার চালিয়ে দিয়েছি বস।" else "ভিডিও থামিয়ে দিয়েছি বস।",
                            Emotion.HAPPY
                        )
                        null -> Reply("বোতামে চাপ দিলাম বস, কিন্তু কাজ হয়েছে কিনা নিশ্চিত হতে পারলাম না। একবার দেখে নাও।")
                        else -> Reply("বোতামে চাপ দিলাম, কিন্তু ভিডিওর অবস্থা বদলালো না। একবার দেখে নাও।")
                    }
                )
            }, 700)
        }
    }

    private fun playback(play: Boolean, done: (Reply) -> Unit) {
        playbackButton()?.let { return pressPlayback(it, play, done) }
        if (!isWatching()) return done(Reply("এখন কোনো ভিডিও প্লেয়ার দেখছি না বস।", Emotion.SAD))
        // বোতাম লুকানো: প্লেয়ারে একবার চাপলে বোতাম ভেসে ওঠে (শর্টসে সরাসরি চলা-থামা বদলায়)
        val shorts = isShorts()
        tapPlayer(shorts) { ok ->
            if (!ok) return@tapPlayer done(Reply("প্লেয়ারে চাপতে পারলাম না।", Emotion.SAD))
            if (shorts) {
                done(Reply("শর্টসে চাপ দিলাম বস, চলা-থামা বদলে যাবে। কাজ হয়েছে কিনা একবার দেখে নাও।"))
            } else {
                main.postDelayed({
                    val b = playbackButton()
                    if (b != null) pressPlayback(b, play, done)
                    else done(Reply("প্লেয়ারে চাপ দিলাম, কিন্তু পজ/প্লে বোতাম খুঁজে পেলাম না। একবার দেখে নাও।"))
                }, 700)
            }
        }
    }

    private fun alreadyPressed(action: VideoAction): Boolean = nodes(1500).any { n ->
        n.isVisibleToUser && listOfNotNull(n.text?.toString(), n.contentDescription?.toString())
            .any { BanglaBrain.videoControlMatch(action, it) == ControlMatch.ALREADY }
    }

    private fun pressControl(action: VideoAction, done: (Reply) -> Unit) {
        var already = false
        val found = ArrayList<AccessibilityNodeInfo>()
        for (n in nodes(1500)) {
            if (!n.isVisibleToUser || n.isPassword) continue
            for (s in listOfNotNull(n.text?.toString(), n.contentDescription?.toString())) {
                when (BanglaBrain.videoControlMatch(action, s)) {
                    ControlMatch.YES -> if (hasClickableAncestor(n)) found.add(n)
                    ControlMatch.ALREADY -> already = true
                    ControlMatch.NO -> {}
                }
            }
        }
        val pick = found.sortedWith(compareBy({ bounds(it).top }, { bounds(it).left })).firstOrNull()
        if (pick == null) {
            return done(
                Reply(
                    when (action) {
                        VideoAction.LIKE ->
                            if (already) "ভিডিওতে আগেই লাইক দেওয়া আছে বস।"
                            else "লাইক বোতাম খুঁজে পেলাম না বস। ভিডিওর পাতায় আছো তো? ফুলস্ক্রিনে বোতাম লুকিয়ে থাকে।"
                        VideoAction.DISLIKE ->
                            if (already) "ভিডিওতে আগেই ডিসলাইক দেওয়া আছে বস।"
                            else "ডিসলাইক বোতাম খুঁজে পেলাম না বস। ভিডিওর পাতায় আছো তো?"
                        VideoAction.SUBSCRIBE ->
                            if (already) "চ্যানেলটা আগেই সাবস্ক্রাইব করা আছে বস।"
                            else "সাবস্ক্রাইব বোতাম খুঁজে পেলাম না বস। চ্যানেলের নাম যেখানে আছে সেই পাতায় থাকতে হবে।"
                        else -> "শেয়ার বোতাম খুঁজে পেলাম না বস। ভিডিওর পাতায় আছো তো?"
                    },
                    Emotion.SAD
                )
            )
        }
        val target = clickContainer(pick, 5) ?: pick
        val beforeLabel = label(target)
        val beforeSelected = target.isSelected
        val beforeChecked = target.isChecked
        val beforePackage = currentPackage()
        val beforeKeys = screenKeys()
        tap(pick, 5) { ok ->
            if (!ok) return@tap done(Reply("বোতামটা পেয়েছি, কিন্তু চাপতে পারলাম না।", Emotion.SAD))
            main.postDelayed({
                target.refresh()
                val changed = if (action == VideoAction.SHARE) {
                    screenChanged(beforePackage, beforeKeys)
                } else {
                    label(target) != beforeLabel || target.isSelected != beforeSelected ||
                        target.isChecked != beforeChecked || alreadyPressed(action)
                }
                done(
                    if (changed) {
                        Reply(
                            when (action) {
                                VideoAction.LIKE -> "ভিডিওতে লাইক দিয়ে দিয়েছি বস!"
                                VideoAction.DISLIKE -> "ভিডিওতে ডিসলাইক দিয়েছি বস।"
                                VideoAction.SUBSCRIBE -> "চ্যানেলটা সাবস্ক্রাইব করে দিয়েছি বস!"
                                else -> "শেয়ার মেনু খুলে দিয়েছি বস। কোথায় পাঠাবে সেটা তুমি বেছে নাও।"
                            },
                            Emotion.HAPPY
                        )
                    } else {
                        Reply("বোতামে চাপ দিলাম বস, কিন্তু বদল বুঝতে পারলাম না। একবার দেখে নাও।")
                    }
                )
            }, 800)
        }
    }

    /** "লাইক দাও", "সাবস্ক্রাইব করো", "ভিডিও থামাও", "আবার চালাও" */
    fun videoAction(action: VideoAction, done: (Reply) -> Unit) {
        if (busy) return done(Reply("একটু দাঁড়াও, আরেকটা কাজ চলছে।"))
        if (currentPackage() == packageName) return done(ownScreenReply())
        busy = true
        val finish: (Reply) -> Unit = { reply ->
            busy = false
            done(reply)
        }
        when (action) {
            VideoAction.PAUSE -> playback(false, finish)
            VideoAction.PLAY -> playback(true, finish)
            else -> pressControl(action, finish)
        }
    }

    private fun riskyReply() = Reply(
        "নিরাপত্তার জন্য টাকা-পয়সা, কেনাকাটা বা মুছে ফেলার বোতাম আমি ভয়েসে চাপি না। এটা তুমি নিজে চাপো।",
        Emotion.SAD
    )

    // ---------------- ইউটিউবের প্রথম ভিডিও ----------------

    private fun findYouTubeResult(): AccessibilityNodeInfo? {
        if (currentPackage() != "com.google.android.youtube") return null
        val skip = listOf("shorts", "sponsored", "বিজ্ঞাপন", "advert", "ad ·").map { BanglaBrain.norm(it) }
        return nodes()
            .filter { n ->
                val d = n.contentDescription?.toString() ?: ""
                val l = BanglaBrain.norm(d)
                n.isVisibleToUser && d.length > 25 && " - " in d && skip.none { l.contains(it) } &&
                    top(n) > 200
            }
            .minByOrNull { top(it) }
    }

    fun tapFirstYouTubeResult(done: (Boolean) -> Unit) {
        main.postDelayed({
            waitFor(9000, { findYouTubeResult() }) { result ->
                if (result == null) done(false) else tap(result) { ok -> done(ok) }
            }
        }, 2500)
    }

    // ---------------- রাউন্ড ১১: টাইপ করা, ফেসবুক স্টোরি/পোস্ট ----------------

    private val fbPackages = listOf("com.facebook.katana", "com.facebook.lite")

    fun facebookPackage(): String? =
        fbPackages.firstOrNull { packageManager.getLaunchIntentForPackage(it) != null }

    private fun isFacebook(pkg: String?) = pkg != null && pkg in fbPackages

    /**
     * এখন যে ঘরে কার্সর আছে সেখানে লেখা বসায় (আগের লেখা থাকলে তার পরে জুড়ে)।
     * পাসওয়ার্ডের ঘরে কখনো না। কার্সর কোথাও না থাকলে আর দৃশ্যমান লেখার ঘর একটার বেশি হলে ভুল ঘরে লেখার ঝুঁকি, তাই লেখে না।
     * "লিখে দিলাম" বলা হয় শুধু ঘরে লেখাটা সত্যিই দেখা গেলে।
     */
    fun typeText(text: String, done: (Reply) -> Unit) {
        if (currentPackage() == packageName) return done(ownScreenReply())
        val focused = root()?.findFocus(AccessibilityNodeInfo.FOCUS_INPUT)
        if (focused != null && focused.isPassword) {
            return done(Reply("এটা পাসওয়ার্ডের ঘর, এখানে আমি ভয়েসে কিছু লিখি না বস।", Emotion.SAD))
        }
        val box = focused?.takeIf { it.isEditable }
            ?: nodes().filter { it.isEditable && it.isVisibleToUser && !it.isPassword }.singleOrNull()
        if (box == null) {
            return done(
                Reply(
                    "কোন ঘরে লিখবো বুঝতে পারলাম না। আগে ঘরটায় একবার চাপ দাও (কার্সর বসাও), তারপর আবার বলো।",
                    Emotion.SAD
                )
            )
        }
        val old = if (box.isShowingHintText) "" else box.text?.toString().orEmpty()
        val full = if (old.isBlank()) text else old.trimEnd() + " " + text
        if (!setText(box, full)) return done(Reply("এই ঘরে লিখতে দিল না। অ্যাপটা বাইরে থেকে লেখা নেয় না।", Emotion.SAD))
        main.postDelayed({
            box.refresh()
            val now = if (box.isShowingHintText) "" else box.text?.toString().orEmpty()
            done(
                if (now.contains(text)) Reply("লিখে দিলাম: $text", Emotion.HAPPY)
                else Reply("লেখার চেষ্টা করলাম, কিন্তু ঘরে লেখাটা দেখতে পেলাম না। একবার দেখে নাও।", Emotion.SAD)
            )
        }, 400)
    }

    private fun findByLabels(
        startsWith: List<String>,
        exact: List<String> = emptyList(),
        maxLen: Int = 40,
        editable: Boolean? = null,
        lowest: Boolean = false
    ): AccessibilityNodeInfo? {
        val sw = startsWith.map { BanglaBrain.norm(it) }
        val ex = exact.map { BanglaBrain.norm(it) }
        val sponsored = BanglaBrain.norm("sponsored")
        val hits = nodes().filter { n ->
            if (!n.isVisibleToUser || n.isPassword) return@filter false
            if (editable != null && n.isEditable != editable) return@filter false
            val l = BanglaBrain.norm(label(n))
            if (l.isEmpty() || l.length > maxLen || l.contains(sponsored)) return@filter false
            l in ex || sw.any { l.startsWith(it) }
        }
        return if (lowest) hits.maxByOrNull { top(it) } else hits.minByOrNull { top(it) }
    }

    /** ফেসবুক খুলে সামনে আসা পর্যন্ত অপেক্ষা; তারপর ফিড লোডের সময় দিয়ে after */
    private fun openFacebook(fail: (String) -> Unit, after: () -> Unit) {
        val pkg = facebookPackage() ?: return fail("এই ফোনে ফেসবুক খুঁজে পেলাম না।")
        if (!AppLauncher.launch(this, pkg)) return fail("ফেসবুক খুলতে পারলাম না।")
        waitFor(10000, { if (isFacebook(currentPackage())) true else null }) { opened ->
            if (opened == null) return@waitFor fail("ফেসবুক সামনে আসেনি।")
            main.postDelayed({ after() }, 2500)
        }
    }

    private fun beginFb(done: (Reply) -> Unit): ((Reply) -> Unit)? {
        if (busy) {
            done(Reply("একটু দাঁড়াও, আরেকটা কাজ চলছে।"))
            return null
        }
        busy = true
        VoiceService.instance?.setBubbleVisible(false)
        return {
            busy = false
            VoiceService.instance?.setBubbleVisible(true)
            done(it)
        }
    }

    /**
     * ফেসবুক খুলে "স্টোরি তৈরি করুন" বোতামে চাপ। ছবি বাছাই বা পোস্ট এখানে হয় না:
     * ব্যবহারকারী ছবি বাছবেন, তারপর আলাদা করে মুখে সম্মতি দিলে postFacebookStory শেয়ার করে।
     * ফেসবুকের চেহারা অ্যাপ-ভার্সনে বদলায়, তাই বোতাম না মিললে সৎভাবে সেটাই বলে।
     */
    fun openFacebookStory(done: (Reply) -> Unit) {
        val finish = beginFb(done) ?: return
        fun fail(why: String) = finish(Reply("$why স্টোরি শুরু করতে পারিনি।", Emotion.SAD))
        openFacebook(::fail) {
            val tierOne = listOf("create story", "create a story", "add to story", "স্টোরি তৈরি", "স্টোরিতে যোগ", "স্টোরি যোগ")
            val tierTwo = listOf("your story", "আপনার স্টোরি", "তোমার স্টোরি")
            waitFor(8000, { findByLabels(tierOne) ?: findByLabels(tierTwo) }) { btn ->
                if (btn == null) {
                    return@waitFor finish(
                        Reply(
                            "ফেসবুক খুলেছি, কিন্তু \"স্টোরি তৈরি\" বোতামটা এই পাতায় পেলাম না। " +
                                "ফেসবুকের হোম পাতায় গিয়ে আবার বলো, অথবা নিজে স্টোরিতে চাপো।",
                            Emotion.SAD
                        )
                    )
                }
                val beforeKeys = screenKeys()
                val beforePkg = currentPackage()
                tap(btn, 4) { ok ->
                    if (!ok) return@tap fail("বোতামটা চাপতে পারলাম না।")
                    main.postDelayed({
                        val changed = screenChanged(beforePkg, beforeKeys)
                        finish(
                            if (changed) Reply(
                                "ফেসবুকে স্টোরি বানানোর পাতা খুলেছি। এখন ছবি বাছাই করো, চাইলে বলো: প্রথম ছবিটা ওপেন করো। " +
                                    "তৈরি হলে বলো: স্টোরি পোস্ট করো, আমি জিজ্ঞেস করে তারপর শেয়ার করবো।",
                                Emotion.HAPPY
                            ) else Reply(
                                "স্টোরি বোতামে চাপ দিলাম, কিন্তু পাতা বদলাতে দেখলাম না। একবার ফেসবুকটা দেখে নাও।",
                                Emotion.NORMAL
                            )
                        )
                    }, 2000)
                }
            }
        }
    }

    /** ব্যবহারকারী মুখে হ্যাঁ বলার পরেই ডাকা হয়: ফেসবুকের স্টোরি-শেয়ার বোতামে চাপ */
    fun postFacebookStory(done: (Reply) -> Unit) {
        if (!isFacebook(currentPackage())) {
            return done(Reply("এখন ফেসবুকের স্টোরি পাতা সামনে নেই, তাই শেয়ার করলাম না। আগে স্টোরি তৈরি করো।", Emotion.SAD))
        }
        val finish = beginFb(done) ?: return
        val share = findByLabels(
            listOf("share to story", "share to your story", "স্টোরিতে শেয়ার", "শেয়ার করুন", "share now"),
            exact = listOf("share", "শেয়ার", "post", "পোস্ট"),
            maxLen = 30,
            lowest = true
        )
        if (share == null) {
            return finish(Reply("শেয়ার বোতামটা এই পাতায় পেলাম না, তাই কিছু পোস্ট করিনি। ফেসবুকে নিজে চাপো।", Emotion.SAD))
        }
        val beforeKeys = screenKeys()
        val beforePkg = currentPackage()
        tap(share, 3) { ok ->
            if (!ok) return@tap finish(Reply("শেয়ার বোতাম চাপতে পারলাম না, স্টোরি যায়নি।", Emotion.SAD))
            main.postDelayed({
                finish(
                    if (screenChanged(beforePkg, beforeKeys)) Reply(
                        "শেয়ার বোতামে চাপ দিয়েছি আর পাতা বদলেছে, মনে হচ্ছে স্টোরি গেছে। একবার ফেসবুকে দেখে নিও।",
                        Emotion.HAPPY
                    ) else Reply(
                        "শেয়ারে চাপ দিলাম, কিন্তু স্টোরি গেছে কিনা নিশ্চিত না। ফেসবুকে দেখে নাও।"
                    )
                )
            }, 2500)
        }
    }

    /**
     * ফেসবুকে লেখা-পোস্ট: ফেসবুক খুলি → "আপনার মনে কী আছে" চাপি → লেখা বসাই → "পোস্ট" চাপি।
     * শুধু ব্যবহারকারী মুখে সম্মতি দেওয়ার পরেই ডাকা হয়। প্রতিটা ধাপ যাচাই করে; না মিললে থামে আর বলে পোস্ট হয়নি।
     */
    fun facebookPost(text: String, done: (Reply) -> Unit) {
        val finish = beginFb(done) ?: return
        fun fail(why: String) = finish(Reply("$why তাই কিছু পোস্ট করিনি।", Emotion.SAD))
        openFacebook(::fail) {
            val composer = listOf(
                "what's on your mind", "whats on your mind", "write something", "create post", "create a post",
                "আপনার মনে কী আছে", "তোমার মনে কী আছে", "মনে কী আছে", "কিছু লিখুন", "পোস্ট তৈরি"
            )
            waitFor(8000, { findByLabels(composer, maxLen = 60) }) { box ->
                if (box == null) return@waitFor fail("\"মনে কী আছে\" ঘরটা পেলাম না।")
                tap(box, 4) { ok ->
                    if (!ok) return@tap fail("লেখার ঘরে চাপতে পারলাম না।")
                    waitFor(6000, { nodes().firstOrNull { it.isEditable && it.isVisibleToUser && !it.isPassword } }) { field ->
                        if (field == null) return@waitFor fail("লেখার ঘর খুলল না।")
                        if (!setText(field, text)) return@waitFor fail("ঘরে লেখা বসাতে পারলাম না।")
                        main.postDelayed({
                            waitFor(4000, {
                                findByLabels(listOf("post", "পোস্ট করুন"), exact = listOf("post", "পোস্ট", "share", "শেয়ার"), maxLen = 20, editable = false, lowest = true)
                            }) { post ->
                                if (post == null) {
                                    return@waitFor finish(
                                        Reply("লেখাটা বসিয়েছি, কিন্তু \"পোস্ট\" বোতাম পেলাম না। পোস্ট হয়নি, তুমি নিজে চাপো।", Emotion.SAD)
                                    )
                                }
                                tap(post, 3) { ok2 ->
                                    if (!ok2) return@tap finish(Reply("পোস্ট বোতাম চাপতে পারলাম না, পোস্ট হয়নি।", Emotion.SAD))
                                    main.postDelayed({
                                        val stillWriting = nodes().any { it.isEditable && it.isVisibleToUser && (it.text?.toString() ?: "").contains(text) }
                                        finish(
                                            if (!stillWriting) Reply("ফেসবুকে পোস্ট দিয়ে দিলাম বস। একবার দেখে নিও।", Emotion.HAPPY)
                                            else Reply("পোস্টে চাপ দিলাম, কিন্তু লেখার ঘরটা এখনো আছে, পোস্ট গেছে কিনা নিশ্চিত না। ফেসবুকে দেখে নাও।")
                                        )
                                    }, 3000)
                                }
                            }
                        }, 700)
                    }
                }
            }
        }
    }

    // ---------------- স্ক্রল ----------------

    fun scroll(down: Boolean, after: (Boolean) -> Unit) {
        val size = screenSize()
        val x = size.x / 2f
        val path = Path()
        path.moveTo(x, size.y * if (down) 0.75f else 0.3f)
        path.lineTo(x, size.y * if (down) 0.3f else 0.75f)
        gesture(path, 250) { ok ->
            if (ok) after(true) else after(scrollByNode(down))
        }
    }

    /** আঙুলের সোয়াইপ আটকে গেলে সবচেয়ে বড় স্ক্রল-করা-যায় ভিউকে সরাসরি বলা */
    private fun scrollByNode(down: Boolean): Boolean = try {
        val target = nodes()
            .filter { it.isVisibleToUser && it.isScrollable }
            .maxByOrNull { val r = bounds(it); r.width().toLong() * r.height() }
        target?.performAction(
            if (down) AccessibilityNodeInfo.ACTION_SCROLL_FORWARD else AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD
        ) == true
    } catch (e: Exception) {
        false
    }
}
