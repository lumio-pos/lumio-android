package com.app.lumio.owner

import android.accessibilityservice.AccessibilityServiceInfo
import android.app.Activity
import android.app.LocaleManager
import android.content.Intent
import android.os.LocaleList
import android.view.accessibility.AccessibilityWindowInfo
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.Popup
import androidx.test.filters.SdkSuppress
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.runner.lifecycle.ActivityLifecycleMonitorRegistry
import androidx.test.runner.lifecycle.Stage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import org.junit.After
import org.junit.Before
import org.junit.Test

/**
 * Gives the app another language than the phone has. The activity gets it the same way as the language of the
 * phone, and the phone itself keeps its own. Android 14 is the first that tells TalkBack the language of a window.
 */
@SdkSuppress(minSdkVersion = 34)
class MainActivityTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val app = instrumentation.targetContext
    private val languages = app.getSystemService(LocaleManager::class.java)

    @Before
    fun startInEnglish() {
        val automation = instrumentation.uiAutomation
        // Without this flag `windows` is empty.
        automation.serviceInfo = automation.serviceInfo.apply {
            flags = flags or AccessibilityServiceInfo.FLAG_RETRIEVE_INTERACTIVE_WINDOWS
        }
        usePhone(language = "en-US", fontScale = 1f)
    }

    @After
    fun restorePhone() {
        val activity = activity()
        instrumentation.runOnMainSync { activity?.finish() }
        languages.applicationLocales = LocaleList.getEmptyLocaleList()
        shell("settings put system font_scale 1.0")
        // Or the change reaches the activity of the next test.
        runBlocking { waitUntil(1f) { app.resources.configuration.fontScale } }
    }

    @Test
    fun theAppIsIndonesianOnAnEnglishPhone() = runBlocking {
        open()

        assertEverythingIsIndonesian(fontScale = 1f)
    }

    @Test
    fun theAppIsIndonesianFromLeftToRightOnAnArabicPhoneWithLargeText() = runBlocking {
        usePhone(language = "ar-EG", fontScale = 1.3f)
        open()

        assertEverythingIsIndonesian(fontScale = 1.3f)
    }

    @Test
    fun anOpenAppStaysIndonesianWhenThePhoneChanges() = runBlocking {
        open()
        waitUntil(1f) { activity()?.resources?.configuration?.fontScale }

        usePhone(language = "ar-EG", fontScale = 1.3f)

        waitUntil(1.3f) { activity()?.resources?.configuration?.fontScale }
        assertEverythingIsIndonesian(fontScale = 1.3f)
    }

    private suspend fun assertEverythingIsIndonesian(fontScale: Float) {
        val indonesian = Seen(
            language = "id-ID",
            direction = LayoutDirection.Ltr,
            fontScale = fontScale,
            copy = "Salin",
            minutes = "Coba lagi dalam 8 menit.",
        )
        val seen = mutableMapOf<String, Seen>()
        val activity = checkNotNull(activity())
        withContext(Dispatchers.Main) {
            val view = ComposeView(activity)
            view.setContent {
                seen["screen"] = seen()
                Dialog(onDismissRequest = {}) { seen["dialog"] = seen() }
                Popup { seen["popup"] = seen() }
            }
            activity.setContentView(view)
        }

        waitUntil(mapOf("screen" to indonesian, "dialog" to indonesian, "popup" to indonesian)) { seen.toMap() }
        waitUntil(setOf("id-ID")) { languagesForTalkBack() }
    }

    /** What a part of the screen gets from Android. The last text has a number, which follows the language too. */
    private data class Seen(
        val language: String,
        val direction: LayoutDirection,
        val fontScale: Float,
        val copy: String,
        val minutes: String,
    )

    @Composable
    private fun seen() = Seen(
        language = LocalConfiguration.current.locales.toLanguageTags(),
        direction = LocalLayoutDirection.current,
        fontScale = LocalDensity.current.fontScale,
        copy = stringResource(android.R.string.copy),
        minutes = stringResource(R.string.sign_in_too_many_attempts, 8),
    )

    private fun languagesForTalkBack() = instrumentation.uiAutomation.windows
        .filter { it.type == AccessibilityWindowInfo.TYPE_APPLICATION && it.root?.packageName == app.packageName }
        .map { it.locales.toLanguageTags() }
        .toSet()

    /** Waits until the app has both, so that the activity does not start with the old ones. */
    private fun usePhone(language: String, fontScale: Float) = runBlocking {
        languages.applicationLocales = LocaleList.forLanguageTags(language)
        shell("settings put system font_scale $fontScale")
        waitUntil(language to fontScale) {
            // The list is empty for a moment while the language changes.
            app.resources.configuration.run { locales[0]?.toLanguageTag() to this.fontScale }
        }
    }

    private fun open() {
        instrumentation.startActivitySync(
            Intent(app, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        )
    }

    /** The one in front, because a change of the phone creates the activity again. */
    private fun activity(): Activity? {
        var found: Activity? = null
        instrumentation.runOnMainSync {
            found = ActivityLifecycleMonitorRegistry.getInstance().getActivitiesInStage(Stage.RESUMED).singleOrNull()
        }
        return found
    }
}
