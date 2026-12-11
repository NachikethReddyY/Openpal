package com.openpal.app

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.test.core.app.ApplicationProvider
import com.github.takahirom.roborazzi.captureRoboImage
import com.openpal.app.data.AppCatalog
import com.openpal.app.data.Store
import com.openpal.app.engine.BlockDecision
import com.openpal.app.engine.BlockKind
import com.openpal.app.ui.apps.MyAppsScreen
import com.openpal.app.ui.block.BlockScreen
import com.openpal.app.ui.home.HomeScreen
import com.openpal.app.ui.onboarding.OnboardingScreen
import com.openpal.app.ui.theme.OP
import com.openpal.app.ui.theme.OpenPalTheme
import com.openpal.app.ui.timer.TimerScreen
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xxhdpi", application = android.app.Application::class)
class ScreensTest {
    @get:Rule val rule = createComposeRule()

    @Before fun setup() {
        val ctx = ApplicationProvider.getApplicationContext<android.app.Application>()
        Store.init(ctx); AppCatalog.init(ctx)
        val apps = listOf("com.google.android.youtube", "com.instagram.android", "com.discord", "com.reddit.frontpage", "com.epicgames.fortnite", "com.twitter.android")
        Store.completeOnboarding(apps, listOf("com.google.android.calculator", "com.google.android.apps.maps"))
        val now = System.currentTimeMillis()
        Store.update { it.copy(focusDays = (0..9).map { d -> Store.dayKey(now - d * Store.DAY) }.toSet()) }
    }

    private fun shot(name: String, content: @Composable () -> Unit) {
        rule.setContent { OpenPalTheme { Box(Modifier.fillMaxSize().background(OP.Black)) { content() } } }
        rule.mainClock.advanceTimeBy(1500)
        rule.onRoot().captureRoboImage("../../design/android-screens/$name.png")
    }

    @Test fun home() = shot("home") { HomeScreen(onNavigateToApps = {}) }
    @Test fun homeSession() { Store.startSession(20, true); shot("home_session") { HomeScreen(onNavigateToApps = {}) } }
    @Test fun apps() = shot("myapps") { MyAppsScreen() }
    @Test fun timer() = shot("timer") { TimerScreen() }
    @Test fun onboarding() = shot("onboarding") { OnboardingScreen(onDone = {}) }
    @Test fun block() = shot("block") {
        BlockScreen("YouTube", null, BlockDecision(BlockKind.SESSION, "Deep study", System.currentTimeMillis() + 23 * 60_000), 1, {}, {}, {})
    }
}
