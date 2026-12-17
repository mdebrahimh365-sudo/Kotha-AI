package com.example.kothaai

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.graphics.Path
import android.os.Build
import android.view.accessibility.AccessibilityEvent

class KothaAccessibilityService : AccessibilityService() {

    companion object {
        @Volatile
        var instance: KothaAccessibilityService? = null
            private set

        fun isServiceEnabled(): Boolean = instance != null
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        // ভয়েস কমান্ড অনুযায়ী অন-ডিমান্ড অ্যাকশন পরিচালিত হয়
    }

    override fun onInterrupt() {
        // সার্ভিস সাময়িক বিঘ্নিত হলে
    }

    override fun onDestroy() {
        if (instance === this) {
            instance = null
        }
        super.onDestroy()
    }

    fun executeGlobalNavigation(action: GlobalNavAction): Boolean {
        return when (action) {
            GlobalNavAction.HOME -> performGlobalAction(GLOBAL_ACTION_HOME)
            GlobalNavAction.BACK -> performGlobalAction(GLOBAL_ACTION_BACK)
            GlobalNavAction.RECENTS -> performGlobalAction(GLOBAL_ACTION_RECENTS)
            GlobalNavAction.SCROLL_DOWN -> performVerticalSwipe(scrollDown = true)
            GlobalNavAction.SCROLL_UP -> performVerticalSwipe(scrollDown = false)
        }
    }

    private fun performVerticalSwipe(scrollDown: Boolean): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.N) return false

        val metrics = resources.displayMetrics
        val centerX = metrics.widthPixels / 2f
        val startY = if (scrollDown) metrics.heightPixels * 0.72f else metrics.heightPixels * 0.30f
        val endY = if (scrollDown) metrics.heightPixels * 0.28f else metrics.heightPixels * 0.75f

        val path = Path().apply {
            moveTo(centerX, startY)
            lineTo(centerX, endY)
        }

        val stroke = GestureDescription.StrokeDescription(path, 0L, 280L)
        val gesture = GestureDescription.Builder()
            .addStroke(stroke)
            .build()

        return dispatchGesture(gesture, null, null)
    }
}
