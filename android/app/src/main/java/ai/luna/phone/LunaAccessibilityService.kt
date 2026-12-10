package ai.luna.phone

import android.accessibilityservice.AccessibilityService
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo

/** Enabled only by the person using the phone in Android Accessibility settings. */
class LunaAccessibilityService : AccessibilityService() {
    override fun onServiceConnected() { super.onServiceConnected(); LunaAccessibilityServiceRef.instance = this }
    override fun onDestroy() { LunaAccessibilityServiceRef.instance = null; super.onDestroy() }
    override fun onAccessibilityEvent(event: AccessibilityEvent?) = Unit
    override fun onInterrupt() = Unit

    fun clickVisibleText(target: String): Boolean {
        val root = rootInActiveWindow ?: return false
        return findAndClick(root, target.trim().lowercase())
    }

    private fun findAndClick(node: AccessibilityNodeInfo, target: String): Boolean {
        val label = (node.text?.toString() ?: node.contentDescription?.toString() ?: "").trim().lowercase()
        if (label.isNotEmpty() && (label == target || label.contains(target))) {
            var clickable: AccessibilityNodeInfo? = node
            while (clickable != null && !clickable.isClickable) clickable = clickable.parent
            if (clickable?.performAction(AccessibilityNodeInfo.ACTION_CLICK) == true) return true
        }
        for (index in 0 until node.childCount) {
            val child = node.getChild(index) ?: continue
            if (findAndClick(child, target)) return true
        }
        return false
    }
}
