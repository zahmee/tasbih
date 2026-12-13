package com.sakinah.tasbih.share

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextDirectionHeuristics
import android.text.TextPaint
import androidx.core.content.ContextCompat
import androidx.core.content.res.ResourcesCompat
import com.sakinah.tasbih.R
import com.sakinah.tasbih.data.timesQuantity
import com.sakinah.tasbih.share.CardPaper.Palette

/**
 * Draws a [ShareCardSpec] as a picture of a fixed size, whatever the phone's screen or text
 * size, so every card sent looks the same. The paper, its frame and its divider are [CardPaper]'s,
 * in the frame and on the paper the user chose, and the dhikr is set in Amiri as large as its space allows. A dhikr is never
 * cut: when it cannot be set at a size that stays readable, [render] gives null and the dhikr
 * is shared as text instead.
 */
class ShareCardRenderer(private val context: Context) {
    private val amiri = font(R.font.amiri_regular)
    private val amiriBold = font(R.font.amiri_bold)
    private val plex = font(R.font.ibm_plex_sans_arabic_regular)
    private val plexMedium = font(R.font.ibm_plex_sans_arabic_medium)

    private fun palette(theme: CardTheme): Palette = CardPaper.palette(theme)

    /** A block of text, laid out and waiting to be drawn at its place. */
    private class Block(val layout: StaticLayout, val gapBefore: Float)

    private class Plan(
        val spec: ShareCardSpec,
        val unit: Float,
        val palette: Palette,
        val header: List<Block>,
        val dividerY: Float,
        val middle: List<Block>,
        val middleTop: Float,
        val footerTop: Float,
    )

    /** The card as a picture, or null when the dhikr is too long to set readably on it. */
    fun render(spec: ShareCardSpec): Bitmap? {
        val plan = plan(spec) ?: return null
        val bitmap = Bitmap.createBitmap(spec.size.width, spec.size.height, Bitmap.Config.ARGB_8888)
        draw(Canvas(bitmap), plan)
        return bitmap
    }

    /** Whether the dhikr can be set on a card of [spec]'s size, without drawing it. */
    fun fits(spec: ShareCardSpec): Boolean = plan(spec) != null

    private fun plan(spec: ShareCardSpec): Plan? {
        val width = spec.size.width.toFloat()
        val height = spec.size.height.toFloat()
        // One unit is a 360th of the width, as a dp is on a phone of that width.
        val u = width / 360f
        val palette = palette(spec.theme)
        val story = spec.size == CardSize.STORY
        // A status shows the sender's name at its top and a reply box at its foot. On a tall phone
        // these sit mostly beside the picture, which is narrower than the screen is tall, so the
        // words keep a margin from both rather than the whole band; the frame may run under them.
        val safeTop = storyMargin(story) * u
        val safeBottom = if (story) STORY_MARGIN * u else 30f * u
        val textWidth = (292f * u).toInt()

        val header = header(spec.dates, spec.showHijri, spec.showGregorian, u, palette, textWidth)
        val headerBottom = safeTop + header.height()
        val dividerY = headerBottom + if (header.isEmpty()) 0f else 13f * u
        val footerTop = height - safeBottom - FOOTER_HEIGHT * u
        val top = dividerY + 18f * u
        val available = footerTop - 18f * u - top

        val content = spec.content
        // A short dhikr stands large, as a line on a mosque's wall; a long one comes down to fit.
        val largest = if (story) 30f else 28f
        var size = largest
        while (size >= SMALLEST_TEXT) {
            val middle = middle(content, spec.showReference, spec.dedication, size * u, u, textWidth, palette)
            val total = middle.height()
            if (total <= available) {
                return Plan(
                    spec = spec, unit = u, palette = palette, header = header, dividerY = dividerY,
                    middle = middle, middleTop = top + (available - total) / 2f, footerTop = footerTop,
                )
            }
            size -= 0.5f
        }
        return null
    }

    /** The day at the top of a card: its weekday, Hijri date and Gregorian date, or nothing when both are off. */
    private fun header(dates: CardDates, showHijri: Boolean, showGregorian: Boolean, u: Float, palette: Palette, width: Int): List<Block> = buildList {
        val hijri = dates.hijri.takeIf { showHijri && it.isNotBlank() }
        val gregorian = dates.gregorian.takeIf { showGregorian && it.isNotBlank() }
        if (hijri != null || gregorian != null) {
            add(Block(layout(dates.weekday, plexMedium, 13.5f * u, palette.accent, width), 0f))
            // Amiri's digits are drawn to a fixed width; proportional ones keep «١٤٤٨» a single word.
            if (hijri != null) add(Block(layout(hijri, amiriBold, 25f * u, palette.title, width, features = "pnum"), 1f * u))
            if (gregorian != null) add(Block(layout(gregorian, plex, 12.5f * u, palette.soft, width), 1f * u))
        }
    }

    private fun List<Block>.height(): Float = sumOf { (it.gapBefore + it.layout.height).toDouble() }.toFloat()

    /** Draws [blocks] one under the other, centred, from [top]; gives where they end. */
    private fun drawBlocks(canvas: Canvas, blocks: List<Block>, width: Float, top: Float): Float {
        var y = top
        for (block in blocks) {
            y += block.gapBefore
            drawCentered(canvas, block.layout, width, y)
            y += block.layout.height
        }
        return y
    }

    private fun middle(content: CardContent, showReference: Boolean, dedication: String, textSize: Float, u: Float, width: Int, palette: Palette): List<Block> = buildList {
        // The sender's line, in the title's colour, above what the dhikr is.
        if (dedication.isNotBlank()) add(Block(layout(dedication, amiriBold, 17f * u, palette.title, width), 0f))
        if (content.label.isNotBlank()) add(Block(layout(content.label, plexMedium, 13f * u, palette.accent, width), if (isEmpty()) 0f else 12f * u))
        // Amiri's own lines are tall, room enough for its marks; a long dhikr closes them a little.
        val spacing = if (textSize >= 16f * u) 1.08f else 1.02f
        add(Block(layout(content.text, amiri, textSize, palette.ink, width, spacing = spacing), if (isEmpty()) 0f else 10f * u))
        if (content.repetitions > 1) add(Block(layout(timesQuantity(content.repetitions), plexMedium, 12.5f * u, palette.accent, width), 8f * u))
        if (showReference && content.reference.isNotBlank()) {
            // A long source shrinks before the dhikr does, and stays narrower than it.
            val narrow = (width * 0.86f).toInt()
            var source = layout(content.reference, plex, 10.5f * u, palette.soft, narrow)
            if (source.lineCount > 3) source = layout(content.reference, plex, 9.5f * u, palette.soft, narrow)
            add(Block(source, 12f * u))
        }
        // The note is the day's own, after the dhikr and its source.
        if (content.note.isNotBlank()) add(Block(layout(content.note, plexMedium, 12.5f * u, palette.title, width), 12f * u))
    }

    private fun draw(canvas: Canvas, plan: Plan) {
        val width = plan.spec.size.width.toFloat()
        val u = plan.unit
        val palette = plan.palette
        CardPaper.draw(canvas, width, plan.spec.size.height.toFloat(), u, palette, plan.spec.frame, plan.spec.backdrop)
        drawBlocks(canvas, plan.header, width, storyMargin(plan.spec.size == CardSize.STORY) * u)
        if (plan.header.isNotEmpty()) CardPaper.drawDivider(canvas, width / 2, plan.dividerY, u, palette, plan.spec.frame)
        drawBlocks(canvas, plan.middle, width, plan.middleTop)
        drawFooter(canvas, u, palette, plan.footerTop, width)
    }

    /**
     * The day's times: the date at the top as on every card, then the place, then the six times
     * in two columns, the prayer's name on the right and its time on the left, as Arabic reads.
     */
    fun renderTimes(spec: TimesCardSpec): Bitmap {
        val width = spec.size.width.toFloat()
        val height = spec.size.height.toFloat()
        val u = width / 360f
        val palette = palette(spec.theme)
        val story = spec.size == CardSize.STORY
        val textWidth = (292f * u).toInt()
        val bitmap = Bitmap.createBitmap(spec.size.width, spec.size.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        CardPaper.draw(canvas, width, height, u, palette, spec.frame, spec.backdrop)

        val top = storyMargin(story) * u
        val header = header(spec.dates, spec.showHijri, spec.showGregorian, u, palette, textWidth)
        drawBlocks(canvas, header, width, top)
        val dividerY = top + header.height() + if (header.isEmpty()) 0f else 13f * u
        if (header.isNotEmpty()) CardPaper.drawDivider(canvas, width / 2, dividerY, u, palette, spec.frame)

        val heading = buildList {
            add(Block(layout(spec.title, plexMedium, 13f * u, palette.accent, textWidth), 0f))
            if (spec.showPlace && spec.place.isNotBlank()) add(Block(layout(spec.place, amiriBold, 19f * u, palette.title, textWidth), 2f * u))
        }
        val footerTop = height - (if (story) STORY_MARGIN else 30f) * u - FOOTER_HEIGHT * u
        val blockTop = dividerY + 18f * u
        val available = footerTop - 18f * u - blockTop
        val room = available - heading.height() - 14f * u
        val rule = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = palette.ornament and 0x00FFFFFF or (0x55 shl 24)
            strokeWidth = 0.7f * u
        }
        val gridWidth = 252f * u
        val right = (width + gridWidth) / 2f
        val left = (width - gridWidth) / 2f
        if (story) {
            // A status is tall: a list, the prayer's name on the right and its time on the left.
            val rowHeight = minOf(46f * u, room / spec.rows.size)
            val nameSize = minOf(20f * u, rowHeight * 0.46f)
            var y = blockTop + (available - heading.height() - 14f * u - rowHeight * spec.rows.size).coerceAtLeast(0f) / 2f
            y = drawBlocks(canvas, heading, width, y) + 14f * u
            spec.rows.forEachIndexed { index, row ->
                val scale = if (row.muted) 0.9f else 1f
                val name = line(row.name, amiriBold, nameSize * scale, if (row.muted) palette.soft else palette.ink)
                val time = line(row.time, plexMedium, nameSize * 0.92f * scale, if (row.muted) palette.soft else palette.title)
                // The name and the time stand on one baseline, whatever their fonts' heights.
                val baseline = y + rowHeight * 0.66f
                drawAt(canvas, name, right - name.width, baseline - name.getLineBaseline(0))
                drawAt(canvas, time, left, baseline - time.getLineBaseline(0))
                if (index < spec.rows.lastIndex) canvas.drawLine(left, y + rowHeight, right, y + rowHeight, rule)
                y += rowHeight
            }
        } else {
            // A post is wide: three to a row, from the right, each name above its time.
            val columns = 3
            val lines = (spec.rows.size + columns - 1) / columns
            val cellHeight = minOf(78f * u, room / lines)
            val cellWidth = gridWidth / columns
            val nameSize = minOf(20f * u, cellHeight * 0.27f)
            var y = blockTop + (available - heading.height() - 14f * u - cellHeight * lines).coerceAtLeast(0f) / 2f
            y = drawBlocks(canvas, heading, width, y) + 14f * u
            spec.rows.forEachIndexed { index, row ->
                val column = index % columns
                val top = y + (index / columns) * cellHeight
                val centre = right - cellWidth * column - cellWidth / 2f
                val scale = if (row.muted) 0.9f else 1f
                val name = line(row.name, amiriBold, nameSize * scale, if (row.muted) palette.soft else palette.ink)
                val time = line(row.time, plexMedium, nameSize * 0.92f * scale, if (row.muted) palette.soft else palette.title)
                drawAt(canvas, name, centre - name.width / 2f, top + cellHeight * 0.44f - name.getLineBaseline(0))
                drawAt(canvas, time, centre - time.width / 2f, top + cellHeight * 0.86f - time.getLineBaseline(0))
                if (column > 0) canvas.drawLine(centre + cellWidth / 2f, top + cellHeight * 0.14f, centre + cellWidth / 2f, top + cellHeight * 0.9f, rule)
            }
            for (line in 1 until lines) canvas.drawLine(left, y + cellHeight * line, right, y + cellHeight * line, rule)
        }
        drawFooter(canvas, u, palette, footerTop, width)
        return bitmap
    }

    /**
     * Ramadan's timetable on one tall picture: its title and place above a table of every day,
     * the day of Ramadan on the right, its Gregorian date, and the six times. Rows share the
     * height left between the title and the footer, so a month of thirty days fits as one of
     * twenty-nine does; Fridays stand out by their date.
     */
    fun renderImsakiya(spec: ImsakiyaSpec): Bitmap {
        val size = CardSize.STORY
        val width = size.width.toFloat()
        val height = size.height.toFloat()
        val u = width / 360f
        val palette = palette(spec.theme)
        val textWidth = (300f * u).toInt()
        val bitmap = Bitmap.createBitmap(size.width, size.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        CardPaper.draw(canvas, size.width.toFloat(), size.height.toFloat(), u, palette, spec.frame, spec.backdrop)

        val subtitle = listOfNotNull(spec.subtitle.takeIf { it.isNotBlank() }, spec.place.takeIf { spec.showPlace && it.isNotBlank() })
            .joinToString(" · ")
        val heading = buildList {
            add(Block(layout(spec.title, amiriBold, 23f * u, palette.title, textWidth, features = "pnum"), 0f))
            if (subtitle.isNotBlank()) add(Block(layout(subtitle, plexMedium, 11.5f * u, palette.accent, textWidth), 2f * u))
            if (spec.note.isNotBlank()) add(Block(layout(spec.note, plex, 10f * u, palette.soft, textWidth), 3f * u))
        }
        val top = IMSAKIYA_TOP * u
        val dividerY = drawBlocks(canvas, heading, width, top) + 10f * u
        CardPaper.drawDivider(canvas, width / 2, dividerY, u, palette, spec.frame)

        val footerTop = height - IMSAKIYA_BOTTOM * u - FOOTER_HEIGHT * u
        val tableTop = dividerY + 12f * u
        val rows = spec.days.size + 1
        val rowHeight = (footerTop - 12f * u - tableTop) / rows
        val textSize = minOf(11f * u, rowHeight * 0.62f)
        val weights = floatArrayOf(0.8f, 1.15f) + FloatArray(spec.columns.size - 2) { 1f }
        val tableWidth = 304f * u
        val unitWidth = tableWidth / weights.sum()
        val tableRight = (width + tableWidth) / 2f
        val shade = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = palette.ornament and 0x00FFFFFF or (0x1C shl 24) }
        val rule = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = palette.ornament and 0x00FFFFFF or (0x80 shl 24)
            strokeWidth = 0.7f * u
        }

        fun cells(values: List<String>, y: Float, typeface: Typeface, colors: (Int) -> Int) {
            var cellRight = tableRight
            values.forEachIndexed { column, value ->
                val cellWidth = unitWidth * weights[column]
                val text = line(value, typeface, textSize, colors(column))
                drawAt(canvas, text, cellRight - (cellWidth + text.width) / 2f, y + (rowHeight - text.height) / 2f)
                cellRight -= cellWidth
            }
        }

        var y = tableTop
        cells(spec.columns, y, plexMedium) { palette.accent }
        canvas.drawLine(tableRight - tableWidth, y + rowHeight, tableRight, y + rowHeight, rule)
        y += rowHeight
        spec.days.forEachIndexed { index, day ->
            if (index % 2 == 1) canvas.drawRoundRect(tableRight - tableWidth, y, tableRight, y + rowHeight, 3f * u, 3f * u, shade)
            val values = listOf(day.day, day.date) + day.times
            cells(values, y, plex) { column ->
                when {
                    column == 0 -> palette.title
                    column == 1 && day.friday -> palette.accent
                    column == 1 -> palette.soft
                    column == 3 -> palette.soft
                    else -> palette.ink
                }
            }
            y += rowHeight
        }
        drawFooter(canvas, u, palette, footerTop, width)
        return bitmap
    }

    /** One line of text, laid out to its own width. */
    private fun line(text: String, typeface: Typeface, size: Float, color: Int): StaticLayout {
        val paint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            this.typeface = typeface
            textSize = size
            fontFeatureSettings = "pnum"
        }
        val width = kotlin.math.ceil(Layout.getDesiredWidth(text, paint)).toInt() + 2
        return layout(text, typeface, size, color, width, features = "pnum")
    }

    private fun drawAt(canvas: Canvas, layout: StaticLayout, left: Float, top: Float) {
        canvas.save()
        canvas.translate(left, top)
        layout.draw(canvas)
        canvas.restore()
    }

    /** The app's wordmark and what it is, small and quiet at the foot. */
    private fun drawFooter(canvas: Canvas, u: Float, palette: Palette, footerTop: Float, width: Float) {
        val markHeight = FOOTER_HEIGHT * u
        val markWidth = markHeight * 280f / 196f
        val descriptor = layout(context.getString(R.string.about_app_subtitle), plexMedium, 12.5f * u, palette.title, (120f * u).toInt(), centered = false)
        val descriptorWidth = descriptor.getLineWidth(0)
        val gap = 9f * u
        val total = markWidth + gap * 2 + descriptorWidth
        // From the right, as Arabic reads: the name, a dot, and what it is.
        val right = (width + total) / 2f
        val top = footerTop
        ContextCompat.getDrawable(context, palette.wordmark)?.let { mark ->
            mark.setBounds((right - markWidth).toInt(), top.toInt(), right.toInt(), (top + markHeight).toInt())
            mark.draw(canvas)
        }
        val dot = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = palette.ornament }
        canvas.drawCircle(right - markWidth - gap, top + markHeight * 0.58f, 1.6f * u, dot)
        canvas.save()
        canvas.translate(right - markWidth - gap * 2 - descriptorWidth, top + (markHeight - descriptor.height) * 0.62f)
        canvas.translate(-(descriptor.width - descriptorWidth), 0f)
        descriptor.draw(canvas)
        canvas.restore()
    }

    private fun drawCentered(canvas: Canvas, layout: StaticLayout, width: Float, top: Float) {
        canvas.save()
        canvas.translate((width - layout.width) / 2f, top)
        layout.draw(canvas)
        canvas.restore()
    }

    private fun layout(
        text: String,
        typeface: Typeface,
        size: Float,
        color: Int,
        width: Int,
        spacing: Float = 1f,
        centered: Boolean = true,
        features: String? = null,
    ): StaticLayout {
        val paint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            this.typeface = typeface
            textSize = size
            this.color = color
            fontFeatureSettings = features
        }
        return StaticLayout.Builder.obtain(text, 0, text.length, paint, width)
            .setAlignment(if (centered) Layout.Alignment.ALIGN_CENTER else Layout.Alignment.ALIGN_NORMAL)
            .setTextDirection(TextDirectionHeuristics.RTL)
            .setBreakStrategy(Layout.BREAK_STRATEGY_BALANCED)
            .setLineSpacing(0f, spacing)
            .setIncludePad(true)
            .build()
    }

    private fun font(id: Int): Typeface = ResourcesCompat.getFont(context, id) ?: Typeface.DEFAULT

    /** Where the header starts: below the arch on either card, and further down a status's. */
    private fun storyMargin(story: Boolean): Float = if (story) STORY_MARGIN else 40f

    companion object {
        /** The smallest the dhikr is set, in units: a phone's small body text, still clear in Amiri. */
        const val SMALLEST_TEXT = 11.5f
        private const val FOOTER_HEIGHT = 24f
        private const val STORY_MARGIN = 64f

        /** A timetable is sent to groups more than to a status, so it keeps only a small margin. */
        private const val IMSAKIYA_TOP = 46f
        private const val IMSAKIYA_BOTTOM = 34f
    }
}
