package com.FreeRave.shredzilla.review

import android.content.ComponentName
import android.content.Intent
import android.graphics.Bitmap
import androidx.activity.compose.setContent
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.core.os.LocaleListCompat
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import com.FreeRave.shredzilla.R
import com.FreeRave.shredzilla.localization.AppText
import com.FreeRave.shredzilla.models.LoggedSet
import com.FreeRave.shredzilla.pro.*
import com.FreeRave.shredzilla.screens.settings.UnitSystem
import com.FreeRave.shredzilla.screens.today.*
import com.FreeRave.shredzilla.ui.glass.GlassBackground
import com.FreeRave.shredzilla.ui.theme.ShredzillaTheme
import com.FreeRave.shredzilla.utils.*
import org.junit.*
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.runner.RunWith
import org.junit.runners.Parameterized
import java.io.File
import java.util.concurrent.atomic.AtomicInteger

/** Real localized UI, in the separate network-disabled capture app only. */
@RunWith(Parameterized::class)
class DeloadJourneyTest(private val language: String) {
    @get:Rule val compose = createEmptyComposeRule()
    private val instrumentation get() = InstrumentationRegistry.getInstrumentation()
    private val context get() = instrumentation.targetContext
    private lateinit var scenario: ActivityScenario<AppCompatActivity>
    private val now = System.currentTimeMillis()
    private val today = dateKeyOf(now)
    private val prior = shiftDateKey(today, -3)!!
    private val history get() = mapOf("bench_press" to (1..3).map { i ->
        LoggedSet("s$i", prior, "bench_press", 8, 100.0, "", now - 3 * 86_400_000L + i * 1000)
    })

    @Before fun launch() {
        assumeTrue(instrumentation is StoreCaptureRunner)
        check(context.packageName.endsWith(".storecapture"))
        instrumentation.runOnMainSync { AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(language)) }
        scenario = ActivityScenario.launch(Intent().setComponent(ComponentName(context.packageName,
            "com.FreeRave.shredzilla.review.LocalizationCaptureActivity")))
        compose.waitUntil(15_000) { AppText.locale.language == language }
    }

    @After fun close() {
        if (::scenario.isInitialized) {
            scenario.close()
            instrumentation.runOnMainSync { AppCompatDelegate.setApplicationLocales(LocaleListCompat.getEmptyLocaleList()) }
        }
    }

    private fun showPlan(pro: Boolean = true, active: DeloadPeriod? = null,
                         upcoming: DeloadPeriod? = null, cancel: (String) -> Unit = {},
                         end: () -> Unit = {}, saved: (DeloadPeriod) -> Unit = {}, cycle: (Int) -> Unit = {}) {
        scenario.onActivity { activity -> activity.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, 1.3f),
                LocalProAccess provides ProAccess(if (pro) ProSource.LIFETIME else ProSource.NONE)) {
                ShredzillaTheme(dynamicColor = false) { GlassBackground {
                    DeloadPlanSheet(history, { "Bench Press" }, UnitSystem.METRIC, active, upcoming, active != null,
                        DeloadStyle.CLASSIC, 60, DeloadReturnMode.MATCH_LAST, 6, listOfNotNull(active), emptySet(),
                        saved, end, cancel, cycle, {})
                } }
            }
        } }
        compose.waitForIdle()
    }

    @Test fun readyPlanHasVisibleActionAndCustomizationIsOnlyAppliedOnSave() {
        var saved: DeloadPeriod? = null
        var cycle: Int? = null
        showPlan(saved = { saved = it }, cycle = { cycle = it })
        compose.onNodeWithTag("deload-save").assertIsDisplayed()
        compose.onNodeWithText(AppText.text(R.string.deload_cycle_title)).assertDoesNotExist()
        screenshot("ready")
        assertNoTextOverflow()
        compose.onNodeWithTag("deload-customize").performScrollTo().performClick()
        compose.onNodeWithText(AppText.text(R.string.deload_cycle_every_weeks, 4)).performScrollTo().performClick()
        assertNull(cycle)
        assertNull(saved)
        compose.onNodeWithTag("deload-save").assertIsDisplayed().performClick()
        compose.runOnIdle { assertEquals(4, cycle); assertNotNull(saved) }
    }

    @Test fun endingEarlyExplainsTheConsequenceAndCanBeCancelled() {
        val ended = AtomicInteger()
        showPlan(active = createSevenDayDeloadPeriod(now, DeloadStyle.CLASSIC), end = { ended.incrementAndGet() })
        compose.onNodeWithText(AppText.text(R.string.deload_end_early)).performScrollTo().performClick()
        compose.onNodeWithText(AppText.text(R.string.deload_end_confirm_body)).assertIsDisplayed()
        screenshot("end-confirmation")
        compose.onNodeWithText(AppText.text(R.string.deload_keep_active)).performClick()
        compose.runOnIdle { assertEquals(0, ended.get()) }
        compose.onNodeWithText(AppText.text(R.string.deload_end_early)).performClick()
        compose.onAllNodesWithText(AppText.text(R.string.deload_end_early)).onLast().performClick()
        compose.runOnIdle { assertEquals(1, ended.get()) }
    }

    @Test fun freePlanExplainsManualWeightsAndNeverRequiresProToStart() {
        var saved: DeloadPeriod? = null
        showPlan(pro = false, saved = { saved = it })
        compose.onNodeWithText(AppText.text(R.string.deload_summary_free)).performScrollTo().assertIsDisplayed()
        screenshot("free")
        assertNoTextOverflow()
        compose.onNodeWithTag("deload-save").assertIsDisplayed().performClick()
        compose.runOnIdle { assertNotNull(saved); assertEquals(DeloadStyle.CLASSIC, saved!!.style) }
    }

    @Test fun scheduledWeekKeepsItsDatesAndCancellationCanBeAbandoned() {
        val scheduled = createSevenDayDeloadPeriod(nextWeekStartMillis(now), DeloadStyle.CLASSIC)
        var cancelled: String? = null
        var saved: DeloadPeriod? = null
        showPlan(upcoming = scheduled, cancel = { cancelled = it }, saved = { saved = it })
        compose.onNodeWithText(AppText.text(R.string.deload_cancel_scheduled)).performScrollTo().performClick()
        compose.onNodeWithText(AppText.text(R.string.deload_cancel_confirm_body)).assertIsDisplayed()
        compose.onNodeWithText(AppText.text(R.string.deload_keep_scheduled)).performClick()
        compose.runOnIdle { assertNull(cancelled) }
        compose.onNodeWithTag("deload-save").performClick()
        compose.runOnIdle { assertEquals(scheduled.startDate, saved?.startDate); assertNull(cancelled) }
    }

    @Test fun activePeriodShowsDaysInsteadOfAnUnmetWeeklyGoal() {
        val period = DeloadPeriod(shiftDateKey(today, -2)!!, shiftDateKey(today, 4)!!)
        val opened = AtomicInteger()
        scenario.onActivity { activity -> activity.setContent {
            ShredzillaTheme(dynamicColor = false) { GlassBackground {
                WeeklyGoalCard(WeeklyProgress(weekKeyOf(now), 1, 4, 3, 0, true), {},
                    activePeriod = period, todayKey = today, onOpenTraining = { opened.incrementAndGet() })
            } }
        } }
        compose.onNodeWithContentDescription(AppText.text(R.string.deload_day_progress, 3, 7)).assertExists()
        compose.onNodeWithText("1/4").assertDoesNotExist()
        compose.onNodeWithText(AppText.text(R.string.deload_training_action)).performClick()
        compose.runOnIdle { assertEquals(1, opened.get()) }
        screenshot("active")
    }

    private fun assertNoTextOverflow() {
        val nodes = compose.onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsActions.GetTextLayoutResult),
            useUnmergedTree = true).fetchSemanticsNodes()
        compose.runOnIdle {
            nodes.forEach { node ->
                val results = mutableListOf<TextLayoutResult>()
                node.config[SemanticsActions.GetTextLayoutResult].action?.invoke(results)
                results.forEach { layout ->
                    // The paragraph can include unused horizontal space beyond the measured Text.
                    // Check actual line bounds rather than treating that blank space as clipped text.
                    for (line in 0 until layout.lineCount) {
                        val lineWidth = layout.getLineRight(line) - layout.getLineLeft(line)
                        assertTrue("Clipped $language text: ${layout.layoutInput.text}; width=$lineWidth, size=${layout.size}",
                            lineWidth <= layout.size.width + 1f)
                        assertTrue("Clipped $language text: ${layout.layoutInput.text}; bottom=${layout.getLineBottom(line)}, size=${layout.size}",
                            layout.getLineBottom(line) <= layout.size.height + 1f)
                    }
                }
            }
        }
    }

    private fun screenshot(state: String) {
        compose.waitForIdle()
        instrumentation.uiAutomation.takeScreenshot()?.let { bitmap ->
            File(context.cacheDir, "deload-$language-$state.png").outputStream().use {
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)
            }
        }
    }

    companion object {
        @JvmStatic @Parameterized.Parameters(name = "{0}") fun languages() = listOf("en", "ar", "ru", "de", "fr")
    }
}
