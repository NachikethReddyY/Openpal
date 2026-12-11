package com.openpal.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.openpal.app.data.AppCatalog
import com.openpal.app.data.Store
import com.openpal.app.ui.apps.MyAppsScreen
import com.openpal.app.ui.components.OpenPalMark
import com.openpal.app.ui.components.bouncyClick
import com.openpal.app.ui.home.HomeScreen
import com.openpal.app.ui.onboarding.OnboardingScreen
import com.openpal.app.ui.theme.OP
import com.openpal.app.ui.theme.OpenPalTheme
import com.openpal.app.ui.timer.TimerScreen

enum class Tab { HOME, APPS, TIMER }

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
        )
        setContent { OpenPalTheme { Root() } }
    }

    override fun onResume() {
        super.onResume()
        Store.housekeeping()
    }
}

@Composable
private fun Root() {
    val ctx = LocalContext.current
    val state by Store.state.collectAsState()
    LaunchedEffect(Unit) { AppCatalog.load(ctx) }
    Box(Modifier.fillMaxSize().background(OP.Black)) {
        AnimatedContent(state.onboarded, label = "root", transitionSpec = { fadeIn(tween(500)) togetherWith fadeOut(tween(300)) }) { onboarded ->
            if (!onboarded) OnboardingScreen(onDone = {}) else Tabs()
        }
    }
}

@Composable
private fun Tabs() {
    var tab by rememberSaveable { mutableStateOf(Tab.HOME) }
    BackHandler(tab != Tab.HOME) { tab = Tab.HOME }
    Box(Modifier.fillMaxSize()) {
        AnimatedContent(tab, label = "tabs", transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(160)) }) { t ->
            when (t) {
                Tab.HOME -> HomeScreen(onNavigateToApps = { tab = Tab.APPS })
                Tab.APPS -> MyAppsScreen()
                Tab.TIMER -> TimerScreen()
            }
        }
        BottomBar(tab, Modifier.align(Alignment.BottomCenter)) { tab = it }
    }
}

/** Height reserved by the bottom bar; screens add this as bottom content padding. */
val BottomBarHeight = 110.dp

@Composable
private fun BottomBar(current: Tab, modifier: Modifier, onSelect: (Tab) -> Unit) {
    Box(
        modifier.fillMaxWidth()
            .background(Brush.verticalGradient(listOf(Color.Transparent, Color(0xE6000000), Color.Black)))
            .navigationBarsPadding()
            .padding(top = 18.dp, bottom = 6.dp),
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
            TabItem("Home", current == Tab.HOME, { OpenPalMark(28.dp, if (current == Tab.HOME) OP.Mint else Color(0xFFB0B0B0), 4.dp) }) { onSelect(Tab.HOME) }
            TabItem("My apps", current == Tab.APPS, { Icon(Icons.Filled.GridView, null, tint = if (current == Tab.APPS) OP.Mint else Color(0xFFB0B0B0), modifier = Modifier.size(30.dp)) }) { onSelect(Tab.APPS) }
            TabItem("Timer", current == Tab.TIMER, { Icon(Icons.Filled.Timer, null, tint = if (current == Tab.TIMER) OP.Mint else Color(0xFFB0B0B0), modifier = Modifier.size(30.dp)) }) { onSelect(Tab.TIMER) }
        }
    }
}

@Composable
private fun TabItem(label: String, selected: Boolean, icon: @Composable () -> Unit, onClick: () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.bouncyClick(onClick = onClick)) {
        Box(
            Modifier.clip(RoundedCornerShape(50)).background(if (selected) Color(0xFF1F2C24) else Color.Transparent)
                .padding(horizontal = 26.dp, vertical = 8.dp),
            contentAlignment = Alignment.Center,
        ) { icon() }
        Text(label, color = if (selected) OP.Mint else Color(0xFFB0B0B0), fontSize = 14.sp, style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(top = 4.dp))
    }
}
