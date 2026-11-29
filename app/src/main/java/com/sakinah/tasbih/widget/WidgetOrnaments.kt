package com.sakinah.tasbih.widget

import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import androidx.core.graphics.PathParser
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** Widget-only manuscript ornaments. App-page ornaments retain their approved artwork. */
object WidgetOrnaments {
    private data class Part(val data: String, val filled: Boolean = false) {
        val path: Path by lazy { PathParser.createPathFromPathData(data) }
    }

    // Each corner stays in a narrow margin; the text must never sit inside the leaves.
    private val arabesque = listOf(
        Part("M1 42C10 32-3 17 8 7C13 2 20 3 28 1"),
        Part("M2 35C17 30 12 19 19 14C23 11 27 12 26 16C25 19 21 18 22 15"),
        Part("M8 8C11 17 5 24 2 25C7 25 16 21 14 14C13 11 10 9 8 8Z", true),
        Part("M9 7C12 2 18 1 21 3C18 4 16 7 16 10C13 10 11 8 9 7Z", true),
        Part("M11 28C14 23 20 22 22 24C18 25 17 29 16 32C13 32 12 30 11 28Z", true),
        Part("M3 37C6 33 10 33 12 35C8 35 7 39 7 42C4 42 3 40 3 37Z", true),
        Part("M24 5C26 8 27 10 25 12C22 10 22 7 24 5Z", true),
    )
    private val kufic = listOf(
        Part("M0 28V8H8V0H28M5 28V12H12V5H28"),
        Part("M16 21L20 17L24 21L20 25Z"),
        Part("M20 14V11M13 21H10M27 21H29M20 28V30"),
    )
    private val stepped = listOf(
        Part("M0 29V16H5V8H13V0H29M5 29V21H10V13H18V5H29"),
        Part("M17 21L21 17L25 21L21 25Z"),
    )
    private val sprig = listOf(
        Part("M0 0C10-10 17-8 23-3C29 2 34-1 36-4"),
        Part("M9-5C8-12 14-15 17-13C14-10 15-6 16-3C12-2 10-3 9-5Z", true),
        Part("M19-4C19 3 24 6 28 3C25 2 24-1 24-3C22-5 21-5 19-4Z", true),
        Part("M30-1C29-6 32-9 35-8C33-5 35-3 35-2Z", true),
    )
    private val wing = listOf(
        Part("M5-24C-5-13 18-10 8 0C18 10-5 13 5 24"),
        Part("M8-1C18-5 23-12 19-17C16-19 13-16 15-14C17-12 19-14 18-15"),
        Part("M8 1C18 5 23 12 19 17C16 19 13 16 15 14C17 12 19 14 18 15"),
        Part("M5-15C10-17 14-15 14-11C10-9 7-11 5-15Z", true),
        Part("M5 15C10 17 14 15 14 11C10 9 7 11 5 15Z", true),
    )

    fun draw(ornament: WidgetOrnament, canvas: Canvas, width: Float, height: Float, unit: Float, color: Int) {
        if (width <= 0f || height <= 0f || unit <= 0f) return
        val k = minOf(unit, height / 120f, width / 100f)
        val paint = ink(color or (0xFF shl 24), 0.85f * unit)
        // Composite once, so overlapping leaves respect the chosen intensity.
        val save = canvas.saveLayerAlpha(0f, 0f, width, height, color ushr 24)
        canvas.clipRect(0f, 0f, width, height)
        when (ornament) {
            WidgetOrnament.ARABESQUE_CORNERS -> {
                corners(arabesque, canvas, width, height, 7f * unit, k * 0.8f, paint)
                // Short open rules, unlike the manuscript option's enclosing border.
                val reach = minOf(width * 0.22f, 56f * unit)
                if (reach > 31f * unit) {
                    for (y in listOf(7f * unit, height - 7f * unit)) {
                        canvas.drawLine(31f * unit, y, reach, y, paint)
                        canvas.drawLine(width - reach, y, width - 31f * unit, y, paint)
                    }
                }
            }
            WidgetOrnament.KUFIC_CORNERS -> corners(kufic, canvas, width, height, 8f * unit, k * 0.7f, paint)
            WidgetOrnament.STEPPED_CORNERS -> corners(stepped, canvas, width, height, 7f * unit, k * 0.72f, paint)
            WidgetOrnament.CROWNED_FRAME -> manuscript(canvas, width, height, unit, k, paint)
            WidgetOrnament.WINGS -> {
                for (y in listOf(5f * unit, height - 5f * unit)) {
                    canvas.drawLine(34f * unit, y, width - 34f * unit, y, paint)
                }
                place(wing, canvas, 8f * unit, height / 2, k * 0.85f, k * 0.85f, paint)
                place(wing, canvas, width - 8f * unit, height / 2, -k * 0.85f, k * 0.85f, paint)
                for (x in listOf(13f * unit, width - 13f * unit)) rosette(canvas, x, height / 2, 3.5f * k, paint)
            }
            else -> Unit
        }
        canvas.restoreToCount(save)
    }

    /** Shared by the widget's divider bitmap and its Compose preview. */
    fun flourish(canvas: Canvas, cx: Float, cy: Float, reach: Float, scale: Float, color: Int) {
        if (scale <= 0f || reach <= 0f) return
        val k = minOf(scale * 0.64f, reach / 44f)
        val paint = ink(color, maxOf(0.6f, k * 0.8f))
        val gap = 39f * k
        canvas.drawLine(cx - reach, cy, cx - gap, cy, paint)
        canvas.drawLine(cx + gap, cy, cx + reach, cy, paint)
        place(sprig, canvas, cx + 4f * k, cy + 3f * k, k, k, paint)
        place(sprig, canvas, cx - 4f * k, cy + 3f * k, -k, k, paint)
        rosette(canvas, cx, cy, 4.5f * k, paint)
    }

    /** A fine ruled rosette, with the same geometry in RemoteViews and Compose. */
    fun divider(canvas: Canvas, cx: Float, cy: Float, reach: Float, scale: Float, color: Int) {
        if (scale <= 0f || reach <= 0f) return
        val k = minOf(scale, reach / 18f)
        val paint = ink(color, 0.7f * k)
        val gap = 9f * k
        canvas.drawLine(cx - reach, cy, cx - gap, cy, paint)
        canvas.drawLine(cx + gap, cy, cx + reach, cy, paint)
        rosette(canvas, cx, cy, 4.3f * k, paint)
        for (x in listOf(cx - 7f * k, cx + 7f * k)) canvas.drawCircle(x, cy, 0.65f * k, paint)
    }

    private fun manuscript(canvas: Canvas, width: Float, height: Float, unit: Float, k: Float, paint: Paint) {
        val middle = width / 2
        val gap = minOf(30f * k, width * 0.17f)
        fun frame(inset: Float, cut: Float) {
            val left = inset
            val right = width - inset
            val top = inset
            val bottom = height - inset
            val path = Path().apply {
                moveTo(middle - gap, top); lineTo(left + cut, top)
                lineTo(left + cut, top + cut); lineTo(left, top + cut)
                lineTo(left, bottom - cut); lineTo(left + cut, bottom - cut)
                lineTo(left + cut, bottom); lineTo(middle - gap, bottom)
                moveTo(middle + gap, top); lineTo(right - cut, top)
                lineTo(right - cut, top + cut); lineTo(right, top + cut)
                lineTo(right, bottom - cut); lineTo(right - cut, bottom - cut)
                lineTo(right - cut, bottom); lineTo(middle + gap, bottom)
            }
            canvas.drawPath(path, paint)
        }
        frame(8f * unit, 6f * k)
        val originalAlpha = paint.alpha
        paint.alpha = (paint.alpha * 0.6f).toInt()
        paint.strokeWidth = 0.55f * unit
        frame(11f * unit, 6f * k)
        paint.alpha = originalAlpha
        paint.strokeWidth = 0.8f * unit
        val crownScale = k * 0.62f
        for ((y, flip) in listOf(11f * unit to 1f, (height - 11f * unit) to -1f)) {
            rosette(canvas, middle, y, 5.2f * k, paint)
            place(sprig, canvas, middle + 5f * crownScale, y, crownScale, flip * crownScale, paint)
            place(sprig, canvas, middle - 5f * crownScale, y, -crownScale, flip * crownScale, paint)
        }
        for (x in listOf(15f * unit, width - 15f * unit)) {
            for (y in listOf(15f * unit, height - 15f * unit)) rosette(canvas, x, y, 2.3f * k, paint)
        }
    }

    private fun corners(parts: List<Part>, canvas: Canvas, width: Float, height: Float, inset: Float, k: Float, paint: Paint) {
        for ((x, sx) in listOf(inset to k, (width - inset) to -k)) {
            for ((y, sy) in listOf(inset to k, (height - inset) to -k)) place(parts, canvas, x, y, sx, sy, paint)
        }
    }

    private fun rosette(canvas: Canvas, cx: Float, cy: Float, radius: Float, paint: Paint) {
        paint.style = Paint.Style.STROKE
        canvas.drawPath(Path().apply {
            repeat(16) { i ->
                val a = -PI / 2 + i * PI / 8
                val r = radius * if (i % 2 == 0) 1f else 0.65f
                val x = cx + cos(a).toFloat() * r
                val y = cy + sin(a).toFloat() * r
                if (i == 0) moveTo(x, y) else lineTo(x, y)
            }
            close()
        }, paint)
        canvas.drawCircle(cx, cy, radius * 0.27f, paint)
    }

    private fun ink(color: Int, width: Float) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        this.color = color; style = Paint.Style.STROKE; strokeWidth = width.coerceAtLeast(0.55f)
        strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND
    }

    private fun place(parts: List<Part>, canvas: Canvas, x: Float, y: Float, sx: Float, sy: Float, paint: Paint) {
        val matrix = Matrix().apply { setScale(sx, sy); postTranslate(x, y) }
        for (part in parts) {
            paint.style = if (part.filled) Paint.Style.FILL else Paint.Style.STROKE
            val path = Path()
            part.path.transform(matrix, path)
            canvas.drawPath(path, paint)
        }
        paint.style = Paint.Style.STROKE
    }
}
