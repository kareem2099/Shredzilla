package com.FreeRave.shredzilla.review

import android.content.ComponentName
import android.content.Intent
import androidx.activity.compose.setContent
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.runtime.*
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.core.os.LocaleListCompat
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import com.FreeRave.shredzilla.R
import com.FreeRave.shredzilla.localization.AppText
import com.FreeRave.shredzilla.pro.*
import com.FreeRave.shredzilla.supplements.*
import java.time.*
import java.math.BigDecimal
import com.FreeRave.shredzilla.ui.theme.ShredzillaTheme
import com.FreeRave.shredzilla.ui.glass.GlassBackground
import org.junit.*
import org.junit.runner.RunWith
import org.junit.runners.Parameterized

@RunWith(Parameterized::class)
class SupplementJourneyTest(private val language: String) {
    @get:Rule val compose = createEmptyComposeRule()
    private val inst get() = InstrumentationRegistry.getInstrumentation()
    private lateinit var host: ActivityScenario<AppCompatActivity>
    @Test fun fractionalStockSurvivesProExpiryAndUndo() {
        Assume.assumeTrue(inst is StoreCaptureRunner)
        val ctx = inst.targetContext
        check(ctx.packageName.endsWith(".storecapture"))
        val uid = "supplement-ui-$language"
        ctx.deleteSharedPreferences("supplements_$uid")
        inst.runOnMainSync { AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(language)) }
        host = ActivityScenario.launch(Intent().setComponent(ComponentName(ctx.packageName,
            "com.FreeRave.shredzilla.review.LocalizationCaptureActivity")))
        compose.waitUntil(15000) { AppText.locale.language == language }
        var source by mutableStateOf(ProSource.AD_TIME)
        host.onActivity { a -> a.setContent {
            CompositionLocalProvider(LocalProAccess provides ProAccess(source)) {
                ShredzillaTheme(dynamicColor = false) { GlassBackground { SupplementScreen(uid) {} } }
            }
        } }
        fun click(label: Int) = compose.onNodeWithText(AppText.text(label)).performScrollTo().performClick()
        click(R.string.sup_add)
        click(R.string.sup_protein)
        compose.onNodeWithText(AppText.text(R.string.sup_qty)).performScrollTo().performTextReplacement("0.5")
        androidx.test.espresso.Espresso.closeSoftKeyboard()
        click(R.string.sup_track)
        compose.onNodeWithText(AppText.text(R.string.sup_stock)).performScrollTo().performTextInput("3")
        androidx.test.espresso.Espresso.closeSoftKeyboard()
        click(R.string.sup_save)
        compose.runOnIdle { source = ProSource.NONE }
        click(R.string.sup_take)
        fun left(amount: Double) = AppText.text(R.string.sup_left,
            java.text.NumberFormat.getNumberInstance(AppText.locale).format(amount)+" "+AppText.text(R.string.sup_scoop))
        compose.onNodeWithText(left(2.5)).performScrollTo().assertIsDisplayed()
        compose.onNodeWithText(AppText.text(R.string.sup_undo),substring=true).performScrollTo().performClick()
        compose.onNodeWithText(left(3.0)).performScrollTo().assertIsDisplayed()
    }
    @Test fun phonePostsOneLocalizedReminderWithThreeActions() {
        Assume.assumeTrue(inst is StoreCaptureRunner)
        val ctx = inst.targetContext
        check(ctx.packageName.endsWith(".storecapture"))
        val uid = "notification-$language"
        val manager = ctx.getSystemService(android.app.NotificationManager::class.java)
        inst.runOnMainSync { AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(language)) }
        host = ActivityScenario.launch(Intent().setComponent(ComponentName(ctx.packageName,
            "com.FreeRave.shredzilla.review.LocalizationCaptureActivity")))
        compose.waitUntil(15000) { AppText.locale.language == language }
        val slot = Slot(quantity = BigDecimal("1.5"),timing = Timing.CLOCK,
            time = LocalTime.now().minusSeconds(2),offset = 0, days = DayOfWeek.entries.toSet())
        val item = Supplement(name = "Example",unit = PortionUnit.SCOOP,slots = listOf(slot),balance = null,capacity = null)
        val store = SupplementStore(ctx,uid)
        try {
            store.update { Planner(items = listOf(item)) }
            SupplementAlerts.sync(ctx,uid,deliver = true)
            SupplementAlerts.sync(ctx,uid,deliver = true)
            compose.waitUntil(5000) { manager.activeNotifications.any { it.tag?.startsWith("$uid/") == true } }
            val n = manager.activeNotifications.single { it.tag?.startsWith("$uid/") == true }.notification
            Assert.assertEquals(listOf(R.string.sup_take,R.string.sup_later,R.string.sup_skip).map { AppText.text(it) },
                n.actions.map { it.title.toString() })
            Assert.assertEquals(portion(slot.quantity,item.unit),n.extras.getCharSequence(android.app.Notification.EXTRA_TEXT).toString())
        } finally {
            SupplementAlerts.stop(ctx,uid)
            ctx.deleteSharedPreferences("supplements_$uid")
        }
    }
    @After fun reset() {
        if (::host.isInitialized) {
            host.close()
            inst.runOnMainSync { AppCompatDelegate.setApplicationLocales(LocaleListCompat.getEmptyLocaleList()) }
        }
    }
    companion object { @JvmStatic @Parameterized.Parameters(name="{0}") fun locales() = listOf("en","ar","de","ru","fr") }
}
