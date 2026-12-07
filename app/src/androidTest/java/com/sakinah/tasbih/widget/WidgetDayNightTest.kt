package com.sakinah.tasbih.widget

import android.content.Context
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.RemoteViews
import android.widget.TextView
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.SdkSuppress
import androidx.test.platform.app.InstrumentationRegistry
import com.sakinah.tasbih.R
import com.sakinah.tasbih.calendar.CalendarSettings
import com.sakinah.tasbih.calendar.HijriCalendar
import com.sakinah.tasbih.prayer.PrayerPlace
import com.sakinah.tasbih.prayer.PrayerSchedule
import com.sakinah.tasbih.prayer.PrayerSettings
import com.sakinah.tasbih.ui.calendar.CalendarText
import com.sakinah.tasbih.ui.prayer.PrayerText
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * A prayer widget drawn once, then shown by a launcher in the day's look and in the night's, as
 * when the phone turns dark: every colour on the automatic paper has to turn with the paper.
 */
@RunWith(AndroidJUnit4::class)
@SdkSuppress(minSdkVersion = 31)
class WidgetDayNightTest {
    private val context: Context = InstrumentationRegistry.getInstrumentation().targetContext
    private val schedule = PrayerSchedule(
        PrayerPlace("الرياض", "", "", "SA", 24.68773, 46.72185, "Asia/Riyadh"),
        PrayerSettings(),
        HijriCalendar(),
    )

    private fun look(style: PrayerWidgetStyle, next: Boolean): RemoteViews {
        val calendar = CalendarText(context, CalendarSettings())
        val updater = PrayerWidgetUpdater(context)
        return if (next) {
            updater.nextViews(NO_WIDGET, schedule, PrayerText(context), calendar, style)
        } else {
            updater.dayViews(NO_WIDGET, schedule, PrayerText(context), calendar, style, 360f, 170f)
        }
    }

    /** [views] as a launcher in the day's or the night's look lays them out. */
    private fun shown(views: RemoteViews, night: Boolean, next: Boolean): View {
        val configuration = Configuration(context.resources.configuration).apply {
            uiMode = (uiMode and Configuration.UI_MODE_NIGHT_MASK.inv()) or
                if (night) Configuration.UI_MODE_NIGHT_YES else Configuration.UI_MODE_NIGHT_NO
        }
        val launcher = context.createConfigurationContext(configuration)
        val density = context.resources.displayMetrics.density
        val width = ((if (next) 190 else 360) * density).toInt()
        val height = ((if (next) 130 else 170) * density).toInt()
        return views.apply(launcher, FrameLayout(launcher)).apply {
            measure(
                View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY),
            )
            layout(0, 0, width, height)
        }
    }

    private fun View.picture(): Bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).also { draw(Canvas(it)) }

    private fun save(view: View, name: String) {
        val folder = File(context.getExternalFilesDir(null), "widget-day-night").apply { mkdirs() }
        File(folder, "$name.png").outputStream().use { view.picture().compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    /** The colour most laid on in a picture view, its own alpha put aside. */
    private fun View.ink(id: Int): Int {
        val bitmap = findViewById<ImageView>(id).picture()
        val pixels = IntArray(bitmap.width * bitmap.height)
        bitmap.getPixels(pixels, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)
        return pixels.filter { Color.alpha(it) > 100 }.map { it or (0xFF shl 24) }.groupingBy { it }.eachCount().maxBy { it.value }.key
    }

    private fun near(expected: Int, actual: Int): Boolean =
        listOf(16, 8, 0).all { kotlin.math.abs(((expected shr it) and 0xFF) - ((actual shr it) and 0xFF)) <= 6 }

    @Test
    fun theDayWidgetTurnsWholeWithThePhone() {
        val style = PrayerWidgetStyle(ornament = WidgetOrnament.KUFIC_CORNERS, patternIntensity = WidgetIntensity.STRONG, progressGradient = true)
        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            val views = look(style, next = false)
            for (night in listOf(false, true)) {
                val view = shown(views, night, next = false)
                save(view, "day-widget-${if (night) "night" else "day"}")
                val palette = WidgetPalette.of(style, night)
                assertEquals("the heading line", palette.accent, view.findViewById<TextView>(R.id.pd_l0_r).currentTextColor)
                val marked = MARKS.indexOfFirst { view.findViewById<View>(it).visibility == View.VISIBLE }
                assertTrue("no prayer is marked", marked >= 0)
                assertEquals("the marked prayer's name", palette.accent, view.findViewById<TextView>(NAMES[marked]).currentTextColor)
                assertEquals("the marked prayer's time", palette.onAccent, view.findViewById<TextView>(TIMES[marked]).currentTextColor)
                assertTrue("the mark", near(palette.accent, view.ink(MARKS[marked])))
                assertTrue("the corners", near(palette.accent, view.ink(R.id.pd_pattern)))
            }
            val bars = listOf(false, true).map { night ->
                val bar = shown(views, night, next = false).findViewById<ImageView>(R.id.pd_gradient)
                assertEquals(View.VISIBLE, bar.visibility)
                bar.picture().let { it.getPixel(it.width - it.height, it.height / 2) }
            }
            assertNotEquals("the bar's blue", bars[0], bars[1])
        }
    }

    @Test
    fun theNextPrayerWidgetTurnsWholeWithThePhone() {
        for (gradient in listOf(true, false)) {
            val style = PrayerWidgetStyle(progressGradient = gradient)
            InstrumentationRegistry.getInstrumentation().runOnMainSync {
                val views = look(style, next = true)
                for (night in listOf(false, true)) {
                    val view = shown(views, night, next = true)
                    save(view, "next-widget-${if (gradient) "gradient" else "plain"}-${if (night) "night" else "day"}")
                    val palette = WidgetPalette.of(style, night)
                    assertEquals("the name", palette.accent, view.findViewById<TextView>(R.id.nx_name).currentTextColor)
                    assertEquals(if (gradient) View.VISIBLE else View.GONE, view.findViewById<View>(R.id.nx_gradient).visibility)
                    assertEquals(if (gradient) View.GONE else View.VISIBLE, view.findViewById<View>(R.id.nx_progress).visibility)
                }
            }
        }
    }

    @Test
    fun aPaperTheUserChoseLooksTheSameByDayAndByNight() {
        val style = PrayerWidgetStyle(surface = WidgetSurface.NAVY, progressGradient = true)
        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            val views = look(style, next = false)
            assertTrue(shown(views, night = false, next = false).picture().sameAs(shown(views, night = true, next = false).picture()))
        }
    }

    private companion object {
        /** No widget has this id, so its size reads as unknown. */
        const val NO_WIDGET = 987_654
        val MARKS = listOf(R.id.pd_mark_0, R.id.pd_mark_1, R.id.pd_mark_2, R.id.pd_mark_3, R.id.pd_mark_4)
        val NAMES = listOf(R.id.pd_name_0, R.id.pd_name_1, R.id.pd_name_2, R.id.pd_name_3, R.id.pd_name_4)
        val TIMES = listOf(R.id.pd_time_0, R.id.pd_time_1, R.id.pd_time_2, R.id.pd_time_3, R.id.pd_time_4)
    }
}
