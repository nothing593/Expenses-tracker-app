package com.moneytracker.app.screens

import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureRoboImage
import com.moneytracker.app.MainActivity
import com.moneytracker.app.MoneyTrackerApp
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Renders the main screens at phone, tall phone, landscape and tablet sizes.
 * Run with: ./gradlew :app:testDebugUnitTest --tests '*ScreenshotTest*'
 * Images are written to app/screenshots/.
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ScreenshotTest {
    @get:Rule val compose = createEmptyComposeRule()

    private fun tab(label: String) {
        compose.onNode(hasText(label) and SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab))
            .performClick()
        compose.mainClock.advanceTimeBy(1500)
    }

    private fun capture(prefix: String, tabs: List<String>, extra: (() -> Unit)? = null) {
        val app = ApplicationProvider.getApplicationContext<MoneyTrackerApp>()
        runBlocking { app.container.repository.loadSampleData() }
        ActivityScenario.launch(MainActivity::class.java).use {
            compose.waitForIdle()
            Thread.sleep(300)
            compose.mainClock.advanceTimeBy(1500)
            compose.onRoot().captureRoboImage("screenshots/${prefix}_home.png")
            tabs.forEach { tab ->
                tab(tab)
                compose.mainClock.advanceTimeBy(1500)
                compose.onRoot().captureRoboImage("screenshots/${prefix}_${tab.lowercase()}.png")
            }
            extra?.invoke()
        }
    }

    @Test @Config(qualifiers = "w360dp-h640dp-xhdpi")
    fun smallPhone() = capture("small_phone", listOf("History", "Reports", "Budgets", "Bills")) {
        tab("Bills")
        compose.onNodeWithTag("fab").performClick()
        compose.mainClock.advanceTimeBy(1000)
        compose.onRoot().captureRoboImage("screenshots/small_phone_add_bill.png")
    }

    @Test @Config(qualifiers = "w411dp-h914dp-xxhdpi")
    fun tallPhone() = capture("tall_phone", listOf("Reports")) {
        tab("Home")
        compose.onNodeWithTag("fab").performClick()
        compose.mainClock.advanceTimeBy(1000)
        compose.onRoot().captureRoboImage("screenshots/tall_phone_add_expense.png")
    }

    @Test @Config(qualifiers = "w411dp-h914dp-night-xxhdpi")
    fun tallPhoneDark() = capture("dark", listOf("Budgets"))

    @Test @Config(qualifiers = "w891dp-h411dp-land-xxhdpi")
    fun phoneLandscape() = capture("landscape", listOf("History", "Reports"))

    @Test @Config(qualifiers = "w1280dp-h800dp-land-mdpi")
    fun tablet() = capture("tablet", listOf("Reports", "Bills"))
}
