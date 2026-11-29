package com.naol.chickenbot

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.graphics.Path
import android.view.accessibility.AccessibilityEvent

class TapService : AccessibilityService() {

    override fun onServiceConnected() {
        inst = this
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {}

    override fun onInterrupt() {}

    override fun onDestroy() {
        inst = null
        super.onDestroy()
    }

    companion object {
        @Volatile
        var inst: TapService? = null

        fun tap(x: Float, y: Float) {
            val s = inst ?: return
            val p = Path().apply { moveTo(x, y) }
            val g = GestureDescription.Builder()
                .addStroke(GestureDescription.StrokeDescription(p, 0, 20))
                .build()
            s.dispatchGesture(g, null, null)
        }
    }
}
