package com.sakinah.tasbih.widget

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader

/**
 * The bar of the time between two prayers as one run of colour, blue at the last adhan on the
 * right and red at the next on the left, as the user asked on December 8, 2026. Until then the
 * whole bar had one colour at a time, which turned from blue to red as the hours passed, so no
 * gradient was ever seen. The run lies along the whole bar, faint where the time is still to come
 * and full where it has passed, so both its ends show at any hour. The widget and the preview in
 * the app draw it with this same code, so the two cannot differ.
 */
object TimeBar {
    const val HEIGHT_DP = 4

    /** The bar's distance from the widget's content on each side, as in the layouts. */
    const val MARGIN_DP = 6

    /** The part still to come: its colours can be told, and the passed part stands out from it. */
    private const val TO_COME_ALPHA = 80

    /**
     * From the last adhan to the next. Livelier than the colours of words, as a thin bar needs;
     * through purple, since blue mixed straight into red passes through grey.
     */
    private val OnLight = intArrayOf(0xFF1B6FD0.toInt(), 0xFF8A3FB5.toInt(), 0xFFD32020.toInt())
    private val OnDark = intArrayOf(0xFF5BAEFF.toInt(), 0xFFBE7BEE.toInt(), 0xFFFF5A4F.toInt())

    /** Draws the bar over [width] by [height] pixels, with [passed] of the time gone, from 0 to 1. */
    fun draw(canvas: Canvas, width: Float, height: Float, passed: Float, darkPaper: Boolean) {
        val radius = height / 2
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(width, 0f, 0f, 0f, if (darkPaper) OnDark else OnLight, null, Shader.TileMode.CLAMP)
            alpha = TO_COME_ALPHA
        }
        canvas.drawRoundRect(0f, 0f, width, height, radius, radius, paint)
        val gone = width * passed.coerceIn(0f, 1f)
        if (gone <= 0f) return
        paint.alpha = 255
        canvas.drawRoundRect(width - gone, 0f, width, height, radius, radius, paint)
    }

    /** A picture of the bar, [widthDp] wide, for a widget. */
    fun bitmap(widthDp: Int, density: Float, passed: Float, darkPaper: Boolean): Bitmap {
        val width = (widthDp.coerceAtLeast(1) * density).toInt().coerceAtLeast(1)
        val height = (HEIGHT_DP * density).toInt().coerceAtLeast(1)
        return Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).also {
            draw(Canvas(it), width.toFloat(), height.toFloat(), passed, darkPaper)
        }
    }
}
