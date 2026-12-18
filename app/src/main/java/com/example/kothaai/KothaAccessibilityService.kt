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
import android.graphics.PixelFormat
import android.graphics.Point
import android.graphics.Rect
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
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

class KothaAccessibilityService : AccessibilityService() {

    companion object {
        var instance: KothaAccessibilityService? = null
            private set
    }

    private val main = Handler(Looper.getMainLooper())
    private var overlay: View? = null
    private var busy = false

    override fun onServiceConnected() {
        instance = this
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        // স্ক্রিনের কোনো লেখা পড়ে রাখা বা পাঠানো হয় না
    }

    override fun onInterrupt() {}

    override fun onDestroy() {
        removeOverlay()
        instance = null
        super.onDestroy()
    }

    private fun currentPackage(): String? = rootInActiveWindow?.packageName?.toString()

    private val windowManager get() = getSystemService(Context.WINDOW_SERVICE) as WindowManager

    @Suppress("DEPRECATION")
    private fun screenSize(): Point {
        val p = Point()
        windowManager.defaultDisplay.getRealSize(p)
        return p
    }

    // ---------------- স্ক্রিনের উপাদান ----------------

    private fun nodes(): List<AccessibilityNodeInfo> {
        val result = mutableListOf<AccessibilityNodeInfo>()
        val queue = ArrayDeque<AccessibilityNodeInfo>()
        rootInActiveWindow?.let { queue.add(it) }
        while (queue.isNotEmpty() && result.size < 600) {
            val node = queue.removeFirst()
            result.add(node)
            for (i in 0 until node.childCount) node.getChild(i)?.let { queue.add(it) }
        }
        return result
    }

    /** স্ক্রিনের দৃশ্যমান লেখাগুলো সংগ্রহ করে */
    fun visibleTexts(): List<String> = nodes()
        .filter { it.isVisibleToUser }
        .mapNotNull { it.text?.toString()?.trim() }
        .filter { it.isNotEmpty() }

    /** ব্যাকগ্রাউন্ড / রিসেন্ট অ্যাপ ক্লিয়ার করে */
    fun clearRecents(done: (Reply) -> Unit) {
        performGlobalAction(GLOBAL_ACTION_RECENTS)
        main.postDelayed({
            val targets = listOf(
                "clear all", "close all", "সব মুছুন", "সব বন্ধ করুন",
                "সব ক্লিয়ার করুন", "সব পরিষ্কার করুন"
            ).map { BanglaBrain.norm(it) }

            val clearBtn = nodes().firstOrNull { node ->
                if (!node.isVisibleToUser) return@firstOrNull false
                val txt = BanglaBrain.norm(label(node))
                val id = node.viewIdResourceName?.lowercase() ?: ""
                txt in targets ||
                    "clear_all" in id ||
                    "clearanimview" in id ||
                    "btn_clear" in id
            }
            if (clearBtn != null) {
                tap(clearBtn) { ok ->
                    if (ok) done(Reply("ব্যাকগ্রাউন্ডের সব অ্যাপ আমি ক্লিয়ার করে দিয়েছি বস!", Emotion.HAPPY))
                    else done(Reply("ক্লিয়ার বাটনে চাপ দিতে পারলাম না।", Emotion.SAD))
                }
            } else {
                done(Reply("রিসেন্ট অ্যাপ খুলেছি, তবে ক্লিয়ার বাটন খুঁজে পেলাম না।", Emotion.SAD))
            }
        }, 800)
    }

    /** YouTube-এ প্রথম ভিডিওতে ট্যাপ করে */
    fun playFirstYouTubeVideo() {
        main.postDelayed({
            val size = screenSize()
            val path = Path().apply {
                moveTo(size.x * 0.5f, size.y * 0.35f)
                lineTo(size.x * 0.5f + 1f, size.y * 0.35f)
            }
            gesture(path, 60) {}
        }, 2800)
    }

    /** WhatsApp-এ নির্দিষ্ট নাম খুঁজে মেসেজ পাঠায় */
    fun sendWhatsAppMessage(name: String, message: String, done: (Reply) -> Unit) {
        val waPkg = listOf("com.whatsapp", "com.whatsapp.w4b").firstOrNull { pkg ->
            packageManager.getLaunchIntentForPackage(pkg) != null
        } ?: return done(Reply("ফোনে হোয়াটসঅ্যাপ ইনস্টল করা নেই বস।", Emotion.SAD))

        if (!AppLauncher.launch(this, waPkg)) {
            return done(Reply("হোয়াটসঅ্যাপ খুলতে পারলাম না।", Emotion.SAD))
        }

        main.postDelayed({
            val searchNode = nodes().firstOrNull { node ->
                if (!node.isVisibleToUser) return@firstOrNull false
                val lbl = BanglaBrain.norm(label(node))
                val id = node.viewIdResourceName?.lowercase() ?: ""
                "search" in lbl || "সার্চ" in lbl || "খুঁজুন" in lbl || "menuitem_search" in id
            }
            if (searchNode == null) {
                return@postDelayed done(Reply("হোয়াটসঅ্যাপের সার্চ বাটন খুঁজে পেলাম না।", Emotion.SAD))
            }
            tap(searchNode) { tapped ->
                if (!tapped) return@tap done(Reply("সার্চ বাটনে চাপ দিতে পারলাম না।", Emotion.SAD))
                main.postDelayed({
                    val edit = nodes().firstOrNull { it.isEditable && it.isVisibleToUser }
                    if (edit == null) {
                        return@postDelayed done(Reply("নাম লেখার ঘর পেলাম না।", Emotion.SAD))
                    }
                    val args = Bundle().apply {
                        putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, name)
                    }
                    edit.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)

                    main.postDelayed({
                        val contactNode = nodes().firstOrNull { node ->
                            if (!node.isVisibleToUser || node.isEditable) return@firstOrNull false
                            val txt = BanglaBrain.norm(node.text?.toString() ?: "")
                            txt.isNotEmpty() && BanglaBrain.norm(name) in txt
                        }
                        if (contactNode == null) {
                            return@postDelayed done(Reply("হোয়াটসঅ্যাপে '$name' নামে কাউকে পেলাম না।", Emotion.SAD))
                        }
                        tap(contactNode) { openedChat ->
                            if (!openedChat) return@tap done(Reply("চ্যাট খুলতে পারলাম না।", Emotion.SAD))
                            main.postDelayed({
                                val msgBox = nodes().firstOrNull { it.isEditable && it.isVisibleToUser }
                                if (msgBox == null) {
                                    return@postDelayed done(Reply("মেসেজ লেখার ঘর খুঁজে পেলাম না।", Emotion.SAD))
                                }
                                val msgArgs = Bundle().apply {
                                    putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, message)
                                }
                                msgBox.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, msgArgs)

                                main.postDelayed({
                                    val sendBtn = nodes().firstOrNull { node ->
                                        if (!node.isVisibleToUser) return@firstOrNull false
                                        val lbl = BanglaBrain.norm(label(node))
                                        val id = node.viewIdResourceName?.lowercase() ?: ""
                                        lbl == "send" || lbl == "পাঠান" || "send" in id
                                    }
                                    if (sendBtn != null) {
                                        tap(sendBtn) { sent ->
                                            if (sent) {
                                                done(Reply("বস, অলরেডি $name-এর কাছে মেসেজ পাঠানো হয়ে গেছে!", Emotion.HAPPY))
                                            } else {
                                                done(Reply("সেন্ড বাটনে চাপ দিতে পারলাম না।", Emotion.SAD))
                                            }
                                        }
                                    } else {
                                        done(Reply("মেসেজ লিখেছি, কিন্তু সেন্ড বাটন খুঁজে পেলাম না।", Emotion.SAD))
                                    }
                                }, 500)
                            }, 800)
                        }
                    }, 1200)
                }, 700)
            }
        }, 1800)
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
        val success = Reply("${lock.label} এর লক খুলে দিলাম!", Emotion.HAPPY)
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
        val description = GestureDescription.Builder()
            .addStroke(GestureDescription.StrokeDescription(path, 0, duration))
            .build()
        val sent = dispatchGesture(description, object : GestureResultCallback() {
            override fun onCompleted(gestureDescription: GestureDescription?) = after(true)
            override fun onCancelled(gestureDescription: GestureDescription?) = after(false)
        }, main)
        if (!sent) after(false)
    }

    // ---------------- PIN বসানো ----------------

    private fun enterPin(pin: String, finish: (Reply) -> Unit) {
        val done = Reply("লক খোলার PIN বসিয়ে দিলাম।", Emotion.HAPPY)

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
            if (text.matches(Regex("\\d(\\s+[A-Za-z]+)?"))) keys.putIfAbsent(text[0], node)
        }
        return keys
    }

    private fun tap(node: AccessibilityNodeInfo, after: (Boolean) -> Unit) {
        var target: AccessibilityNodeInfo? = node
        repeat(3) {
            val t = target ?: return@repeat
            if (t.isClickable && t.performAction(AccessibilityNodeInfo.ACTION_CLICK)) {
                return after(true)
            }
            target = t.parent
        }
        val r = Rect()
        node.getBoundsInScreen(r)
        if (r.isEmpty || r.left < 0 || r.top < 0) return after(false)
        val path = Path()
        path.moveTo(r.exactCenterX(), r.exactCenterY())
        path.lineTo(r.exactCenterX() + 1, r.exactCenterY())
        gesture(path, 60, after)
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

    // ---------------- স্ক্রল ----------------

    fun scroll(down: Boolean) {
        val size = screenSize()
        val x = size.x / 2f
        val path = Path()
        path.moveTo(x, size.y * if (down) 0.75f else 0.3f)
        path.lineTo(x, size.y * if (down) 0.3f else 0.75f)
        gesture(path, 300) {}
    }
}
