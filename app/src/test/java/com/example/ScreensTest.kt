package com.example

import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import com.example.data.local.entity.DebtEntity
import com.example.data.local.entity.RecurringEntity
import com.example.data.local.entity.SavingsGoalEntity
import com.example.data.local.entity.TransactionEntity
import com.example.data.local.entity.UserSettingsEntity
import com.example.domain.ProFeature
import com.example.domain.ProStatus
import com.example.prefs.AppPrefs
import com.example.pro.Period
import com.example.pro.ProOffer
import com.example.ui.InAppDirection
import com.example.ui.Tab
import com.example.ui.Tabs
import com.example.ui.screens.AddScreen
import com.example.ui.screens.CategoriesScreen
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.LockScreen
import com.example.ui.screens.OnboardingScreen
import com.example.ui.screens.PlanActions
import com.example.ui.screens.PlanScreen
import com.example.ui.screens.ProScreen
import com.example.ui.screens.ReportsScreen
import com.example.ui.screens.SettingsActions
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.TodayScreen
import com.example.ui.theme.Glaze
import com.example.ui.theme.VaultTheme
import com.example.ui.viewmodel.VaultState
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Draws every screen in four settings, so a crash or a broken layout is seen before a phone is. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], application = android.app.Application::class)
abstract class ScreensTest(private val look: Look) {
    enum class Look(val qualifiers: String, val font: Float = 1f) {
        en("en-rUS-w411dp-h891dp-port-notnight-420dpi"),
        ar("ar-rIQ-ldrtl-w411dp-h891dp-port-notnight-420dpi"),
        endark("en-rUS-w411dp-h891dp-port-night-420dpi"),
        /** A small phone with Arabic text at 1.5 times the size. */
        big("ar-rIQ-ldrtl-w360dp-h700dp-port-notnight-320dpi", 1.5f)
    }

    @get:Rule val compose = createComposeRule()

    private val ar get() = look == Look.ar || look == Look.big

    private fun shot(name: String, glaze: Glaze = Glaze.LAPIS, before: () -> Unit = {}, content: @Composable () -> Unit) {
        RuntimeEnvironment.setQualifiers(look.qualifiers)
        RuntimeEnvironment.setFontScale(look.font)
        compose.setContent { Localized { VaultTheme("SYSTEM", glaze, content) } }
        compose.waitForIdle()
        before()
        compose.waitForIdle()
        compose.onAllNodes(isRoot()).onLast().captureRoboImage("build/screens/${look.name}-$name.png")
    }

    /** The same locale the activity would set, Western digits included. */
    @Composable
    private fun Localized(content: @Composable () -> Unit) {
        val base = LocalContext.current
        val results = checkNotNull(LocalActivityResultRegistryOwner.current)
        AppPrefs(base).language = if (ar) "ar" else "en"
        val context = AppPrefs.localized(base)
        CompositionLocalProvider(LocalContext provides context, LocalActivityResultRegistryOwner provides results, LocalConfiguration provides context.resources.configuration) { InAppDirection(content) }
    }

    @Composable
    private fun InTabs(tab: Tab, content: @Composable (androidx.compose.foundation.layout.PaddingValues) -> Unit) =
        Tabs(tab, {}, {}, remember { SnackbarHostState() }, content)

    private object NoPlan : PlanActions {
        override fun saveGoal(goal: SavingsGoalEntity, firstDeposit: Double) = Unit
        override fun deleteGoal(goal: SavingsGoalEntity) = Unit
        override fun moveIntoGoal(goal: SavingsGoalEntity, amount: Double) = Unit
        override fun saveBill(item: RecurringEntity) = Unit
        override fun deleteBill(item: RecurringEntity) = Unit
        override fun saveDebt(item: DebtEntity) = Unit
        override fun deleteDebt(item: DebtEntity) = Unit
        override fun needPro(feature: ProFeature) = Unit
    }

    private object NoSettings : SettingsActions {
        override val lockEnabled = false
        override val reminderEnabled = true
        override val reminderHour = 21
        override fun edit(change: (UserSettingsEntity) -> UserSettingsEntity) = Unit
        override fun setLanguage(language: String) = Unit
        override fun setLock(enabled: Boolean) = Unit
        override fun setReminder(enabled: Boolean, hour: Int) = Unit
        override fun export(csv: Boolean) = Unit
        override fun import() = Unit
        override fun erase() = Unit
        override fun needPro(feature: ProFeature?) = Unit
        override fun openCategories() = Unit
    }

    private fun today(name: String, state: VaultState, glaze: Glaze = Glaze.LAPIS) =
        shot(name, glaze) { InTabs(Tab.TODAY) { TodayScreen(state, it, {}, {}, {}, {}, {}, {}, {}) } }

    @Test fun today() = today("today", Sample.state(ar))
    @Test fun todayOver() = today("today-over", Sample.state(ar, overspent = true, pro = ProStatus(false, 3)))
    @Test fun todayEmpty() = today("today-empty", Sample.state(ar, empty = true))
    @Test fun todayPomegranate() = today("today-pomegranate", Sample.state(ar), Glaze.POMEGRANATE)

    @Test fun add() {
        var saved: TransactionEntity? = null
        shot("add", before = {
            listOf("2", "5", "000", "+", "7", "5", "00").forEach { compose.onAllNodesWithText(it).onLast().performClick() }
            compose.onNodeWithText(if (ar) "أكل" else "Food").performClick()
        }) { AddScreen(Sample.state(ar), null, {}, { saved = it }, {}, {}, {}) }
        compose.onNode(androidx.compose.ui.test.hasContentDescription(if (ar) "حفظ" else "Save")).performClick()
        assertNotNull(saved)
        assertEquals(32_500.0, saved!!.amount, 0.0)
        assertEquals(1L, saved!!.categoryId)
    }

    @Test fun addEmpty() = shot("add-empty") { AddScreen(Sample.state(ar, empty = true), null, {}, {}, {}, {}, {}) }
    @Test fun history() = shot("history") { InTabs(Tab.HISTORY) { HistoryScreen(Sample.state(ar), it, null, {}, {}, {}) } }
    @Test fun reports() = Sample.state(ar).let { s -> shot("reports") { InTabs(Tab.REPORTS) { ReportsScreen(s, Sample.report(s), 0, it, {}, {}, {}, {}) } } }

    @Test fun reportsAll() {
        assumeTrue(look == Look.en || look == Look.ar)
        val s = Sample.state(ar)
        RuntimeEnvironment.setQualifiers(look.qualifiers.replace("h891dp", "h1700dp"))
        compose.setContent { Localized { VaultTheme("SYSTEM") { InTabs(Tab.REPORTS) { ReportsScreen(s, Sample.report(s), 0, it, {}, {}, {}, {}) } } } }
        compose.onRoot().captureRoboImage("build/screens/${look.name}-reports-all.png")
    }

    @Test fun goals() = shot("goals") { InTabs(Tab.PLAN) { PlanScreen(Sample.state(ar), it, 0, {}, NoPlan) } }
    @Test fun goalForm() = shot("goal-form", before = { compose.onAllNodesWithText(if (ar) "هدف جديد" else "New goal").onFirst().performClick() }) {
        InTabs(Tab.PLAN) { PlanScreen(Sample.state(ar, empty = true), it, 0, {}, NoPlan) }
    }
    @Test fun bills() = shot("bills") { InTabs(Tab.PLAN) { PlanScreen(Sample.state(ar), it, 1, {}, NoPlan) } }
    @Test fun debts() = shot("debts") { InTabs(Tab.PLAN) { PlanScreen(Sample.state(ar), it, 2, {}, NoPlan) } }
    @Test fun payDebt() = shot("debt-pay", before = { compose.onNodeWithText(if (ar) "أحمد" else "Ahmed").performClick() }) { InTabs(Tab.PLAN) { PlanScreen(Sample.state(ar), it, 2, {}, NoPlan) } }
    @Test fun settings() = shot("settings") { SettingsScreen(Sample.state(ar, pro = ProStatus(false, 5)), NoSettings, false) {} }
    @Test fun look() = shot("settings-look", before = { compose.onAllNodesWithText(if (ar) "الألوان" else "Theme").onFirst().performClick() }) { SettingsScreen(Sample.state(ar), NoSettings, false) {} }
    @Test fun categories() = shot("categories") { CategoriesScreen(Sample.state(ar), {}, {}, { _, _ -> }, {}) }
    @Test fun setupStart() = shot("setup-1") { OnboardingScreen(Sample.today, onLanguage = {}, onFinish = { _, _, _ -> }) }
    @Test fun setupBudget() = shot("setup-2") { OnboardingScreen(Sample.today, 1, "1100000", {}) { _, _, _ -> } }
    @Test fun setupPayday() = shot("setup-3") { OnboardingScreen(Sample.today, 2, "1100000", {}) { _, _, _ -> } }
    @Test fun pro() = shot("pro") { ProScreen(ProStatus(false, 5), ProFeature.GOALS, listOf(ProOffer("a", Period.ONCE, "25,000 IQD")), true, "K7QP-2MXA", {}, { false }, {}) }
    @Test fun proPlay() = shot("pro-play") { ProScreen(ProStatus(false, 0), null, listOf(ProOffer("a", Period.ONCE, "$29.99"), ProOffer("b", Period.YEARLY, "$9.99")), false, "K7QP-2MXA", {}, { false }, {}) }
    @Test fun lock() = shot("lock") { LockScreen {} }
}

// One class per look, so Gradle can run them side by side.
class ScreensEnglishTest : ScreensTest(Look.en)
class ScreensArabicTest : ScreensTest(Look.ar)
class ScreensDarkTest : ScreensTest(Look.endark)
class ScreensBigTextTest : ScreensTest(Look.big)
