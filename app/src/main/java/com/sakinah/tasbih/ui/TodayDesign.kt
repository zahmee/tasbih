package com.sakinah.tasbih.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

// Approved tab palette. Applied locally so widgets and system settings stay independent.
internal val TodayGold = Color(0xFFB18B40)
internal val TodayEmerald = Color(0xFF095347)
internal val TodayIvory = Color(0xFFFFF9EA)

@Composable
internal fun todayBorder() = BorderStroke(1.dp, TodayGold.copy(alpha = 0.65f))

@Composable
internal fun todayPaper(): Color = if (MaterialTheme.colorScheme.surface.luminance() < 0.3f) {
    MaterialTheme.colorScheme.surface
} else Color(0xFFF9F5EA)

@Composable
internal fun TodayMedallion(modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit) {
    Box(modifier.size(44.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.matchParentSize()) {
            drawPath(khatamPath(center, size.minDimension / 2 - 1.dp.toPx()), TodayGold, style = Stroke(1.3.dp.toPx()))
        }
        content()
    }
}

/** Inset emerald petals separated by ivory channels, like the supplied tilework. */
@Composable
internal fun TodayDateRosette(modifier: Modifier = Modifier) {
    val paper = todayPaper()
    Canvas(modifier.size(88.dp)) {
        val origin = Offset(-6.dp.toPx(), center.y)
        val radius = size.minDimension * 0.66f
        fun point(angle: Double, reach: Float) = Offset(
            origin.x + cos(angle).toFloat() * reach,
            origin.y + sin(angle).toFloat() * reach,
        )
        repeat(8) { index ->
            val angle = -PI / 2 + index * PI / 4
            val vertices = listOf(
                point(angle, radius * 0.22f),
                point(angle - PI / 8, radius * 0.62f),
                point(angle, radius),
                point(angle + PI / 8, radius * 0.62f),
            )
            fun polygon(points: List<Offset>) = Path().apply {
                moveTo(points[0].x, points[0].y)
                points.drop(1).forEach { lineTo(it.x, it.y) }
                close()
            }
            val outline = polygon(vertices)
            drawPath(outline, paper)
            drawPath(outline, TodayGold.copy(alpha = 0.9f), style = Stroke(1.2.dp.toPx()))
            val middle = point(angle, radius * 0.58f)
            val inset = vertices.map { middle + (it - middle) * 0.72f }
            drawPath(polygon(inset), TodayEmerald.copy(alpha = if (index % 2 == 0) 0.62f else 0.42f))
        }
        drawPath(todayStar(origin, radius * 0.22f), paper)
        drawPath(todayStar(origin, radius * 0.22f), TodayGold, style = Stroke(0.8.dp.toPx()))
    }
}

/** Pointed eightfold star used only in the ornamental tilework, never as a control. */
private fun todayStar(center: Offset, radius: Float) = Path().apply {
    repeat(16) { index ->
        val angle = -PI / 2 + index * PI / 8
        val reach = if (index % 2 == 0) radius else radius * 0.62f
        val x = center.x + cos(angle).toFloat() * reach
        val y = center.y + sin(angle).toFloat() * reach
        if (index == 0) moveTo(x, y) else lineTo(x, y)
    }
    close()
}

@Composable
internal fun TodayDivider() {
    Canvas(Modifier.fillMaxWidth().height(18.dp)) {
        val gap = 12.dp.toPx()
        drawLine(TodayGold, Offset(0f, center.y), Offset(center.x - gap, center.y), 1.dp.toPx())
        drawLine(TodayGold, Offset(center.x + gap, center.y), Offset(size.width, center.y), 1.dp.toPx())
        drawPath(khatamPath(center, 7.dp.toPx()), TodayGold, style = Stroke(1.dp.toPx()))
    }
}

@Composable
internal fun TodayPrayerArtwork(showArch: Boolean = true, content: @Composable () -> Unit) {
    Box(Modifier.fillMaxWidth()) {
        if (showArch) Canvas(Modifier.matchParentSize()) {
            val w = size.width * 0.27f
            val x = size.width * 0.14f
            val y = size.height * 0.08f
            val arch = Path().apply {
                moveTo(x, size.height)
                lineTo(x, y + size.height * 0.46f)
                cubicTo(x, y + size.height * 0.32f, x + w * 0.1f, y + size.height * 0.34f, x + w * 0.1f, y + size.height * 0.29f)
                cubicTo(x + w * 0.1f, y + size.height * 0.13f, x + w * 0.4f, y + size.height * 0.09f, x + w * 0.5f, y)
                cubicTo(x + w * 0.6f, y + size.height * 0.09f, x + w * 0.9f, y + size.height * 0.13f, x + w * 0.9f, y + size.height * 0.29f)
                cubicTo(x + w * 0.9f, y + size.height * 0.34f, x + w, y + size.height * 0.32f, x + w, y + size.height * 0.46f)
                lineTo(x + w, size.height)
            }
            drawPath(arch, TodayGold.copy(alpha = 0.95f), style = Stroke(1.5.dp.toPx()))
            scale(0.975f, 0.987f, pivot = Offset(x + w / 2, size.height)) {
                drawPath(arch, TodayGold.copy(alpha = 0.55f), style = Stroke(0.5.dp.toPx()))
            }
        }
        Canvas(Modifier.matchParentSize()) {
            // A cropped diagonal cluster, kept outside the prayer's reading area.
            val step = 28.dp.toPx()
            val radius = step * 0.6f
            repeat(5) { row ->
                repeat(4) { column ->
                    if (row + column < 5) {
                        val alpha = (if (showArch) 0.78f else 0.12f) * (1f - (row + column) / 6f)
                        val center = Offset(column * step - step * 0.15f, row * step - step * 0.2f)
                        if (center.x + radius < size.width * 0.29f && center.y < size.height * 0.82f) {
                            drawPath(todayStar(center, radius), TodayGold.copy(alpha = alpha), style = Stroke(0.7.dp.toPx()))
                        }
                    }
                }
            }
        }
        content()
    }
}

/** A local palette for the remaining tabs, preserving the chosen night mode. */
@Composable
internal fun ApprovedTabTheme(content: @Composable () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val paper = todayPaper()
    val dark = colors.surface.luminance() < 0.3f
    val brand = com.sakinah.tasbih.ui.theme.LocalSakinahBrandColors.current
    androidx.compose.runtime.CompositionLocalProvider(
        com.sakinah.tasbih.ui.theme.LocalSakinahBrandColors provides brand.copy(
            antiqueGold = TodayGold, ornament = TodayGold, backdropTop = paper, backdropBottom = paper,
        ),
    ) {
        MaterialTheme(colorScheme = colors.copy(
            primary = if (dark) colors.primary else TodayEmerald,
            onPrimary = if (dark) colors.onPrimary else TodayIvory,
            secondaryContainer = TodayEmerald, onSecondaryContainer = TodayIvory,
            surface = paper, surfaceContainerLow = paper,
            outline = TodayGold, outlineVariant = TodayGold.copy(alpha = 0.55f),
        ), content = content)
    }
}

@Composable
internal fun ApprovedTabBackground(content: @Composable BoxScope.() -> Unit) {
    ApprovedTabTheme {
        androidx.compose.material3.Surface(color = todayPaper(), modifier = Modifier.fillMaxSize()) {
            Box(Modifier.fillMaxSize(), content = content)
        }
    }
}

/** Fine corner marks leave the actual reading area empty and do not intercept taps. */
internal fun Modifier.approvedReadingCorners() = this.drawBehind {
    val gap = 12.dp.toPx()
    val radius = 4.dp.toPx()
    for (x in listOf(gap, size.width - gap)) {
        for (y in listOf(gap, size.height - gap)) {
            drawPath(khatamPath(Offset(x, y), radius), TodayGold.copy(alpha = 0.6f), style = Stroke(0.8.dp.toPx()))
        }
    }
}

/** A fine title rule shared by secondary pages; no extra layout space or touch target. */
internal fun Modifier.approvedHeaderRule() = drawWithContent {
    drawContent()
    val gold = TodayGold.copy(alpha = 0.7f)
    val y = size.height - 6.dp.toPx()
    val middle = Offset(center.x, y)
    val inset = 20.dp.toPx()
    val gap = 10.dp.toPx()
    drawLine(gold, Offset(inset, y), Offset(center.x - gap, y), 0.8.dp.toPx())
    drawLine(gold, Offset(center.x + gap, y), Offset(size.width - inset, y), 0.8.dp.toPx())
    drawPath(khatamPath(middle, 4.dp.toPx()), TodayGold, style = Stroke(0.8.dp.toPx()))
}

/** Consistent active states for date, prayer, reminder and widget choices. */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
internal fun approvedSegmentedColors(): androidx.compose.material3.SegmentedButtonColors {
    val brand = com.sakinah.tasbih.ui.theme.LocalSakinahBrandColors.current
    return androidx.compose.material3.SegmentedButtonDefaults.colors(
        activeContainerColor = brand.heroStart,
        activeContentColor = brand.onHero,
        activeBorderColor = brand.antiqueGold,
        inactiveContainerColor = MaterialTheme.colorScheme.surface,
        inactiveBorderColor = MaterialTheme.colorScheme.outlineVariant,
    )
}

@Composable
internal fun approvedFilterChipColors(): androidx.compose.material3.SelectableChipColors {
    val brand = com.sakinah.tasbih.ui.theme.LocalSakinahBrandColors.current
    return androidx.compose.material3.FilterChipDefaults.filterChipColors(
        selectedContainerColor = brand.heroStart,
        selectedLabelColor = brand.onHero,
        selectedLeadingIconColor = brand.onHero,
        selectedTrailingIconColor = brand.onHero,
    )
}
