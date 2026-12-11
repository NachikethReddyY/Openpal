package com.openpal.app.ui.block

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import com.openpal.app.MainActivity
import com.openpal.app.data.AppCatalog
import com.openpal.app.data.Store
import com.openpal.app.engine.BlockDecision
import com.openpal.app.engine.BlockEngine
import com.openpal.app.engine.BlockKind
import com.openpal.app.service.Permissions
import com.openpal.app.ui.theme.OpenPalTheme

/** Full-screen block page shown over a blocked app or website. */
class BlockActivity : ComponentActivity() {

    private val pkgState = mutableStateOf("")
    private val siteState = mutableStateOf<String?>(null)
    private val guardState = mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Store.init(this); AppCatalog.init(this)
        enableEdgeToEdge(SystemBarStyle.dark(android.graphics.Color.TRANSPARENT), SystemBarStyle.dark(android.graphics.Color.TRANSPARENT))
        read(intent)
        setContent {
            OpenPalTheme {
                val state by Store.state.collectAsState()
                val pkg = pkgState.value
                val site = siteState.value
                val guard = guardState.value
                val decision = remember(pkg, site, state, guard) {
                    if (guard) BlockDecision(BlockKind.NEVER_ALLOWED, "Hard mode", state.session?.endsAt, hardMode = true,
                        detail = "OpenPal's settings are locked while hard mode is on.")
                    else (if (site != null) BlockEngine.decideSite(site) else BlockEngine.decideApp(this, pkg))
                        ?: BlockDecision(BlockKind.SESSION, "Focus", null)
                }
                BackHandler { close() }
                BlockScreen(
                    appLabel = if (guard) "Settings" else site ?: AppCatalog.label(pkg),
                    appIcon = if (site == null) AppCatalog.icon(pkg) else null,
                    decision = decision,
                    unblocksToday = state.unblocksToday[Store.dayKey(System.currentTimeMillis())] ?: 0,
                    onClose = { close() },
                    onUnblock = { minutes ->
                        Store.grantUnblock(if (site != null) "site:$site" else pkg, minutes)
                        if (site == null) packageManager.getLaunchIntentForPackage(pkg)?.let {
                            startActivity(it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                        }
                        finish()
                    },
                    onOpenApp = {
                        startActivity(Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP))
                        finish()
                    },
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        read(intent)
    }

    private fun read(i: Intent) {
        pkgState.value = i.getStringExtra(EXTRA_PKG) ?: ""
        siteState.value = i.getStringExtra(EXTRA_SITE)
        guardState.value = i.getBooleanExtra(EXTRA_HARD_GUARD, false)
    }

    private fun close() {
        Permissions.goHome(this)
        finish()
    }

    companion object {
        const val EXTRA_PKG = "pkg"
        const val EXTRA_SITE = "site"
        const val EXTRA_HARD_GUARD = "hard_guard"
    }
}
