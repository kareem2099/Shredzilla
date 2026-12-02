package com.FreeRave.shredzilla.review

import android.content.ComponentName
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Bitmap
import android.view.View
import androidx.activity.compose.setContent
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.onNodeWithTag
import com.FreeRave.shredzilla.screens.programs.ProgramsScreen
import com.FreeRave.shredzilla.screens.exercises.ExercisesScreen
import com.FreeRave.shredzilla.utils.SetPrefill
import com.FreeRave.shredzilla.ui.glass.GlassBackground
import com.FreeRave.shredzilla.ui.theme.ShredzillaTheme
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.core.os.LocaleListCompat
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import com.FreeRave.shredzilla.R
import com.FreeRave.shredzilla.localization.AppText
import com.FreeRave.shredzilla.localization.catalogText
import com.FreeRave.shredzilla.models.exerciseIdOf
import com.FreeRave.shredzilla.models.workoutPrograms
import com.FreeRave.shredzilla.screens.settings.LengthUnit
import com.FreeRave.shredzilla.screens.settings.UnitSystem
import com.FreeRave.shredzilla.utils.parseDecimalInput
import org.junit.After
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import java.io.File
import java.util.Locale

/** Never launches the user's real app or connects to Firebase/AdMob. */
class LocalizationTest {
    @get:Rule val compose = createEmptyComposeRule()
    private val instrumentation get() = InstrumentationRegistry.getInstrumentation()
    private val context get() = instrumentation.targetContext
    private var scenario: ActivityScenario<AppCompatActivity>? = null
    private val languages = linkedMapOf("ar" to "العربية", "de" to "Deutsch", "fr" to "Français", "ru" to "Русский", "en" to "English")

    @Before fun launchIsolatedApp() {
        assumeTrue(instrumentation is StoreCaptureRunner)
        check(context.packageName.endsWith(".storecapture"))
        scenario = ActivityScenario.launch(Intent().setComponent(ComponentName(context.packageName,
            "com.FreeRave.shredzilla.review.LocalizationCaptureActivity")))
        compose.waitForIdle()
    }

    @After fun resetLanguage() {
        if (scenario != null) {
            instrumentation.runOnMainSync { AppCompatDelegate.setApplicationLocales(LocaleListCompat.getEmptyLocaleList()) }
            scenario?.close()
        }
    }

    @Test fun pickerRecreatesActivityAndRestoresLanguage() {
        val originalIds = workoutPrograms.flatMap { it.days }.flatMap { it.exercises }.map(::exerciseIdOf)
        for ((tag, nativeName) in languages) {
            compose.onNodeWithText(AppText.text(R.string.language)).performClick()
            // The picker shows the current language both in its row and dialog; click the last match.
            compose.onAllNodes(androidx.compose.ui.test.hasText(nativeName)).fetchSemanticsNodes().let {
                compose.onAllNodes(androidx.compose.ui.test.hasText(nativeName))[it.lastIndex].performClick()
            }
            compose.waitUntil(15_000) { AppText.locale.language == tag }
            compose.waitForIdle()
            compose.onNodeWithText(AppText.text(R.string.text_email)).assertExists()
            scenario!!.onActivity { activity ->
                assertEquals(tag, activity.resources.configuration.locales[0].language)
                assertEquals(if (tag == "ar") View.LAYOUT_DIRECTION_RTL else View.LAYOUT_DIRECTION_LTR,
                    activity.resources.configuration.layoutDirection)
            }
            assertEquals(originalIds, workoutPrograms.flatMap { it.days }.flatMap { it.exercises }.map(::exerciseIdOf))
            assertEquals("cm", LengthUnit.CENTIMETRES.storedValue)
            assertEquals("METRIC", UnitSystem.METRIC.name)
            if (tag != "en") assertNotEquals("Bench Press", catalogText("Bench Press"))
            assertEquals("My custom exercise", catalogText("My custom exercise"))
            val image = compose.onRoot().captureToImage().asAndroidBitmap()
            File(context.cacheDir, "language-$tag-login.png").outputStream().use { image.compress(Bitmap.CompressFormat.PNG, 100, it) }
            scenario!!.recreate()
            compose.waitForIdle()
            scenario!!.onActivity { assertEquals(tag, it.resources.configuration.locales[0].language) }
        }
    }

    @Test fun translatedScreensRenderInEveryLanguage() {
        for (tag in languages.keys) {
            instrumentation.runOnMainSync { AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(tag)) }
            compose.waitUntil(15_000) { AppText.locale.language == tag }
            compose.waitForIdle()
            for (page in listOf("home", "today", "workout", "history", "records", "body", "programs", "library")) {
                scenario!!.onActivity { activity -> activity.setContent {
                    ShredzillaTheme(dynamicColor = false) {
                        Box(Modifier.testTag("localized-screen")) {
                            GlassBackground {
                                when (page) {
                                    "programs" -> ProgramsScreen(null, emptySet(), { _, _ -> }, {})
                                    // No exercises of its own yet, so it opens on the full catalog by muscle
                                    "library" -> ExercisesScreen(
                                        exercisesDisplayInfo = emptyList(), searchQuery = "", onSearchQueryChange = {}, onCreateExercise = {},
                                        onNavigateBack = {}, onDeleteExercise = {}, onRecordExercise = { _, _ -> }, prefillFor = { SetPrefill() },
                                        isTimerRunning = false, timerRemainingSeconds = 0, timerTotalSeconds = 0, onCloseTimer = {},
                                        unitSystem = UnitSystem.METRIC, onOpenExercise = {}
                                    )
                                    else -> StorePage(page)
                                }
                            }
                        }
                    }
                } }
                compose.mainClock.autoAdvance = false
                compose.mainClock.advanceTimeBy(1000)
                compose.waitForIdle()
                val bitmap = compose.onNodeWithTag("localized-screen").captureToImage().asAndroidBitmap()
                File(context.cacheDir, "language-$tag-$page.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
                compose.mainClock.autoAdvance = true
            }
        }
    }

    @Test fun everyTranslationFormatsAndPluralRulesWork() {
        val format = Regex("%(\\d+)\\\$[-+0-9.]*([sdf])")
        for (tag in languages.keys) {
            val config = Configuration(context.resources.configuration).apply { setLocale(Locale.forLanguageTag(tag)) }
            val resources = context.createConfigurationContext(config).resources
            for (field in R.string::class.java.declaredFields) {
                val id = field.getInt(null)
                val value = resources.getString(id)
                val matches = format.findAll(value).toList()
                if (matches.isNotEmpty()) {
                    val args = arrayOfNulls<Any>(matches.maxOf { it.groupValues[1].toInt() })
                    for (m in matches) args[m.groupValues[1].toInt() - 1] = when (m.groupValues[2]) {
                        "d" -> 3
                        "f" -> 3.5
                        else -> "3"
                    }
                    val result = resources.getString(id, *args)
                    assertFalse("Unexpanded format: $tag/${field.name}", format.containsMatchIn(result))
                }
            }
            for (count in listOf(0, 1, 2, 3, 5, 11, 21, 22, 25, 101)) {
                for (field in R.plurals::class.java.declaredFields) {
                    val result = resources.getQuantityString(field.getInt(null), count, count)
                    assertFalse(result.isBlank())
                    assertFalse(format.containsMatchIn(result))
                }
            }
            if (tag == "ru") {
                assertTrue(resources.getQuantityString(R.plurals.count_sets, 1, 1).contains("подход"))
                assertTrue(resources.getQuantityString(R.plurals.count_sets, 2, 2).contains("подхода"))
                assertTrue(resources.getQuantityString(R.plurals.count_sets, 5, 5).contains("подходов"))
            }
        }
        assertEquals(40.5, parseDecimalInput("٤٠٫٥")!!, 0.0001)
        assertEquals(40.5, parseDecimalInput("40,5")!!, 0.0001)
    }
}
