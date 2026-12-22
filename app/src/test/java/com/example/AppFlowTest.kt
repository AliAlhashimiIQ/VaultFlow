package com.example

import android.content.Context
import android.provider.Settings
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.rules.ExternalResource
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The real activity with its real database: a new person sets a budget, logs a lunch and looks around. */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "en-rUS-w411dp-h891dp-port-notnight-420dpi")
class AppFlowTest {
    /** Gives the test phone the app ID that the sample code below was signed for. */
    @get:Rule(order = 0) val phone = object : ExternalResource() {
        override fun before() {
            Settings.Secure.putString(ApplicationProvider.getApplicationContext<Context>().contentResolver, Settings.Secure.ANDROID_ID, "vaultflow-test")
        }
    }

    @get:Rule(order = 1) val compose = createAndroidComposeRule<MainActivity>()

    private fun wait(text: String) = compose.waitUntilAtLeastOneExists(hasText(text), 10_000)
    private fun tap(text: String) { wait(text); compose.onAllNodesWithText(text).onLast().performClick() }

    @Test fun firstRunToFirstEntry() {
        tap("Next")
        wait("How much do you want to live on each month?")
        compose.onNode(hasSetTextAction()).performTextInput("900000")
        compose.onNodeWithText("Next").performClick()
        tap("Start")
        // The setup screens also say "Left today", so wait for something only the main screen has.
        compose.waitUntilAtLeastOneExists(hasContentDescription("Add an entry"), 10_000)

        compose.onNode(hasContentDescription("Add an entry")).performClick()
        wait("New entry")
        listOf("1", "2", "000").forEach { compose.onAllNodesWithText(it).onLast().performClick() }
        compose.onNodeWithText("Food").performClick()
        compose.onNode(hasContentDescription("Save")).performClick()
        wait("Left today")
        compose.waitUntilAtLeastOneExists(hasText("12,000", substring = true), 10_000)
        compose.onRoot().captureRoboImage("build/screens/flow-today.png")

        tap("History"); wait("Search notes, categories or amounts")
        tap("Reports"); wait("Where it went")
        tap("Plan"); wait("New goal")
        tap("Today")
        compose.onNode(hasContentDescription("Settings")).performClick()
        wait("Monthly budget")
        compose.onAllNodesWithText("VaultFlow Pro").onFirst().performClick()
        wait("Goals")

        // Pasting the seller's whole message must unlock Pro, and it must stay unlocked after the message is stored.
        compose.onNode(hasSetTextAction()).performScrollTo().performTextInput("Thank you! Your code:\n\nVF1.MEUCIQDmrnMSoIizMmg9tA0EUeh4V2zLFPTZqQ2FLpja9S1byAIgMFm7uXHrbo1oshWMWXKOovQ6bfkWaSg4GVXzwbxn-ww\n\nPaste it into the app.")
        compose.onNodeWithText("Use this code").performScrollTo().performClick()
        wait("Pro is on")
        compose.activityRule.scenario.recreate()
        wait("Pro is on")
        compose.onRoot().captureRoboImage("build/screens/flow-after-recreate.png")
    }
}
