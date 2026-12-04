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
import androidx.compose.ui.test.swipeUp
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

    /** Bank SMS detection: the Home card, the review list and the settings section. */
    @Test @Config(qualifiers = "w393dp-h852dp-xxhdpi")
    fun detectedPayments() {
        org.junit.Assume.assumeTrue("Only in the autodetect build", com.moneytracker.app.BuildConfig.AUTO_DETECT)
        val app = ApplicationProvider.getApplicationContext<MoneyTrackerApp>()
        runBlocking {
            app.container.repository.loadSampleData()
            val now = System.currentTimeMillis()
            com.moneytracker.app.sms.PaymentDetector.handle(app, "AX-HDFCBK",
                "Sent Rs.450.00 From HDFC Bank A/C *1234 To ZOMATO On 02/12/26 Ref 634512345678", now - 60_000, false)
            com.moneytracker.app.sms.PaymentDetector.handle(app, "AX-AXISBK",
                "INR 1,250.00 debited A/c no. XX9876 02-12-26 UPI/P2M/634512349876/BLINKIT", now - 3_600_000, false)
            com.moneytracker.app.sms.PaymentDetector.handle(app, "BZ-KOTAKB",
                "Received Rs.500.00 in your Kotak Bank AC X5555 from rahul.k@okaxis on 02-12-26.UPI Ref:634500002222.", now - 7_200_000, false)
        }
        ActivityScenario.launch(MainActivity::class.java).use {
            compose.mainClock.advanceTimeBy(1500)
            compose.onRoot().captureRoboImage("screenshots/sms_home_card.png")
            compose.onNodeWithTag("review_card").performClick()
            compose.mainClock.advanceTimeBy(1200)
            compose.onRoot().captureRoboImage("screenshots/sms_review.png")
        }
    }

    /** Tapping the Income / Spent tiles opens History filtered to that type. */
    @Test @Config(qualifiers = "w411dp-h914dp-xxhdpi")
    fun incomeAndSpentTilesOpenFilteredHistory() {
        val app = ApplicationProvider.getApplicationContext<MoneyTrackerApp>()
        runBlocking { app.container.repository.loadSampleData() }
        ActivityScenario.launch(MainActivity::class.java).use {
            compose.mainClock.advanceTimeBy(1500)
            // Scroll the tiles to the middle of the screen, clear of the floating dock
            compose.onRoot().performTouchInput { swipeUp(startY = bottom * 0.7f, endY = bottom * 0.45f, durationMillis = 400) }
            compose.mainClock.advanceTimeBy(1500)
            compose.onNodeWithTag("tile_income").performClick()
            compose.mainClock.advanceTimeBy(1500)
            compose.onNode(hasText("Income") and androidx.compose.ui.test.isSelected()).assertExists()
            compose.onAllNodes(hasText("Monthly salary")).onFirst().assertExists()
            org.junit.Assert.assertTrue(compose.onAllNodes(hasText("Swiggy order")).fetchSemanticsNodes().isEmpty())
            compose.onRoot().captureRoboImage("screenshots/tile_income_history.png")

            tab("Home")
            compose.onNodeWithTag("tile_spent").performClick()
            compose.mainClock.advanceTimeBy(1500)
            compose.onNode(hasText("Expenses") and androidx.compose.ui.test.isSelected()).assertExists()
            org.junit.Assert.assertTrue(compose.onAllNodes(hasText("Monthly salary")).fetchSemanticsNodes().isEmpty())
        }
    }

    @Test @Config(qualifiers = "w411dp-h914dp-xxhdpi")
    fun lightHomeScrolled() = capture("light", emptyList()) {
        compose.onRoot().performTouchInput { swipeUp(startY = bottom * 0.8f, endY = bottom * 0.1f, durationMillis = 300) }
        compose.mainClock.advanceTimeBy(1500)
        compose.onRoot().performTouchInput { swipeUp(startY = bottom * 0.8f, endY = bottom * 0.3f, durationMillis = 300) }
        compose.mainClock.advanceTimeBy(1500)
        compose.onRoot().captureRoboImage("screenshots/light_home_scrolled.png")
    }

    @Test @Config(qualifiers = "w411dp-h914dp-night-xxhdpi")
    fun tallPhoneDark() = capture("dark", listOf("Budgets")) {
        tab("Home")
        // Scroll down to the calendar, so the glass dock sits over busy content
        compose.onRoot().performTouchInput { swipeUp(startY = bottom * 0.8f, endY = bottom * 0.1f, durationMillis = 300) }
        compose.mainClock.advanceTimeBy(1500)
        compose.onRoot().captureRoboImage("screenshots/dark_home_scrolled.png")
    }

    @Test @Config(qualifiers = "w891dp-h411dp-land-xxhdpi")
    fun phoneLandscape() = capture("landscape", listOf("History", "Reports"))

    @Test @Config(qualifiers = "w1280dp-h800dp-land-mdpi")
    fun tablet() = capture("tablet", listOf("Reports", "Bills"))
}
