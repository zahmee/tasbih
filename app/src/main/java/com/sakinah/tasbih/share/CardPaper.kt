package com.sakinah.tasbih.share

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RadialGradient
import android.graphics.Shader
import androidx.annotation.DrawableRes
import com.sakinah.tasbih.R
import com.sakinah.tasbih.widget.MihrabOrnament
import com.sakinah.tasbih.widget.WidgetOrnament
import com.sakinah.tasbih.widget.WidgetOrnaments
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * The card's paper and ornament, apart from its words: the theme's colours, the paper's light
 * gradient, the frame round it and the divider under the date. Since December 13, 2026 the user
 * chooses the frame and the paper, as they asked for more ornament and light gradients they can
 * change. The frames are the app's own, drawn by the widgets' code, and one more of the same
 * family; every one keeps to the card's margins, so none touches a word.
 */
internal object CardPaper {
    class Palette(
        val paper: Int,
        val ink: Int,
        val title: Int,
        val accent: Int,
        val soft: Int,
        val ornament: Int,
        @param:DrawableRes val wordmark: Int,
        /** The middle of the glowing paper, lighter than the paper. */
        val glow: Int,
        /** The glowing paper's edge, a little deeper than the paper. */
        val edge: Int,
        /** The top of the dawn paper: a breath of emerald by day, of blue at night. */
        val dawn: Int,
        /** The foot of the late afternoon paper: a breath of gold. */
        val dusk: Int,
        /** How strongly the lattice is laid on the patterned paper. */
        val latticeAlpha: Int,
    )

    private const val WHITE = 0xFFFFFFFF.toInt()
    private const val BLACK = 0xFF000000.toInt()
    private const val EMERALD = 0xFF2E8B74.toInt()

    val day = Palette(
        paper = 0xFFF9F5EA.toInt(), ink = 0xFF17231F.toInt(), title = 0xFF095347.toInt(),
        accent = 0xFF996244.toInt(), soft = 0xFF56645F.toInt(), ornament = 0xFFB18B40.toInt(),
        wordmark = R.drawable.anaa_wordmark,
        glow = mix(0xFFF9F5EA.toInt(), WHITE, 0.7f),
        edge = mix(0xFFF9F5EA.toInt(), 0xFFB18B40.toInt(), 0.17f),
        dawn = mix(0xFFF9F5EA.toInt(), EMERALD, 0.16f),
        dusk = mix(0xFFF9F5EA.toInt(), 0xFFD9A066.toInt(), 0.27f),
        latticeAlpha = 0x4A,
    )
    val night = Palette(
        paper = 0xFF0C211B.toInt(), ink = 0xFFF3EBD7.toInt(), title = 0xFFF3EBD7.toInt(),
        accent = 0xFFD6B66C.toInt(), soft = 0xFFA9C4B8.toInt(), ornament = 0xFFD6B66C.toInt(),
        wordmark = R.drawable.anaa_wordmark_dark,
        glow = mix(0xFF0C211B.toInt(), 0xFF2E6B58.toInt(), 0.42f),
        edge = mix(0xFF0C211B.toInt(), BLACK, 0.45f),
        dawn = mix(0xFF0C211B.toInt(), 0xFF3E7FA0.toInt(), 0.24f),
        dusk = mix(0xFF0C211B.toInt(), 0xFFD6B66C.toInt(), 0.16f),
        latticeAlpha = 0x40,
    )
    // Warm sand for the days of the year, with the same emerald and a deeper gold.
    val sand = Palette(
        paper = 0xFFF0E3C8.toInt(), ink = 0xFF2A2017.toInt(), title = 0xFF0B5245.toInt(),
        accent = 0xFF8C5A2B.toInt(), soft = 0xFF6A5843.toInt(), ornament = 0xFFA67A2C.toInt(),
        wordmark = R.drawable.anaa_wordmark,
        glow = mix(0xFFF0E3C8.toInt(), WHITE, 0.6f),
        edge = mix(0xFFF0E3C8.toInt(), 0xFFA67A2C.toInt(), 0.2f),
        dawn = mix(0xFFF0E3C8.toInt(), EMERALD, 0.13f),
        dusk = mix(0xFFF0E3C8.toInt(), 0xFFB8693A.toInt(), 0.24f),
        latticeAlpha = 0x54,
    )

    fun palette(theme: CardTheme): Palette = when (theme) {
        CardTheme.DAY -> day
        CardTheme.NIGHT -> night
        CardTheme.SAND -> sand
    }

    /** The paper and its frame, over the whole card. [u] is a 360th of the card's width. */
    fun draw(canvas: Canvas, width: Float, height: Float, u: Float, palette: Palette, frame: CardFrame, backdrop: CardBackdrop) {
        drawBackdrop(canvas, width, height, u, palette, backdrop)
        drawFrame(canvas, width, height, u, palette, frame)
    }

    /**
     * The paper under the words. Every gradient runs between the theme's paper and a colour only a
     * little away from it, so the words read the same on any of them.
     */
    fun drawBackdrop(canvas: Canvas, width: Float, height: Float, u: Float, palette: Palette, backdrop: CardBackdrop) {
        canvas.drawColor(palette.paper)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.DITHER_FLAG)
        when (backdrop) {
            CardBackdrop.PLAIN -> return
            CardBackdrop.GLOW -> {
                // Light from behind the words, as a lamp in the niche, fading to a warmer edge.
                paint.shader = oval(width / 2, height * 0.42f, width * 0.78f, height / width, intArrayOf(palette.glow, palette.paper, palette.edge), floatArrayOf(0f, 0.5f, 1f))
            }
            CardBackdrop.DAWN -> {
                paint.shader = LinearGradient(0f, 0f, 0f, height, intArrayOf(palette.dawn, palette.paper, palette.paper), floatArrayOf(0f, 0.62f, 1f), Shader.TileMode.CLAMP)
            }
            CardBackdrop.DUSK -> {
                paint.shader = LinearGradient(0f, 0f, 0f, height, intArrayOf(palette.paper, palette.paper, palette.dusk), floatArrayOf(0f, 0.38f, 1f), Shader.TileMode.CLAMP)
            }
            CardBackdrop.PATTERN -> {
                lattice(canvas, width, height, u, palette)
                return
            }
        }
        canvas.drawRect(0f, 0f, width, height, paint)
    }

    /**
     * The khatam lattice of the home screen's lead card, khatams touching point to point, faint
     * at the paper's edges and gone before the middle, so it never lies under the dhikr.
     */
    private fun lattice(canvas: Canvas, width: Float, height: Float, u: Float, palette: Palette) {
        val layer = canvas.saveLayer(0f, 0f, width, height, null)
        val step = 30f * u
        val path = Path()
        // Centred, so both sides of the card carry the same pattern.
        val startX = width / 2 - step * kotlin.math.ceil(width / 2 / step).toFloat()
        var y = 0f
        while (y <= height + step) {
            var x = startX
            while (x <= width + step) {
                addKhatam(path, x, y, step / 2)
                x += step
            }
            y += step
        }
        val ink = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 0.75f * u
            strokeJoin = Paint.Join.ROUND
            color = withAlpha(palette.ornament, palette.latticeAlpha)
        }
        canvas.drawPath(path, ink)
        val mask = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = oval(width / 2, height / 2, width * 0.72f, height / width, intArrayOf(0, 0, BLACK), floatArrayOf(0f, 0.5f, 1f))
            xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_IN)
        }
        canvas.drawRect(0f, 0f, width, height, mask)
        canvas.restoreToCount(layer)
    }

    /** The frame round the paper, in the theme's gold. */
    fun drawFrame(canvas: Canvas, width: Float, height: Float, u: Float, palette: Palette, frame: CardFrame) {
        // The widgets' ornaments at half as large again as on a widget, so they carry on a phone.
        val unit = 1.5f * u
        val color = withAlpha(palette.ornament, 0xE0)
        when (frame) {
            CardFrame.MIHRAB -> MihrabOrnament.draw(canvas, width, height, unit, color)
            CardFrame.MANUSCRIPT -> WidgetOrnaments.draw(WidgetOrnament.CROWNED_FRAME, canvas, width, height, unit, color)
            CardFrame.ARABESQUE -> WidgetOrnaments.draw(WidgetOrnament.ARABESQUE_CORNERS, canvas, width, height, unit, color)
            CardFrame.KUFIC -> {
                WidgetOrnaments.draw(WidgetOrnament.KUFIC_CORNERS, canvas, width, height, unit, color)
                // On a card the corners are far apart: a fine rule joins them, as on a ruled page.
                joinCorners(canvas, width, height, inset = 8f * unit, reach = 28f * 0.7f * cornerScale(width, height, unit), u, palette)
            }
            CardFrame.STEPPED -> {
                WidgetOrnaments.draw(WidgetOrnament.STEPPED_CORNERS, canvas, width, height, unit, color)
                joinCorners(canvas, width, height, inset = 7f * unit, reach = 29f * 0.72f * cornerScale(width, height, unit), u, palette)
            }
            CardFrame.STARS -> stars(canvas, width, height, u, palette)
        }
    }

    /** The scale the widgets' corners are drawn at, as [WidgetOrnaments.draw] works it out. */
    private fun cornerScale(width: Float, height: Float, unit: Float): Float = minOf(unit, height / 120f, width / 100f)

    private fun joinCorners(canvas: Canvas, width: Float, height: Float, inset: Float, reach: Float, u: Float, palette: Palette) {
        val rule = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 0.6f * u
            color = withAlpha(palette.ornament, 0x70)
        }
        val gap = 3f * u
        canvas.drawLine(inset + reach + gap, inset, width - inset - reach - gap, inset, rule)
        canvas.drawLine(inset + reach + gap, height - inset, width - inset - reach - gap, height - inset, rule)
        canvas.drawLine(inset, inset + reach + gap, inset, height - inset - reach - gap, rule)
        canvas.drawLine(width - inset, inset + reach + gap, width - inset, height - inset - reach - gap, rule)
    }

    /**
     * A double ruled frame held by khatams: a large one at each corner and a small one at the middle
     * of each side, the rules stopping short of every star. Added for the cards on December 13, 2026.
     */
    private fun stars(canvas: Canvas, width: Float, height: Float, u: Float, palette: Palette) {
        val outer = 13f * u
        val inner = 18f * u
        val big = 9.5f * u
        val small = 5f * u
        val line = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 1.1f * u
            strokeJoin = Paint.Join.ROUND
            strokeCap = Paint.Cap.ROUND
            color = withAlpha(palette.ornament, 0xE0)
        }
        val fine = Paint(line).apply { strokeWidth = 0.6f * u; color = withAlpha(palette.ornament, 0x80) }
        val clearCorner = big + 2.5f * u
        val clearMiddle = small + 3f * u
        fun rules(inset: Float, paint: Paint) {
            val left = inset
            val right = width - inset
            val top = inset
            val bottom = height - inset
            for (y in listOf(top, bottom)) {
                canvas.drawLine(outer + clearCorner, y, width / 2 - clearMiddle, y, paint)
                canvas.drawLine(width / 2 + clearMiddle, y, width - outer - clearCorner, y, paint)
            }
            for (x in listOf(left, right)) {
                canvas.drawLine(x, outer + clearCorner, x, height / 2 - clearMiddle, paint)
                canvas.drawLine(x, height / 2 + clearMiddle, x, height - outer - clearCorner, paint)
            }
        }
        rules(outer, line)
        rules(inner, fine)
        val star = Path()
        for (x in listOf(outer, width - outer)) for (y in listOf(outer, height - outer)) addKhatam(star, x, y, big)
        for ((x, y) in listOf(width / 2 to outer, width / 2 to height - outer, outer to height / 2, width - outer to height / 2)) {
            addKhatam(star, x, y, small)
        }
        canvas.drawPath(star, line)
        val dot = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = withAlpha(palette.ornament, 0xE0) }
        for (x in listOf(outer, width - outer)) for (y in listOf(outer, height - outer)) canvas.drawCircle(x, y, 1.6f * u, dot)
        // A second, smaller khatam inside each corner's, turned an eighth, as in tilework.
        val turned = Path()
        for (x in listOf(outer, width - outer)) for (y in listOf(outer, height - outer)) addKhatam(turned, x, y, big * 0.55f, turn = PI / 8)
        canvas.drawPath(turned, fine)
    }

    /** The divider under the date, of the same family as [frame]. [cx], [cy] is its middle. */
    fun drawDivider(canvas: Canvas, cx: Float, cy: Float, u: Float, palette: Palette, frame: CardFrame) {
        when (frame) {
            CardFrame.MANUSCRIPT, CardFrame.ARABESQUE ->
                // The flourish of the home's date: two curling sprigs about a rosette.
                WidgetOrnaments.flourish(canvas, cx, cy, 86f * u, 1.45f * u, palette.ornament)
            CardFrame.STARS -> khatamDivider(canvas, cx, cy, u, palette)
            else -> WidgetOrnaments.divider(canvas, cx, cy, 74f * u, 1.3f * u, palette.ornament)
        }
    }

    private fun khatamDivider(canvas: Canvas, cx: Float, cy: Float, u: Float, palette: Palette) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 0.9f * u
            strokeJoin = Paint.Join.ROUND
            strokeCap = Paint.Cap.ROUND
            color = palette.ornament
        }
        val reach = 74f * u
        canvas.drawLine(cx - reach, cy, cx - 17f * u, cy, paint)
        canvas.drawLine(cx + 17f * u, cy, cx + reach, cy, paint)
        val star = Path()
        addKhatam(star, cx, cy, 6f * u)
        addKhatam(star, cx - 12f * u, cy, 2.6f * u)
        addKhatam(star, cx + 12f * u, cy, 2.6f * u)
        canvas.drawPath(star, paint)
        paint.style = Paint.Style.FILL
        canvas.drawCircle(cx, cy, 1.3f * u, paint)
    }

    /** A small picture of [backdrop] in [theme]'s colours, for the sheet's choice. */
    fun swatch(theme: CardTheme, backdrop: CardBackdrop, width: Int, height: Int): Bitmap {
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        // As a quarter of a card, so the lattice shows a few stars rather than a grey haze.
        drawBackdrop(Canvas(bitmap), width.toFloat(), height.toFloat(), width / 100f, palette(theme), backdrop)
        return bitmap
    }

    /**
     * A small card in [theme]'s colours on [backdrop], wearing [frame] and its divider, for the
     * sheet's choice. Its ornament is drawn about twice as large for its size as on a card, so a
     * thumbnail shows the shape of it rather than a hairline.
     */
    fun frameSwatch(theme: CardTheme, backdrop: CardBackdrop, frame: CardFrame, width: Int, height: Int): Bitmap {
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val u = width / 180f
        val palette = palette(theme)
        draw(canvas, width.toFloat(), height.toFloat(), u, palette, frame, backdrop)
        drawDivider(canvas, width / 2f, height * 0.36f, u * 0.8f, palette, frame)
        return bitmap
    }

    /** An oval gradient about [cx], [cy], [radius] across and [stretch] times that down. */
    private fun oval(cx: Float, cy: Float, radius: Float, stretch: Float, colors: IntArray, stops: FloatArray): Shader =
        RadialGradient(cx, cy, radius, colors, stops, Shader.TileMode.CLAMP).apply {
            setLocalMatrix(Matrix().apply { setScale(1f, stretch, cx, cy) })
        }

    /** The khatam: two squares crossed, a point up, down and to each side, or turned by [turn]. */
    private fun addKhatam(path: Path, cx: Float, cy: Float, radius: Float, turn: Double = 0.0) {
        val inner = radius * 0.7654f
        for (i in 0 until 16) {
            val angle = -PI / 2 + turn + i * PI / 8
            val r = if (i % 2 == 0) radius else inner
            val x = cx + (cos(angle) * r).toFloat()
            val y = cy + (sin(angle) * r).toFloat()
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        path.close()
    }

    private fun withAlpha(color: Int, alpha: Int): Int = color and 0x00FFFFFF or (alpha shl 24)

    /** [a] moved [t] of the way toward [b], channel by channel. */
    private fun mix(a: Int, b: Int, t: Float): Int {
        fun channel(shift: Int): Int {
            val x = (a ushr shift) and 0xFF
            val y = (b ushr shift) and 0xFF
            return (x + (y - x) * t).toInt().coerceIn(0, 255) shl shift
        }
        return (0xFF shl 24) or channel(16) or channel(8) or channel(0)
    }
}
