package com.sakinah.tasbih

import android.graphics.Bitmap
import android.os.ParcelFileDescriptor
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.lifecycle.ViewModelProvider
import androidx.test.platform.app.InstrumentationRegistry
import com.sakinah.tasbih.ui.SakinahViewModel
import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/** Sharing a card from the home screen and from the reader, as far as the phone's share sheet. */
class ShareFlowTest {
    @get:Rule val rule = createAndroidComposeRule<MainActivity>()

    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context = instrumentation.targetContext

    private fun waitTag(tag: String) = rule.waitUntil(15_000) {
        rule.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()
    }

    private fun shell(command: String): String =
        ParcelFileDescriptor.AutoCloseInputStream(instrumentation.uiAutomation.executeShellCommand(command))
            .bufferedReader().use { it.readText() }

    private fun topActivity(): String =
        shell("dumpsys activity activities").lineSequence().firstOrNull { "topResumedActivity" in it }.orEmpty()

    private fun capture(name: String) {
        rule.waitForIdle()
        instrumentation.waitForIdleSync()
        Thread.sleep(350)
        val bitmap = requireNotNull(instrumentation.uiAutomation.takeScreenshot())
        val directory = File(context.getExternalFilesDir(null), "share-flow-evidence").apply { mkdirs() }
        File(directory, "$name.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        bitmap.recycle()
    }

    /**
     * The calendar's day sheet offers a season's card. Any month on screen holds the 13th, 14th or
     * 15th of some Hijri month, a white day or, in Ramadan and Dhu al-Hijjah, a season of its own.
     */
    @Test fun aCalendarDayInASeasonSharesItsCard() {
        waitTag("nav_calendar")
        rule.onNodeWithTag("nav_calendar").performClick()
        waitTag("calendar_pager")
        val digits = "٠١٢٣٤٥٦٧٨٩"
        fun hijriDay(description: String): Int? = description.split("، ")
            .firstOrNull { it.trim().endsWith("هـ") }
            ?.trim()?.substringBefore(' ')
            ?.map { c -> digits.indexOf(c).takeIf { it >= 0 }?.digitToChar() ?: c }
            ?.joinToString("")?.toIntOrNull()
        val isMidMonth = SemanticsMatcher("a day from the 13th to the 15th of a Hijri month") { node ->
            node.config.getOrNull(SemanticsProperties.ContentDescription).orEmpty()
                .any { hijriDay(it) in 13..15 }
        }
        // The pager keeps the months on either side composed: take a day on the month in view.
        val inView = { rule.onNodeWithTag("calendar_pager").fetchSemanticsNode().boundsInRoot }
        fun shown() = rule.onAllNodes(isMidMonth).fetchSemanticsNodes()
            .indexOfFirst { inView().contains(it.boundsInRoot.center) }
        rule.waitUntil(15_000) { shown() >= 0 }
        rule.onAllNodes(isMidMonth)[shown()].performClick()
        waitTag("calendar_day_sheet")
        capture("calendar-day-sheet")
        waitTag("calendar_share_occasion")
        rule.onNodeWithTag("calendar_share_occasion").performClick()
        waitTag("share_preview")
        rule.onNodeWithText(context.getString(R.string.share_occasion)).assertExists()
        rule.onNodeWithTag("share_send").assertIsEnabled()
        capture("calendar-occasion-sheet")
    }

    @Test fun homeSharesTheDaysCardAsAPictureAndKeepsTheSheetOpen() {
        waitTag("home_featured")
        rule.onNodeWithTag("home_share").performClick()
        waitTag("share_preview")
        rule.onNodeWithText(context.getString(R.string.share_today)).assertExists()
        rule.onNodeWithTag("share_moments").assertExists()
        capture("home-sheet")

        rule.onNodeWithText(context.getString(R.string.share_size_post)).performScrollTo().performClick()
        rule.onNodeWithText(context.getString(R.string.share_theme_night)).performScrollTo().performClick()
        waitTag("share_preview")
        capture("home-sheet-post-night")

        val folder = File(context.cacheDir, "share").apply { deleteRecursively() }
        rule.onNodeWithTag("share_send").performScrollTo().assertIsEnabled().performClick()
        rule.waitUntil(15_000) { folder.listFiles()?.any { it.name.endsWith(".png") && it.length() > 10_000 } == true }
        // The phone's share sheet comes up; leaving it returns to the card, still open to send again.
        rule.waitUntil(15_000) { "intentresolver" in topActivity() || "ResolverActivity" in topActivity() }
        Thread.sleep(500)
        shell("input keyevent KEYCODE_BACK")
        rule.waitUntil(15_000) { "com.sakinah.tasbih/" in topActivity() }
        waitTag("share_sheet")
    }

    /** The paper and the frame are chosen from pictures, and the next card opens on them. */
    @Test fun aCardsPaperAndFrameAreChosenFromPicturesAndKept() {
        // The row scrolls sideways inside the sheet that scrolls down: bring the row up, then the picture.
        fun choose(row: String, tag: String) {
            rule.onNodeWithTag(row).performScrollTo()
            rule.onNodeWithTag(tag).performScrollTo().performClick()
        }
        waitTag("home_featured")
        rule.onNodeWithTag("home_share").performClick()
        waitTag("share_preview")
        choose("share_backdrops", "share_backdrop_pattern")
        choose("share_frames", "share_frame_stars")
        rule.onNodeWithTag("share_backdrop_pattern").assertIsSelected()
        rule.onNodeWithTag("share_frame_stars").assertIsSelected()
        waitTag("share_preview")
        capture("home-sheet-paper")
        // Closed and opened again, the sheet keeps the choice.
        shell("input keyevent KEYCODE_BACK")
        rule.waitUntil(15_000) { rule.onAllNodesWithTag("share_sheet").fetchSemanticsNodes().isEmpty() }
        rule.onNodeWithTag("home_share").performClick()
        waitTag("share_preview")
        rule.onNodeWithTag("share_frames").performScrollTo()
        rule.onNodeWithTag("share_frame_stars").assertIsSelected()
        rule.onNodeWithTag("share_backdrop_pattern").assertIsSelected()
        // Back to the first choices, so the other tests' pictures stay comparable.
        choose("share_backdrops", "share_backdrop_glow")
        choose("share_frames", "share_frame_mihrab")
        rule.onNodeWithTag("share_frame_mihrab").assertIsSelected()
    }

    @Test fun prayerSharesTodaysTimesAndRamadansTimetable() {
        waitTag("home_featured")
        rule.onNodeWithTag("nav_prayer").performClick()
        waitTag("prayer_share")
        rule.onNodeWithTag("prayer_share").performClick()
        waitTag("share_preview")
        rule.onNodeWithText(context.getString(R.string.share_prayer)).assertExists()
        rule.onNodeWithTag("share_send_text").performScrollTo().assertIsEnabled()
        capture("prayer-today")
        // Ramadan's timetable is offered from two months before it.
        if (rule.onAllNodesWithTag("share_prayer_kinds").fetchSemanticsNodes().isNotEmpty()) {
            // The sheet was scrolled to its buttons: bring the choice back up before pressing it,
            // or the press lands outside the sheet and closes it.
            rule.onNodeWithText(context.getString(R.string.share_prayer_imsakiya)).performScrollTo().performClick()
            rule.waitUntil(15_000) { rule.onAllNodesWithTag("share_send_text").fetchSemanticsNodes().isEmpty() }
            waitTag("share_preview")
            capture("prayer-imsakiya")
        }
    }

    @Test fun finishingTheDaysAdhkarOffersToRemindOthers() {
        waitTag("home_featured")
        lateinit var vm: SakinahViewModel
        rule.activityRule.scenario.onActivity { vm = ViewModelProvider(it)[SakinahViewModel::class.java] }
        val order = com.sakinah.tasbih.share.ShareMoments.featuredOrder(java.time.LocalTime.now().hour)
        val collection = vm.uiState.value.catalog.collections.single { it.order == order }
        rule.activityRule.scenario.onActivity { vm.restartCollection(collection.id) }
        rule.waitUntil(10_000) { vm.uiState.value.progressFor(collection.id).repetitionCounts.isEmpty() }
        collection.entries.forEachIndexed { index, entry ->
            rule.activityRule.scenario.onActivity { vm.openReaderEntry(entry) }
            rule.waitUntil(10_000) { vm.uiState.value.progressFor(collection.id).entryIndex == index }
            repeat(entry.repetitions) { count ->
                rule.activityRule.scenario.onActivity { vm.incrementDhikr(collection.id) }
                rule.waitUntil(10_000) { vm.uiState.value.progressFor(collection.id).repetitionCount == count + 1 }
            }
        }
        rule.onNodeWithTag("home_featured").performScrollTo().performClick()
        waitTag("reader_advance")
        rule.onNodeWithTag("reader_advance").performClick()
        waitTag("reader_remind")
        capture("reader-complete")
        rule.onNodeWithTag("reader_remind").performScrollTo().performClick()
        waitTag("share_preview")
        rule.onNodeWithText(context.getString(R.string.share_today)).assertExists()
        val moment = if (order == com.sakinah.tasbih.share.ShareMoments.MORNING_ORDER) "morning" else "evening"
        rule.onNodeWithTag("share_moment_$moment").assertIsSelected()
        capture("reader-remind-sheet")
        rule.activityRule.scenario.onActivity { vm.restartCollection(collection.id) }
    }

    @Test fun readerSharesTheDhikrBeingRead() {
        waitTag("home_featured")
        rule.onNodeWithTag("home_featured").performScrollTo().performClick()
        waitTag("reader_actions")
        rule.onNodeWithTag("reader_actions").performClick()
        waitTag("reader_share")
        rule.onNodeWithTag("reader_share").performClick()
        waitTag("share_preview")
        rule.onNodeWithText(context.getString(R.string.share_entry)).assertExists()
        // A dhikr from the reader is that dhikr: there is no choice of the day's moment.
        assertTrue(rule.onAllNodesWithTag("share_moments").fetchSemanticsNodes().isEmpty())
        rule.onNodeWithTag("share_send_text").performScrollTo().assertIsEnabled()
        capture("reader-sheet")
    }
}
