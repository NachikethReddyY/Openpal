package com.openpal.app.service

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.os.Handler
import android.os.Looper
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import com.openpal.app.data.AppCatalog
import com.openpal.app.data.Store
import com.openpal.app.engine.BlockEngine
import com.openpal.app.ui.block.BlockActivity

/**
 * Watches which app is in the foreground and shows the block screen when the
 * BlockEngine says so. Also reads the address bar of common browsers for site blocking.
 */
class BlockerService : AccessibilityService() {

    private val handler = Handler(Looper.getMainLooper())
    private var currentPkg: String? = null
    private var lastShownAt = 0L
    private var lastShownKey = ""
    private var lastUrlCheck = 0L
    private var lastGuard = 0L

    private val tick = object : Runnable {
        override fun run() {
            Store.housekeeping()
            currentPkg?.let { check(it, countOpen = false) }
            handler.postDelayed(this, 4_000)
        }
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        Store.init(this)
        AppCatalog.init(this)
        running = true
        handler.post(tick)
    }

    override fun onDestroy() {
        running = false
        handler.removeCallbacksAndMessages(null)
        super.onDestroy()
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        event ?: return
        val pkg = event.packageName?.toString() ?: return
        when (event.eventType) {
            AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED -> {
                if (pkg == "com.android.systemui") return
                if (pkg in GUARDED && guardSettings()) return
                val changed = pkg != currentPkg
                if (BlockEngine.isLauncherOrSafe(pkg, packageName)) {
                    // Our own BlockActivity sits on top of the blocked app: keep tracking that app.
                    val isBlockScreen = pkg == packageName && event.className?.toString()?.contains("BlockActivity") == true
                    if (!isBlockScreen) currentPkg = pkg
                    return
                }
                currentPkg = pkg
                check(pkg, countOpen = changed)
                if (pkg in BROWSERS) checkUrl(pkg)
            }
            AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED -> {
                if (pkg in GUARDED) { guardSettings(); return }
                if (pkg in BROWSERS && pkg == currentPkg) checkUrl(pkg)
            }
        }
    }

    /** Is any hard-mode protection running right now? */
    private fun hardModeActive(now: Long = System.currentTimeMillis()): Boolean {
        val s = Store.value
        if (s.session?.let { it.hardMode && it.endsAt > now } == true) return true
        return s.rules.any { it.hardMode && BlockEngine.isRuleActive(this, it, now) }
    }

    /**
     * Hard mode lockdown: while hard mode is active, settings screens that mention OpenPal
     * (accessibility toggle, app info, uninstall dialog) are closed immediately.
     */
    private fun guardSettings(): Boolean {
        val now = System.currentTimeMillis()
        if (now - lastGuard < 400) return false
        lastGuard = now
        if (!hardModeActive(now)) return false
        val root = rootInActiveWindow ?: return false
        val hits = runCatching { root.findAccessibilityNodeInfosByText(getString(com.openpal.app.R.string.app_name)) }.getOrNull()
        if (hits.isNullOrEmpty()) return false
        performGlobalAction(GLOBAL_ACTION_BACK)
        performGlobalAction(GLOBAL_ACTION_HOME)
        handler.postDelayed({
            startActivity(Intent(this, BlockActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                .putExtra(BlockActivity.EXTRA_PKG, "com.android.settings")
                .putExtra(BlockActivity.EXTRA_HARD_GUARD, true))
        }, 250)
        return true
    }

    private fun check(pkg: String, countOpen: Boolean) {
        if (BlockEngine.isLauncherOrSafe(pkg, packageName)) return
        if (countOpen) Store.recordOpen(pkg)
        val d = BlockEngine.decideApp(this, pkg) ?: return
        show(pkg, null, d.kind.name)
    }

    private fun checkUrl(pkg: String) {
        val now = System.currentTimeMillis()
        if (now - lastUrlCheck < 700) return
        lastUrlCheck = now
        val root = rootInActiveWindow ?: return
        val url = findUrl(root, pkg) ?: return
        val d = BlockEngine.decideSite(url) ?: return
        performGlobalAction(GLOBAL_ACTION_BACK)
        show(pkg, BlockEngine.hostOf(url), d.kind.name)
    }

    private fun findUrl(root: AccessibilityNodeInfo, pkg: String): String? {
        val ids = listOf("$pkg:id/url_bar", "$pkg:id/mozac_browser_toolbar_url_view", "$pkg:id/url",
            "$pkg:id/location_bar_edit_text", "$pkg:id/address_bar_edit_text", "$pkg:id/search_box")
        for (id in ids) {
            val nodes = runCatching { root.findAccessibilityNodeInfosByViewId(id) }.getOrNull() ?: continue
            val text = nodes.firstOrNull()?.text?.toString()
            if (!text.isNullOrBlank()) return text
        }
        return null
    }

    private fun show(pkg: String, site: String?, kind: String) {
        val now = System.currentTimeMillis()
        val key = "$pkg|$site|$kind"
        if (key == lastShownKey && now - lastShownAt < 1_500) return
        lastShownKey = key
        lastShownAt = now
        val i = Intent(this, BlockActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_NO_ANIMATION)
            .putExtra(BlockActivity.EXTRA_PKG, pkg)
            .putExtra(BlockActivity.EXTRA_SITE, site)
        startActivity(i)
    }

    override fun onInterrupt() {}

    companion object {
        @Volatile var running = false
        val GUARDED = setOf(
            "com.android.settings", "com.google.android.packageinstaller", "com.android.packageinstaller",
            "com.google.android.permissioncontroller", "com.samsung.android.packageinstaller",
            "com.miui.securitycenter", "com.android.vending",
        )
        val BROWSERS = setOf(
            "com.android.chrome", "com.chrome.beta", "com.chrome.dev", "org.mozilla.firefox",
            "com.brave.browser", "com.microsoft.emmx", "com.sec.android.app.sbrowser",
            "com.opera.browser", "com.duckduckgo.mobile.android", "com.vivaldi.browser",
        )
    }
}
