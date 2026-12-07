package com.sakinah.tasbih.widget

import android.graphics.Bitmap
import android.graphics.Color
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.sakinah.tasbih.calendar.CalendarSettings
import com.sakinah.tasbih.ui.calendar.CalendarText
import com.sakinah.tasbih.ui.calendar.MonthForm
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/** The bar's run of colour and the dates in digits, on Android itself, without changing preferences. */
@RunWith(AndroidJUnit4::class)
class TimeBarAndDatesTest {
    private fun Bitmap.at(share: Float): Int = getPixel(((width - 1) * share).toInt(), height / 2)

    @Test
    fun theBarRunsFromBlueOnTheRightToRedOnTheLeftAtAnyHour() {
        for (darkPaper in listOf(false, true)) {
            for (passed in listOf(0f, 0.1f, 0.5f, 0.95f, 1f)) {
                val bar = TimeBar.bitmap(200, 2f, passed, darkPaper)
                val right = bar.at(0.97f)
                val left = bar.at(0.03f)
                assertTrue("not blue on the right at $passed", Color.blue(right) > Color.red(right))
                assertTrue("not red on the left at $passed", Color.red(left) > Color.blue(left))
                bar.recycle()
            }
        }
    }

    @Test
    fun thePassedPartIsFullAndTheRestFaint() {
        val bar = TimeBar.bitmap(200, 2f, 0.5f, darkPaper = false)
        assertEquals(255, Color.alpha(bar.at(0.75f)))
        assertTrue(Color.alpha(bar.at(0.25f)) in 1..120)
        bar.recycle()
        // Just after an adhan nothing has passed; just before the next, all of it.
        TimeBar.bitmap(200, 2f, 0f, darkPaper = false).let { assertTrue(Color.alpha(it.at(0.9f)) < 120) }
        TimeBar.bitmap(200, 2f, 1f, darkPaper = false).let { assertEquals(255, Color.alpha(it.at(0.1f))) }
    }

    @Test
    fun aDateInDigitsHasNoMonthNameAndKeepsTheDayFirst() {
        val text = CalendarText(InstrumentationRegistry.getInstrumentation().targetContext, CalendarSettings())
        val day = LocalDate.of(2026, 12, 8)
        val mark = "‏"
        assertEquals(
            "${text.number(8)}$mark/${text.number(12)}$mark/${text.number(2026)} م",
            text.gregorianDate(day, MonthForm.DIGITS),
        )
        val hijri = checkNotNull(text.calendar.fromGregorian(day))
        assertEquals(
            "${text.number(hijri.day)}$mark/${text.number(hijri.month)}$mark/${text.number(hijri.year)} هـ",
            text.hijriDate(day, MonthForm.DIGITS),
        )
        assertFalse(text.hijriDate(day, MonthForm.DIGITS).contains(text.hijriMonthName(hijri.month)))
        assertTrue(text.hijriDate(day, MonthForm.NAME).contains(text.hijriMonthName(hijri.month)))
        assertTrue(text.hijriDate(day, MonthForm.NUMBERED).contains("(${text.number(hijri.month)})"))
    }
}
