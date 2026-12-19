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

    // ---------------- অপেক্ষা করে খোঁজা ----------------

    fun isBusy() = busy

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
        fun visit(node: AccessibilityNodeInfo) {
            if (out.size >= limit) return
            out.add(node)
            for (i in 0 until node.childCount) {
                val child = node.getChild(i) ?: continue
                visit(child)
            }
        }
        rootInActiveWindow?.let { visit(it) }
        return out
    }

    /** স্ক্রিনে দেখা যাচ্ছে এমন লেখা। পাসওয়ার্ড আর টাইপ করার ঘর বাদ। */
    fun screenLines(): List<String> = walk()
        .filter { it.isVisibleToUser && !it.isPassword && !it.isEditable }
        .mapNotNull { (it.text ?: it.contentDescription)?.toString() }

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

    // ---------------- স্ক্রিনের যেকোনো বোতামে ক্লিক ----------------

    private val riskyWords = listOf(
        "pay", "payment", "পেমেন্ট", "send money", "টাকা পাঠান", "টাকা পাঠাও", "transfer",
        "ট্রান্সফার", "delete", "ডিলিট", "মুছুন", "buy now", "কিনুন", "purchase", "confirm order",
        "uninstall", "আনইনস্টল", "factory reset", "ফ্যাক্টরি রিসেট"
    ).map { BanglaBrain.norm(it) }

    private fun isRisky(text: String): Boolean = riskyWords.any { text.contains(it) }

    /** দৃশ্যমান লেখা বা বোতামের নাম মিলিয়ে চাপে। টাকা-পয়সা বা মুছে ফেলার বোতাম চাপে না। */
    fun clickByText(target: String, done: (Reply) -> Unit) {
        val wanted = BanglaBrain.norm(target)
        if (currentPackage() == packageName) {
            return done(Reply("আমার নিজের স্ক্রিনের বোতাম আমি চাপি না। যে অ্যাপে চাপবো সেটা খুলে বলো।"))
        }
        if (isRisky(wanted)) return done(riskyReply())
        val rows = nodes().filter { it.isVisibleToUser && !it.isPassword }
        val exact = rows.filter { BanglaBrain.norm(label(it)) == wanted }
        val loose = rows.filter {
            val l = BanglaBrain.norm(label(it))
            l.contains(wanted) && l.length <= wanted.length + 20
        }
        val pick = exact.ifEmpty { loose }.minByOrNull { top(it) }
            ?: return done(
                Reply("\"$target\" লেখা বা বোতাম স্ক্রিনে পেলাম না। স্ক্রিনে যেমন লেখা আছে ঠিক তেমন বলো।", Emotion.SAD)
            )
        if (isRisky(BanglaBrain.norm(label(pick)))) return done(riskyReply())
        tap(pick) { ok ->
            done(
                if (ok) Reply("\"$target\"-এ চাপ দিলাম।", Emotion.HAPPY)
                else Reply("\"$target\" পেয়েছি, কিন্তু চাপতে পারলাম না।", Emotion.SAD)
            )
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

    // ---------------- স্ক্রল ----------------

    fun scroll(down: Boolean, after: (Boolean) -> Unit) {
        val size = screenSize()
        val x = size.x / 2f
        val path = Path()
        path.moveTo(x, size.y * if (down) 0.75f else 0.3f)
        path.lineTo(x, size.y * if (down) 0.3f else 0.75f)
        gesture(path, 300, after)
    }
}
