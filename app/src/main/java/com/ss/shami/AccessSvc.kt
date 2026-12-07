package com.ss.shami
import android.accessibilityservice.*
import android.graphics.*
import android.os.Bundle
import android.view.accessibility.*
class AccessSvc : AccessibilityService() {
    companion object { var inst: AccessSvc? = null }
    override fun onServiceConnected() { inst = this }
    override fun onAccessibilityEvent(e: AccessibilityEvent?) {}
    override fun onInterrupt() {}
    override fun onDestroy() { inst = null; super.onDestroy() }

    fun pkg(): String = rootInActiveWindow?.packageName?.toString() ?: ""
    fun dump(): String {
        val r = rootInActiveWindow ?: return "(no screen)"
        val sb = StringBuilder("PACKAGE: ${r.packageName}\n")
        walk(r, sb, intArrayOf(0)); return sb.toString()
    }
    private fun walk(n: AccessibilityNodeInfo?, sb: StringBuilder, cnt: IntArray) {
        if (n == null || cnt[0] > 120) return
        val t = (n.text ?: n.contentDescription)?.toString()?.take(80) ?: ""
        if (t.isNotBlank() || n.isClickable || n.isEditable) {
            val b = Rect(); n.getBoundsInScreen(b)
            sb.append("- \"$t\"").append(if (n.isClickable) " [click]" else "").append(if (n.isEditable) " [input]" else "")
                .append(" @${b.centerX()},${b.centerY()}\n"); cnt[0]++
        }
        for (i in 0 until n.childCount) walk(n.getChild(i), sb, cnt)
    }
    private fun find(n: AccessibilityNodeInfo?, t: String, out: MutableList<AccessibilityNodeInfo>) {
        if (n == null) return
        val s = (n.text ?: n.contentDescription)?.toString() ?: ""
        if (s.contains(t, true)) out.add(n)
        for (i in 0 until n.childCount) find(n.getChild(i), t, out)
    }
    fun tapText(t: String): Boolean {
        val l = mutableListOf<AccessibilityNodeInfo>(); find(rootInActiveWindow, t, l)
        for (n in l) {
            var p: AccessibilityNodeInfo? = n
            while (p != null && !p.isClickable) p = p.parent
            if (p != null && p.performAction(AccessibilityNodeInfo.ACTION_CLICK)) return true
        }
        val n = l.firstOrNull() ?: return false
        val b = Rect(); n.getBoundsInScreen(b); return tap(b.centerX().toFloat(), b.centerY().toFloat())
    }
    fun tap(x: Float, y: Float) = swipe(x, y, x, y, 50)
    fun swipe(x1: Float, y1: Float, x2: Float, y2: Float, ms: Long = 350): Boolean {
        val p = Path().apply { moveTo(x1, y1); lineTo(x2, y2) }
        return dispatchGesture(GestureDescription.Builder().addStroke(GestureDescription.StrokeDescription(p, 0, ms)).build(), null, null)
    }
    fun scroll(down: Boolean): Boolean {
        val m = resources.displayMetrics; val w = m.widthPixels / 2f; val h = m.heightPixels
        return if (down) swipe(w, h * 0.7f, w, h * 0.3f) else swipe(w, h * 0.3f, w, h * 0.7f)
    }
    private fun input(): AccessibilityNodeInfo? {
        rootInActiveWindow?.findFocus(AccessibilityNodeInfo.FOCUS_INPUT)?.let { return it }
        val l = ArrayList<AccessibilityNodeInfo>()
        fun w(n: AccessibilityNodeInfo?) { if (n == null) return; if (n.isEditable) l.add(n); for (i in 0 until n.childCount) w(n.getChild(i)) }
        w(rootInActiveWindow); return l.firstOrNull()
    }
    fun type(t: String): Boolean {
        val n = input() ?: return false
        val a = Bundle().apply { putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, t) }
        return n.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, a)
    }
    fun enter(): Boolean = input()?.performAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_IME_ENTER.id) ?: false
    fun global(a: Int) = performGlobalAction(a)
}
