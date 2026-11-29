package com.sakinah.tasbih.widget

import android.graphics.Bitmap
import android.graphics.Color
import android.view.View
import android.widget.FrameLayout
import android.widget.RemoteViews
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.sakinah.tasbih.R
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/** Raster checks on Android itself, without launching an activity or changing preferences. */
@RunWith(AndroidJUnit4::class)
class WidgetOrnamentRenderingTest {
    @Test
    fun framesLeaveTheContentRectangleClearAtSmallAndWideSizes() {
        for (ornament in WidgetOrnament.entries.filter(IslamicFrames::framesWidget)) {
            for ((width, height) in listOf(150 to 90, 250 to 110, 360 to 160)) {
                for (density in listOf(1f, 3f)) {
                    val image = IslamicFrames.bitmap(ornament, width, height, density, 20f, 0xB4A0761E.toInt())
                    val scale = density.coerceAtMost(2f)
                    val (across, down) = IslamicFrames.padding(ornament)
                    var ink = 0
                    for (y in 0 until image.height) for (x in 0 until image.width) {
                        val alpha = Color.alpha(image.getPixel(x, y))
                        assertTrue("$ornament increased the requested opacity", alpha <= 180)
                        if (alpha > 0) ink++
                        if (x > (across + 2) * scale && x < image.width - (across + 2) * scale &&
                            y > (down + 2) * scale && y < image.height - (down + 2) * scale) {
                            assertEquals("$ornament overlaps content at $width x $height ($x,$y)", 0, alpha)
                        }
                    }
                    assertTrue("$ornament disappeared", ink > 0)
                    image.recycle()
                }
            }
            val transparent = IslamicFrames.bitmap(ornament, 250, 110, 1f, 20f, 0x00A0761E)
            val pixels = IntArray(transparent.width * transparent.height)
            transparent.getPixels(pixels, 0, transparent.width, 0, 0, transparent.width, transparent.height)
            assertTrue("$ornament ignored transparency", pixels.all { Color.alpha(it) == 0 })
            transparent.recycle()
        }
    }

    @Test
    fun renderProductionRemoteViewsForAllOrnamentsOnLightAndDarkPaper() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        val folder = File(context.getExternalFilesDir(null), "widget-ornament-review").apply { mkdirs() }
        instrumentation.runOnMainSync {
            for (ornament in WidgetOrnament.entries.filter { it != WidgetOrnament.FRAME && it != WidgetOrnament.NONE }) {
                for (night in listOf(false, true)) {
                    val density = context.resources.displayMetrics.density
                    val widthDp = 360
                    val heightDp = 150
                    val width = (widthDp * density).toInt()
                    val height = (heightDp * density).toInt()
                    val palette = WidgetPalette.of(PrayerWidgetStyle(accent = WidgetAccent.GOLD), night)
                    val views = RemoteViews(context.packageName, R.layout.anaa_widget_prayer_day)
                    views.setInt(R.id.pd_bg, "setColorFilter", palette.surface)
                    val (across, down) = IslamicFrames.padding(ornament)
                    views.setViewPadding(R.id.pd_root, (across * density).toInt(), (down * density).toInt(), (across * density).toInt(), (down * density).toInt())
                    if (ornament == WidgetOrnament.PATTERN || IslamicFrames.framesWidget(ornament)) {
                        val color = palette.accent and 0x00FFFFFF or (225 shl 24)
                        val picture = if (ornament == WidgetOrnament.PATTERN) {
                            MihrabOrnament.bitmap(widthDp, heightDp, density, 22f, palette.accent and 0x00FFFFFF or (64 shl 24))
                        } else IslamicFrames.bitmap(ornament, widthDp, heightDp, density, 22f, color)
                        views.setImageViewBitmap(R.id.pd_pattern, picture)
                        views.setViewVisibility(R.id.pd_pattern, View.VISIBLE)
                    }
                    views.setViewVisibility(R.id.pd_line_0, View.VISIBLE)
                    views.setTextViewText(R.id.pd_l0_r, "الرياض")
                    views.setTextViewText(R.id.pd_l0_l, "١٩ جمادى الآخرة ١٤٤٨ هـ")
                    views.setTextColor(R.id.pd_l0_r, palette.text)
                    views.setTextColor(R.id.pd_l0_l, palette.textSoft)
                    views.setImageViewBitmap(R.id.pd_divider, IslamicFrames.dividerBitmap(180, 16, density, ornament == WidgetOrnament.FLOURISH))
                    views.setInt(R.id.pd_divider, "setColorFilter", palette.accent)
                    views.setViewVisibility(R.id.pd_divider, View.VISIBLE)
                    val names = listOf("الفجر", "الظهر", "العصر", "المغرب", "العشاء")
                    val times = listOf("٥:٠٨", "١٢:٠٠", "٣:١٣", "٥:٣٣", "٧:٠٣")
                    for (i in names.indices) {
                        val name = context.resources.getIdentifier("pd_name_$i", "id", context.packageName)
                        val time = context.resources.getIdentifier("pd_time_$i", "id", context.packageName)
                        views.setTextViewText(name, names[i]); views.setTextColor(name, palette.text)
                        views.setTextViewText(time, times[i]); views.setTextColor(time, palette.text)
                    }
                    val root = views.apply(context, FrameLayout(context))
                    root.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY))
                    root.layout(0, 0, width, height)
                    root.viewTreeObserver.dispatchOnPreDraw()
                    val fajr = root.findViewById<android.widget.TextView>(R.id.pd_name_0)
                    assertEquals("الفجر", fajr.text.toString())
                    assertTrue("The real widget did not measure its prayer labels", fajr.width > 0 && fajr.height > 0)
                    assertTrue("The real widget did not lay out its text", fajr.layout != null)
                    val image = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
                    root.draw(android.graphics.Canvas(image))
                    val file = File(folder, "${ornament.name.lowercase()}-${if (night) "dark" else "light"}.png")
                    file.outputStream().use { assertTrue(image.compress(Bitmap.CompressFormat.PNG, 100, it)) }
                    image.recycle()
                }
            }
        }
    }
}
