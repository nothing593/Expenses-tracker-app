package com.moneytracker.app.screens

import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeRight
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
        compose.onNode(hasContentDescription(label) and SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab))
            .performClick()
        compose.mainClock.advanceTimeBy(1500)
    }

    /** Neighbouring tabs stay composed for smooth swiping, so pick the button that's actually on screen. */
    private fun clickVisibleFab() {
        val width = compose.onRoot().fetchSemanticsNode().size.width
        val fabs = compose.onAllNodesWithTag("fab")
        val index = fabs.fetchSemanticsNodes().indexOfFirst { it.boundsInRoot.left >= 0f && it.boundsInRoot.right <= width }
        fabs[index].performClick()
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
        clickVisibleFab()
        compose.mainClock.advanceTimeBy(1000)
        compose.onRoot().captureRoboImage("screenshots/small_phone_add_bill.png")
    }

    @Test @Config(qualifiers = "w411dp-h914dp-xxhdpi")
    fun tallPhone() = capture("tall_phone", listOf("Reports")) {
        tab("Home")
        compose.onNodeWithTag("add_expense").performClick()
        compose.mainClock.advanceTimeBy(1000)
        compose.onRoot().captureRoboImage("screenshots/tall_phone_add_expense.png")
    }

    /** Swipe between tabs with a finger, long-press a transaction, and mark a bill paid. */
    @Test @Config(qualifiers = "w393dp-h852dp-xxhdpi")
    fun gestures() {
        val app = ApplicationProvider.getApplicationContext<MoneyTrackerApp>()
        runBlocking { app.container.repository.loadSampleData() }
        ActivityScenario.launch(MainActivity::class.java).use {
            compose.mainClock.advanceTimeBy(1500)
            // Swipe right-to-left: Home -> History
            compose.onRoot().performTouchInput { swipeLeft(startX = right - 20f, endX = left + 20f, durationMillis = 250) }
            compose.mainClock.advanceTimeBy(1500)
            compose.onNode(hasText("Transactions")).assertExists()
            compose.onRoot().captureRoboImage("screenshots/gesture_swiped_to_history.png")

            // Long-press the first transaction row
            compose.onAllNodes(hasText("Swiggy order", substring = true)).onFirst().performTouchInput { longClick() }
            compose.mainClock.advanceTimeBy(800)
            compose.onNode(hasText("Delete")).assertExists()
            compose.onRoot().captureRoboImage("screenshots/gesture_long_press_menu.png")
            compose.onNode(hasText("Delete")).performClick()
            compose.mainClock.advanceTimeBy(800)

            // Swipe back left-to-right: History -> Home
            compose.onRoot().performTouchInput { swipeRight(startX = left + 20f, endX = right - 20f, durationMillis = 250) }
            compose.mainClock.advanceTimeBy(1500)
            compose.onNodeWithTag("add_expense").assertExists()

            // Tap Penny: she squishes and says something about the numbers
            compose.onNodeWithTag("penny").performClick()
            compose.mainClock.advanceTimeBy(700)
            compose.onRoot().captureRoboImage("screenshots/gesture_penny_quip.png")

            // Mark a bill paid and catch the check mark animation
            tab("Bills")
            compose.mainClock.autoAdvance = false
            compose.onAllNodes(hasText("Paid")).onFirst().performClick()
            // The payment is saved on a background thread; wait in real time without letting
            // the animation clock run past the short-lived check mark.
            var tries = 0
            while (compose.onAllNodes(hasText("Jio Fiber paid")).fetchSemanticsNodes().isEmpty() && tries++ < 200) {
                Thread.sleep(25)
                compose.mainClock.advanceTimeByFrame()
            }
            compose.mainClock.advanceTimeBy(600)
            compose.onRoot().captureRoboImage("screenshots/gesture_bill_paid_check.png")
        }
    }

    @Test @Config(qualifiers = "w411dp-h914dp-night-xxhdpi")
    fun tallPhoneDark() = capture("dark", listOf("Budgets"))

    @Test @Config(qualifiers = "w891dp-h411dp-land-xxhdpi")
    fun phoneLandscape() = capture("landscape", listOf("History", "Reports"))

    @Test @Config(qualifiers = "w1280dp-h800dp-land-mdpi")
    fun tablet() = capture("tablet", listOf("Reports", "Bills"))
}
