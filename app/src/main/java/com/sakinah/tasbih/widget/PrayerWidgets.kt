package com.sakinah.tasbih.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.content.res.ColorStateList
import android.content.res.Configuration
import android.graphics.Typeface
import android.graphics.drawable.Icon
import android.os.SystemClock
import android.text.SpannableString
import android.text.Spanned
import android.text.style.StyleSpan
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.widget.RemoteViews
import androidx.annotation.ColorRes
import com.sakinah.tasbih.MainActivity
import com.sakinah.tasbih.R
import com.sakinah.tasbih.alerts.PrayerAlarms
import com.sakinah.tasbih.calendar.HijriCalendar
import com.sakinah.tasbih.data.CalendarPreferencesRepository
import com.sakinah.tasbih.data.PrayerPreferencesRepository
import com.sakinah.tasbih.prayer.ObligatoryPrayers
import com.sakinah.tasbih.prayer.PrayerPhase
import com.sakinah.tasbih.prayer.PrayerSchedule
import com.sakinah.tasbih.ui.calendar.CalendarText
import com.sakinah.tasbih.ui.prayer.PrayerText
import java.time.Instant

/**
 * The prayer widgets: the next prayer, the day's five, and the Qibla. Only the first two change
 * with the prayer times; the Qibla changes only when the place does.
 */
enum class PrayerWidgetKind(val receiver: Class<out AppWidgetProvider>, val followsPrayers: Boolean) {
    NEXT(PrayerNextWidget::class.java, followsPrayers = true),
    DAY(PrayerDayWidget::class.java, followsPrayers = true),
    QIBLA(PrayerQiblaWidget::class.java, followsPrayers = false),
    ;

    fun placedIds(context: Context): List<Int> =
        AppWidgetManager.getInstance(context).getAppWidgetIds(ComponentName(context, receiver)).toList()

    companion object {
        /** Whether a widget on the home screen needs waking at each prayer's time. */
        fun anyPlaced(context: Context): Boolean = entries.any { it.followsPrayers && it.placedIds(context).isNotEmpty() }

        fun anyAtAll(context: Context): Boolean = entries.any { it.placedIds(context).isNotEmpty() }

        /** The kinds whose look the user chooses; the Qibla has none. */
        val styled = listOf(DAY, NEXT)

        /** The kind of the widget [appWidgetId], or null where it is not a prayer widget. */
        fun of(context: Context, appWidgetId: Int): PrayerWidgetKind? {
            val provider = AppWidgetManager.getInstance(context).getAppWidgetInfo(appWidgetId)?.provider?.className
            return entries.firstOrNull { it.receiver.name == provider }
        }

        /** The day's and the next prayer's widgets on the home screen, each kind numbered from 1 by when it was placed. */
        fun placedStyled(context: Context): List<PlacedPrayerWidget> = styled.flatMap { kind ->
            kind.placedIds(context).sorted().mapIndexed { index, id -> PlacedPrayerWidget(id, kind, index + 1) }
        }
    }
}

/** A prayer widget on the home screen: its id, its kind, and its number among those of its kind. */
data class PlacedPrayerWidget(val appWidgetId: Int, val kind: PrayerWidgetKind, val number: Int)

abstract class BasePrayerWidget : AppWidgetProvider() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == WidgetTicker.ACTION_TICK) {
            // The tick comes while the phone is in use. Where the phone has dropped an alarm, it
            // raises the alert that alarm was for, a few minutes late rather than never.
            runAsync {
                PrayerAlarms.mend(context, onlyIfOverdue = true)
                PrayerWidgetUpdater(context).updateAll()
            }
            return
        }
        super.onReceive(context, intent)
    }

    /**
     * Also after a restart, when Android updates every widget, and every six hours: this sets
     * the alarms again. They come first, so that a widget that cannot be drawn costs no alert.
     */
    override fun onUpdate(context: Context, manager: AppWidgetManager, appWidgetIds: IntArray) {
        runAsync {
            PrayerAlarms.mend(context)
            PrayerWidgetUpdater(context).updateAll()
        }
    }

    override fun onAppWidgetOptionsChanged(context: Context, manager: AppWidgetManager, appWidgetId: Int, newOptions: Bundle) {
        runAsync { PrayerWidgetUpdater(context).updateAll() }
    }

    override fun onEnabled(context: Context) {
        runAsync { PrayerAlarms.schedule(context) }
    }

    override fun onDisabled(context: Context) {
        runAsync { PrayerAlarms.schedule(context) }
    }

    /** A widget taken off the home screen takes its look with it. */
    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        runAsync { PrayerWidgetStyleRepository(context).remove(appWidgetIds.toList()) }
    }

    /** After a backup is restored each widget comes back under a new id, and its look moves with it. */
    override fun onRestored(context: Context, oldWidgetIds: IntArray, newWidgetIds: IntArray) {
        runAsync {
            PrayerWidgetStyleRepository(context).remap(oldWidgetIds, newWidgetIds)
            PrayerWidgetUpdater(context).updateAll()
        }
    }
}

// These names are how Android remembers widgets already on a home screen; they must not change.
class PrayerNextWidget : BasePrayerWidget()

class PrayerDayWidget : BasePrayerWidget()

class PrayerQiblaWidget : BasePrayerWidget()

/**
 * Draws the prayer widgets: text on Anaa's paper, nothing that moves. The next prayer changes at
 * each prayer's time, when that time's alarm redraws them, so no countdown has to tick here.
 */
class PrayerWidgetUpdater(context: Context) {
    private val app = context.applicationContext
    private val manager get() = AppWidgetManager.getInstance(app)

    suspend fun updateAll() {
        if (!PrayerWidgetKind.anyAtAll(app)) {
            WidgetTicker.set(app, on = false)
            return
        }
        val settings = PrayerPreferencesRepository(app).current()
        val calendarSettings = CalendarPreferencesRepository(app).current()
        val schedule = settings.place?.let { PrayerSchedule(it, settings, HijriCalendar.from(calendarSettings)) }
        val calendarText = CalendarText(app, calendarSettings)
        val text = PrayerText(app)
        val nextIds = PrayerWidgetKind.NEXT.placedIds(app)
        val dayIds = PrayerWidgetKind.DAY.placedIds(app)
        // Each widget in its own look; one drawn for the first time takes the default for its own.
        val styles = PrayerWidgetStyleRepository(app).stylesFor(nextIds + dayIds)
        nextIds.forEach { manager.updateAppWidget(it, nextViews(it, schedule, text, calendarText, styles.getValue(it))) }
        dayIds.forEach { manager.updateAppWidget(it, daySized(it, schedule, text, calendarText, styles.getValue(it))) }
        // Only a bar has to move between prayers; the countdown ticks by itself.
        WidgetTicker.set(app, on = schedule != null && styles.values.any { it.progress })
        PrayerWidgetKind.QIBLA.placedIds(app).forEach { manager.updateAppWidget(it, qiblaViews(it, schedule, text)) }
    }

    private fun qiblaViews(appWidgetId: Int, schedule: PrayerSchedule?, text: PrayerText): RemoteViews =
        RemoteViews(app.packageName, R.layout.anaa_widget_qibla).apply {
            val bearing = schedule?.let { text.degrees(it.qiblaBearing) }
            setTextViewText(R.id.qb_bearing, bearing ?: app.getString(R.string.qibla_title))
            setContentDescription(
                R.id.qb_root,
                bearing?.let { app.getString(R.string.qibla_bearing, it) } ?: app.getString(R.string.prayer_choose_place),
            )
            setOnClickPendingIntent(
                R.id.qb_root,
                PendingIntent.getActivity(
                    app,
                    appWidgetId,
                    MainActivity.qiblaIntent(app).setData(Uri.parse("anaa://qibla/$appWidgetId")),
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                ),
            )
        }

    /** The ids of the parts both prayer widgets share. */
    private data class Chrome(
        val root: Int,
        val bg: Int,
        val pattern: Int,
        val divider: Int,
        val progress: Int,
        val gradient: Int,
        val lines: List<LineIds>,
    )

    /**
     * A colour by day and by night. From Android 12 the launcher is given both and picks between
     * them itself, so a widget on the automatic paper keeps its words readable when the phone
     * turns dark or light, without being drawn again. Until December 8, 2026 only the paper and
     * the plain words turned, and the green ones stayed as they were until the next drawing.
     */
    private data class ByTheme(val day: Int, val night: Int)

    private val nightNow
        get() = (app.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES

    /** What a widget is drawn with, worked out once per update. */
    private inner class Look(val style: PrayerWidgetStyle) {
        val day = WidgetPalette.of(style, night = false)
        val night = WidgetPalette.of(style, night = true)
        private val innerDay = WidgetPalette.inner(style, night = false)
        private val innerNight = WidgetPalette.inner(style, night = true)

        /** A colour on the paper. */
        fun color(pick: (WidgetPalette) -> Int) = ByTheme(pick(day), pick(night))

        /** A colour of the prayers: that of their box once it is what they stand on. */
        fun inner(pick: (WidgetPalette) -> Int) = ByTheme(pick(innerDay), pick(innerNight))

        /** How strongly the prayer marked is laid on, the same by day and by night. */
        val markAlpha = innerDay.markAlpha
        // Anaa's own paper and ink follow day and night by themselves from Android 12.
        val followsTheme = style.surface == WidgetSurface.AUTO && style.ink == WidgetInk.AUTO
        val scale = when (style.scale) {
            WidgetScale.SMALL -> 0.86f
            WidgetScale.MEDIUM -> 1f
            WidgetScale.LARGE -> 1.18f
        }
        val pattern = style.ornament == WidgetOrnament.PATTERN || style.ornament == WidgetOrnament.FRAME
        val divider = style.ornament != WidgetOrnament.NONE
    }

    /**
     * The paper, the mihrab or frame over it, and the divider and its colour, as the user chose
     * them. [widthDp] and [heightDp] are the size the widget is drawn for, where it is known.
     */
    private fun drawChrome(views: RemoteViews, ids: Chrome, look: Look, appWidgetId: Int, widthDp: Int? = null, heightDp: Int? = null) {
        val ornament = look.style.ornament
        tintPaper(views, ids.bg, look)
        views.setInt(ids.bg, "setImageAlpha", look.style.opacity * 255 / 100)
        val density = app.resources.displayMetrics.density
        val (across, down) = IslamicFrames.padding(ornament)
        views.setViewPadding(ids.root, (across * density).toInt(), (down * density).toInt(), (across * density).toInt(), (down * density).toInt())
        if (look.pattern || IslamicFrames.framesWidget(ornament)) {
            // Drawn at the widget's own size, so the arch and the corners keep their shape whatever the size.
            val options = manager.getAppWidgetOptions(appWidgetId)
            val width = widthDp?.takeIf { it > 0 } ?: widgetWidth(appWidgetId)
            val height = heightDp?.takeIf { it > 0 } ?: options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT).takeIf { it > 0 } ?: 110
            val radius = app.resources.getDimension(R.dimen.anaa_widget_radius) / density
            // In white, for the launcher to tint with the accent of the day or the night.
            val picture = if (look.pattern) {
                MihrabOrnament.bitmap(width, height, density, radius, 0x00FFFFFF or (look.day.patternAlpha shl 24))
            } else {
                // The frames are the ornament itself, not a watermark, so they are drawn stronger.
                IslamicFrames.bitmap(ornament, width, height, density, radius, 0x00FFFFFF or (look.day.frameAlpha shl 24))
            }
            views.setImageViewBitmap(ids.pattern, picture)
            tintImage(views, ids.pattern, look.color { it.accent })
            views.setViewVisibility(ids.pattern, View.VISIBLE)
        } else {
            views.setViewVisibility(ids.pattern, View.GONE)
        }
        views.setImageViewBitmap(ids.divider, IslamicFrames.dividerBitmap(
            if (ids.divider == R.id.nx_divider) 120 else 180, 16, density,
            floral = ornament == WidgetOrnament.FLOURISH,
        ))
        tintImage(views, ids.divider, look.color { it.accent })
        views.setInt(ids.divider, "setImageAlpha", 170)
    }

    /**
     * The bar of the time passed since the last prayer. It moves as the widget is drawn again,
     * which [WidgetTicker] asks for every few minutes while the screen is on.
     */
    private fun drawProgress(views: RemoteViews, ids: Chrome, look: Look, schedule: PrayerSchedule, now: Instant, widthDp: Int) {
        val id = ids.progress
        val gradient = look.style.progress && look.style.progressGradient
        views.setViewVisibility(id, if (look.style.progress && !gradient) View.VISIBLE else View.GONE)
        views.setViewVisibility(ids.gradient, if (gradient) View.VISIBLE else View.GONE)
        if (!look.style.progress) return
        val share = passedShare(schedule.previous(now).time.toInstant(), schedule.next(now).time.toInstant(), now, PROGRESS_MAX)
        if (gradient) {
            // A launcher can tint a bar with one colour only, so the bar of many is a picture.
            val width = widthDp - 2 * (IslamicFrames.padding(look.style.ornament).first + TimeBar.MARGIN_DP)
            fun bar(palette: WidgetPalette) =
                TimeBar.bitmap(width, app.resources.displayMetrics.density, share / PROGRESS_MAX.toFloat(), palette.darkPaper)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && look.day.darkPaper != look.night.darkPaper) {
                views.setIcon(ids.gradient, "setImageIcon", Icon.createWithBitmap(bar(look.day)), Icon.createWithBitmap(bar(look.night)))
            } else {
                views.setImageViewBitmap(ids.gradient, bar(if (nightNow) look.night else look.day))
            }
            return
        }
        views.setProgressBar(id, PROGRESS_MAX, share, false)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            fun tint(method: String, color: ByTheme) =
                views.setColorStateList(id, method, ColorStateList.valueOf(color.day), ColorStateList.valueOf(color.night))
            tint("setProgressTintList", look.color { it.progress(look.style) })
            tint("setProgressBackgroundTintList", look.color { it.textSoft and 0x00FFFFFF or (0x40 shl 24) })
        }
    }

    /** The user's lines, each side text or a countdown; returns what they say, for the screen reader. */
    private fun drawLines(
        views: RemoteViews,
        all: List<LineIds>,
        shown: List<WidgetLine>,
        look: Look,
        schedule: PrayerSchedule,
        text: PrayerText,
        calendarText: CalendarText,
        now: Instant,
        firstIsHeading: Boolean,
    ): List<String> {
        val next = schedule.next(now)
        // The dates are today's, not the next prayer's: after Isha the next prayer is tomorrow's
        // Fajr, and until November 23, 2026 the lines showed tomorrow's weekday from Isha to
        // midnight. The Hijri day turns at Maghrib where the user chose so, as everywhere else.
        val today = schedule.today(now)
        val hijriDay = com.sakinah.tasbih.calendar.hijriDayFor(
            today,
            now,
            schedule.day(today)[com.sakinah.tasbih.prayer.Prayer.MAGHRIB].toInstant(),
            calendarText.settings.hijriDayFromMaghrib,
        )
        val said = mutableListOf<String>()
        all.forEachIndexed { index, ids ->
            val line = shown.getOrNull(index)
            views.setViewVisibility(ids.row, if (line == null) View.GONE else View.VISIBLE)
            if (line == null) return@forEachIndexed
            val single = line.right == LineItem.NONE || line.left == LineItem.NONE
            listOf(
                Triple(line.right, ids.right, ids.rightClock),
                Triple(line.left, ids.left, ids.leftClock),
            ).forEachIndexed { side, (item, textId, clockId) ->
                if (item == LineItem.NONE) {
                    hide(views, textId, clockId)
                    return@forEachIndexed
                }
                // The user's colour for the line; else a heading line is in the accent, the rest in the soft ink.
                val heading = firstIsHeading && index == 0
                val color = look.color { it.line(line.color) ?: if (heading) it.accent else it.textSoft }
                val auto = if (line.color != LineColor.AUTO || heading || !look.followsTheme) null else R.color.anaa_widget_text_soft
                val gravity = when {
                    single -> Gravity.CENTER
                    side == 0 -> Gravity.START or Gravity.CENTER_VERTICAL
                    else -> Gravity.END or Gravity.CENTER_VERTICAL
                }
                if (item == LineItem.COUNTDOWN) {
                    // A Chronometer counts in the launcher itself, so the widget needs no wake
                    // every second; the alarm at each adhan, iqama and end of the count after it
                    // draws the next. To the adhan, then to the iqama, then up from the iqama.
                    views.setViewVisibility(textId, View.GONE)
                    views.setViewVisibility(clockId, View.VISIBLE)
                    val (target, countDown, format, spoken) = when (val phase = schedule.phase(now)) {
                        is PrayerPhase.ToAdhan -> {
                            val name = text.name(phase.next.prayer, phase.next.time)
                            Clock(phase.next.time, true, app.getString(R.string.widget_countdown, name, "%s"),
                                app.getString(R.string.widget_countdown, name, text.time(phase.next.time)))
                        }
                        is PrayerPhase.ToIqama -> {
                            val name = text.name(phase.prayer.prayer, phase.prayer.time)
                            Clock(phase.iqama, true, app.getString(R.string.widget_iqama_countdown, name, "%s"),
                                app.getString(R.string.widget_iqama_said, name, text.time(phase.iqama)))
                        }
                        is PrayerPhase.SinceIqama -> {
                            val name = text.name(phase.prayer.prayer, phase.prayer.time)
                            Clock(phase.iqama, false, app.getString(R.string.widget_since_iqama, name, "%s"),
                                app.getString(R.string.widget_since_iqama_said, name, text.time(phase.iqama)))
                        }
                    }
                    val apart = java.time.Duration.between(now, target.toInstant()).toMillis()
                    // Counting down never starts below zero; counting up never starts above it.
                    val base = SystemClock.elapsedRealtime() + if (countDown) apart.coerceAtLeast(0) else apart.coerceAtMost(0)
                    views.setChronometer(clockId, base, format, true)
                    views.setChronometerCountDown(clockId, countDown)
                    views.setInt(clockId, "setGravity", gravity)
                    views.setTextViewTextSize(clockId, TypedValue.COMPLEX_UNIT_SP, 12 * look.scale)
                    textColor(views, clockId, color, auto)
                    said += spoken
                } else {
                    val words = when (item) {
                        LineItem.HIJRI_DATE -> calendarText.hijriDate(hijriDay, look.style.hijriMonth)
                        LineItem.GREGORIAN_DATE -> calendarText.gregorianDate(today, look.style.gregorianMonth)
                        LineItem.WEEKDAY -> calendarText.weekday(today.dayOfWeek)
                        LineItem.PLACE -> schedule.place.name
                        LineItem.NEXT_PRAYER -> "${text.name(next.prayer, next.time)} ${text.time(next.time)}"
                        LineItem.DHIKR -> WidgetDhikr[java.time.LocalDate.now().dayOfYear % WidgetDhikr.size]
                        LineItem.COUNTDOWN, LineItem.NONE -> ""
                    }
                    showText(views, textId, clockId, words, single, look.style.weight)
                    views.setInt(textId, "setGravity", gravity)
                    views.setTextViewTextSize(textId, TypedValue.COMPLEX_UNIT_SP, 12 * look.scale)
                    textColor(views, textId, color, auto)
                    said += words
                }
            }
        }
        return said
    }

    /** What the countdown line counts toward or from, how, and what it says to a screen reader. */
    private data class Clock(val target: java.time.ZonedDateTime, val countDown: Boolean, val format: String, val spoken: String)

    private fun widgetWidth(appWidgetId: Int): Int =
        manager.getAppWidgetOptions(appWidgetId).getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH).takeIf { it > 0 } ?: 250

    private fun widgetHeight(appWidgetId: Int, fallback: Int): Int =
        manager.getAppWidgetOptions(appWidgetId).getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT).takeIf { it > 0 } ?: fallback

    internal fun nextViews(
        appWidgetId: Int,
        schedule: PrayerSchedule?,
        text: PrayerText,
        calendarText: CalendarText,
        style: PrayerWidgetStyle,
    ): RemoteViews {
        val views = RemoteViews(app.packageName, R.layout.anaa_widget_prayer_next)
        views.setOnClickPendingIntent(R.id.nx_root, openPrayer(appWidgetId))
        val look = Look(style)
        drawChrome(views, NEXT_CHROME, look, appWidgetId)
        textColor(views, R.id.nx_name, look.color { it.line(style.nameColor) ?: it.accent }, null)
        textColor(
            views,
            R.id.nx_time,
            look.color { it.line(style.timeColor) ?: it.text },
            if (style.timeColor == LineColor.AUTO && look.followsTheme) R.color.anaa_widget_text else null,
        )
        if (schedule == null) {
            views.setTextViewText(R.id.nx_name, app.getString(R.string.prayer_title))
            views.setTextViewText(R.id.nx_time, app.getString(R.string.prayer_choose_place))
            NEXT_CHROME.lines.forEach { views.setViewVisibility(it.row, View.GONE) }
            views.setViewVisibility(R.id.nx_divider, View.GONE)
            views.setViewVisibility(R.id.nx_progress, View.GONE)
            views.setViewVisibility(R.id.nx_gradient, View.GONE)
            return views
        }
        val now = Instant.now()
        val next = schedule.next(now)
        val day = schedule.day(next.time.toLocalDate())
        val name = text.name(next.prayer, next.time)
        views.setTextViewText(R.id.nx_name, weighted(name, style.weight))
        views.setTextViewText(R.id.nx_time, weighted(text.time(next.time), style.timeWeight))

        // The name and time come first, then the bar, then the lines; the ruled star last.
        val height = widgetHeight(appWidgetId, 110)
        val lineHeight = 17 * look.scale
        val room = height - 2 * IslamicFrames.padding(style.ornament).second - 52 - (if (style.progress) 8 else 0)
        val lines = style.nextLines.filterNot { it.isEmpty }
        val shown = lines.take((room / lineHeight).toInt().coerceIn(0, lines.size))
        val dividerFits = room - shown.size * lineHeight >= DIVIDER_DP
        views.setViewVisibility(R.id.nx_divider, if (look.divider && shown.isNotEmpty() && dividerFits) View.VISIBLE else View.GONE)
        val said = drawLines(views, NEXT_CHROME.lines, shown, look, schedule, text, calendarText, now, firstIsHeading = false)
        drawProgress(views, NEXT_CHROME, look, schedule, now, widgetWidth(appWidgetId))
        views.setContentDescription(
            R.id.nx_root,
            (listOf(app.getString(R.string.prayer_next), name, text.time(next.time)) + said).filter { it.isNotBlank() }.joinToString("، "),
        )
        return views
    }

    /**
     * The day widget for each size the launcher may give it, from Android 12, so the lines meet
     * the prayers at the width it really has; before that, for its width as the phone is held.
     */
    private fun daySized(
        appWidgetId: Int,
        schedule: PrayerSchedule?,
        text: PrayerText,
        calendarText: CalendarText,
        style: PrayerWidgetStyle,
    ): RemoteViews {
        val options = manager.getAppWidgetOptions(appWidgetId)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val sizes = options.getParcelableArrayList(AppWidgetManager.OPTION_APPWIDGET_SIZES, android.util.SizeF::class.java)
                .orEmpty().distinct().take(MAX_SIZES)
            if (sizes.isNotEmpty()) {
                return RemoteViews(sizes.associateWith { dayViews(appWidgetId, schedule, text, calendarText, style, it.width, it.height) })
            }
        }
        // A widget is its narrowest and tallest in portrait, its widest and shortest on its side.
        val landscape = app.resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
        val width = options.getInt(if (landscape) AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH else AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH)
        val height = options.getInt(if (landscape) AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT else AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT)
        return dayViews(appWidgetId, schedule, text, calendarText, style, width.toFloat(), height.takeIf { it > 0 }?.toFloat() ?: 110f)
    }

    internal fun dayViews(
        appWidgetId: Int,
        schedule: PrayerSchedule?,
        text: PrayerText,
        calendarText: CalendarText,
        style: PrayerWidgetStyle,
        width: Float,
        height: Float,
    ): RemoteViews {
        val views = RemoteViews(app.packageName, R.layout.anaa_widget_prayer_day)
        views.setOnClickPendingIntent(R.id.pd_root, openPrayer(appWidgetId))
        val look = Look(style)
        drawChrome(views, DAY_CHROME, look, appWidgetId, width.toInt(), height.toInt())

        if (schedule == null) {
            LINES.forEachIndexed { index, line -> views.setViewVisibility(line.row, if (index == 0) View.VISIBLE else View.GONE) }
            val first = LINES[0]
            showText(views, first.right, first.rightClock, app.getString(R.string.prayer_choose_place), centred = true)
            hide(views, first.left, first.leftClock)
            textColor(views, first.right, look.color { it.accent }, null)
            views.setViewVisibility(R.id.pd_divider, View.GONE)
            views.setViewVisibility(R.id.pd_gap_below, View.GONE)
            views.setViewVisibility(R.id.pd_progress, View.GONE)
            views.setViewVisibility(R.id.pd_gradient, View.GONE)
            CELLS.forEachIndexed { index, (_, name, time) ->
                views.setTextViewText(name, "")
                views.setTextViewText(time, "")
                views.setViewVisibility(MARKS[index], View.INVISIBLE)
            }
            return views
        }

        // After Isha the widget already shows the next day, whose Fajr is the next prayer.
        val now = Instant.now()
        val next = schedule.next(now)
        val day = schedule.day(next.time.toLocalDate())

        // The prayers come first; then the lines, the first ones first; the ruled star only
        // where room is left over.
        val lineHeight = 18 * look.scale
        val room = height - 2 * IslamicFrames.padding(style.ornament).second - 54 * look.scale - (if (style.progress) 8 else 0)
        val lines = style.lines.filterNot { it.isEmpty }
        val shown = lines.take((room / lineHeight).toInt().coerceIn(0, lines.size))
        val dividerFits = room - shown.size * lineHeight >= DIVIDER_DP
        val divider = look.divider && shown.isNotEmpty() && dividerFits
        views.setViewVisibility(R.id.pd_divider, if (divider) View.VISIBLE else View.GONE)
        // The spare room is shared evenly: above the lines, round the star, below the prayers.
        views.setViewVisibility(R.id.pd_gap_above, if (shown.isEmpty()) View.GONE else View.VISIBLE)
        views.setViewVisibility(R.id.pd_gap_below, if (divider) View.VISIBLE else View.GONE)
        val said = drawLines(views, LINES, shown, look, schedule, text, calendarText, now, firstIsHeading = true)

        // The prayers' own colours: those of their box once it is what they stand on.
        val onBox = style.prayersBox && style.boxOpacity >= WidgetPalette.BOX_SETS_INK
        val themed = look.followsTheme && !onBox
        drawBox(views, look)
        val softName = if (style.nameColor == LineColor.AUTO && themed) R.color.anaa_widget_text_soft else null
        val plainTime = if (style.timeColor == LineColor.AUTO && themed) R.color.anaa_widget_text else null
        // The prayer marked: the next one, or the one whose time it is, as the user chose.
        val marked = if (style.markCurrent) schedule.current(now)?.prayer ?: next.prayer else next.prayer
        ObligatoryPrayers.forEachIndexed { index, prayer ->
            val (_, name, time) = CELLS[index]
            val mark = MARKS[index]
            val isNext = prayer == marked
            val nameText = text.name(prayer, day[prayer])
            // The next prayer's name is bold, as its time alone carries the mark.
            views.setTextViewText(name, weighted(nameText, if (isNext) WidgetWeight.BOLD else style.weight))
            views.setTextViewText(time, timeWords(text.time(day[prayer]), style.timeWeight))
            views.setTextViewTextSize(name, TypedValue.COMPLEX_UNIT_SP, 13 * look.scale)
            // The Arabic digits «123» run wider than the Hindi ones, so they are set a little smaller.
            views.setTextViewTextSize(time, TypedValue.COMPLEX_UNIT_SP, (if (com.sakinah.tasbih.data.DigitStyle.western) 13.5f else 15f) * look.scale)
            if (isNext) {
                views.setViewVisibility(mark, View.VISIBLE)
                views.setImageViewResource(
                    mark,
                    if (style.nextMark == NextMark.OUTLINE) R.drawable.anaa_widget_mark_outline else R.drawable.anaa_widget_mark_filled,
                )
                tintImage(views, mark, look.inner { it.accent })
                views.setInt(mark, "setImageAlpha", look.markAlpha)
                textColor(views, name, look.inner { it.line(style.nameColor) ?: it.accent }, null)
                textColor(views, time, look.inner { it.nextText(style.nextMark) }, null)
            } else {
                views.setViewVisibility(mark, View.INVISIBLE)
                textColor(views, name, look.inner { it.line(style.nameColor) ?: it.textSoft }, softName)
                textColor(views, time, look.inner { it.line(style.timeColor) ?: it.text }, plainTime)
            }
        }
        alignLines(views, width, look, text, day, marked)
        drawProgress(views, DAY_CHROME, look, schedule, now, width.toInt().takeIf { it > 0 } ?: widgetWidth(appWidgetId))
        val prayers = ObligatoryPrayers.joinToString("، ") { "${text.name(it, day[it])} ${text.time(day[it])}" }
        views.setContentDescription(
            R.id.pd_root,
            (said + app.getString(R.string.widget_next_said, text.name(next.prayer, next.time)) + prayers).filter { it.isNotBlank() }.joinToString("، "),
        )
        return views
    }

    /**
     * Sets the lines in from the widget's sides so their ends meet the outer edges of Fajr's words
     * on the right and Isha's on the left.
     */
    private fun alignLines(
        views: RemoteViews,
        width: Float,
        look: Look,
        text: PrayerText,
        day: com.sakinah.tasbih.prayer.PrayerDay,
        marked: com.sakinah.tasbih.prayer.Prayer,
    ) {
        val metrics = app.resources.displayMetrics
        val style = look.style
        fun words(prayer: com.sakinah.tasbih.prayer.Prayer): Float {
            val paint = android.text.TextPaint(android.graphics.Paint.ANTI_ALIAS_FLAG)
            fun px(sp: Float) = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, sp, metrics)
            paint.typeface = if (prayer == marked || style.weight == WidgetWeight.BOLD) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
            paint.textSize = px(13 * look.scale)
            val name = paint.measureText(text.name(prayer, day[prayer]))
            val time = text.time(day[prayer])
            val space = time.lastIndexOf(' ')
            paint.typeface = if (style.timeWeight == WidgetWeight.BOLD) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
            paint.textSize = px((if (com.sakinah.tasbih.data.DigitStyle.western) 13.5f else 15f) * look.scale)
            var clock = paint.measureText(if (space > 0) time.substring(0, space) else time)
            if (space > 0) {
                paint.textSize *= 0.58f
                clock += paint.measureText(" " + time.substring(space + 1))
            }
            return maxOf(name, clock)
        }
        val density = metrics.density
        val box = if (style.prayersBox) 3 * density else 0f
        val insets = LineInsets.of(
            row = if (width > 0) (width - 2 * IslamicFrames.padding(style.ornament).first) * density else 0f,
            box = box,
            right = words(ObligatoryPrayers.first()),
            left = words(ObligatoryPrayers.last()),
        )
        LINES.forEach { views.setViewPadding(it.row, insets.left.toInt(), 0, insets.right.toInt(), 0) }
    }

    /**
     * The prayers' box: its fill, of the colour and strength the user chose, and its fine line in
     * the accent. Each is a solid picture whose strength is its alpha, as only that the launcher keeps.
     */
    private fun drawBox(views: RemoteViews, look: Look) {
        val style = look.style
        val density = app.resources.displayMetrics.density
        if (!style.prayersBox) {
            views.setViewVisibility(R.id.pd_box_fill, View.GONE)
            views.setViewVisibility(R.id.pd_box_line, View.GONE)
            views.setViewPadding(R.id.pd_row, 0, 0, 0, 0)
            return
        }
        val fill = style.boxOpacity * 255 / 100
        views.setViewVisibility(R.id.pd_box_fill, if (fill > 0) View.VISIBLE else View.GONE)
        views.setInt(R.id.pd_box_fill, "setColorFilter", WidgetPalette.boxColor(style))
        views.setInt(R.id.pd_box_fill, "setImageAlpha", fill)
        views.setViewVisibility(R.id.pd_box_line, if (style.boxLine) View.VISIBLE else View.GONE)
        tintImage(views, R.id.pd_box_line, look.color { it.accent })
        views.setInt(R.id.pd_box_line, "setImageAlpha", BOX_LINE_ALPHA)
        views.setViewPadding(R.id.pd_row, (3 * density).toInt(), (3 * density).toInt(), (3 * density).toInt(), (3 * density).toInt())
    }

    private fun showText(views: RemoteViews, textId: Int, clockId: Int, words: String, centred: Boolean, weight: WidgetWeight = WidgetWeight.REGULAR) {
        views.setViewVisibility(clockId, View.GONE)
        views.setViewVisibility(textId, View.VISIBLE)
        views.setTextViewText(textId, weighted(words, weight))
        if (centred) views.setInt(textId, "setGravity", Gravity.CENTER)
    }

    /**
     * A prayer's time in five narrow cells: «ص» and «م» a size smaller than the digits, so the
     * time keeps its whole width, the wider Arabic digits «123» too.
     */
    private fun timeWords(words: String, weight: WidgetWeight): CharSequence {
        val space = words.lastIndexOf(' ')
        // A thin space before «ص» and «م» rather than a whole one.
        val narrow = if (space > 0) words.substring(0, space) + " " + words.substring(space + 1) else words
        val styled = SpannableString(weighted(narrow, weight))
        if (space > 0) styled.setSpan(android.text.style.RelativeSizeSpan(0.58f), space, narrow.length, Spanned.SPAN_INCLUSIVE_EXCLUSIVE)
        return styled
    }

    /** Words in [weight]: bold is a span, the one kind a widget keeps. */
    private fun weighted(words: String, weight: WidgetWeight): CharSequence =
        if (weight == WidgetWeight.REGULAR) {
            words
        } else {
            SpannableString(words).apply { setSpan(StyleSpan(Typeface.BOLD), 0, length, Spanned.SPAN_INCLUSIVE_EXCLUSIVE) }
        }

    private fun hide(views: RemoteViews, textId: Int, clockId: Int) {
        views.setViewVisibility(textId, View.GONE)
        views.setViewVisibility(clockId, View.GONE)
    }

    /** [method], which takes one colour, with the one of the day or the night: see [ByTheme]. */
    private fun setColor(views: RemoteViews, viewId: Int, method: String, color: ByTheme) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            views.setColorInt(viewId, method, color.day, color.night)
        } else {
            views.setInt(viewId, method, if (nightNow) color.night else color.day)
        }
    }

    /** Words in [color]; with [auto] from Android 12 the launcher takes Anaa's own colour instead. */
    private fun textColor(views: RemoteViews, viewId: Int, color: ByTheme, @ColorRes auto: Int?) {
        if (auto != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            views.setColorStateList(viewId, "setTextColor", auto)
        } else {
            setColor(views, viewId, "setTextColor", color)
        }
    }

    /** A white picture tinted to [color]. A colour filter keeps what is clear clear, so a ruled frame stays a line. */
    private fun tintImage(views: RemoteViews, viewId: Int, color: ByTheme) = setColor(views, viewId, "setColorFilter", color)

    /** The paper in its colour; the automatic one is Anaa's own day-and-night colour from Android 12. */
    private fun tintPaper(views: RemoteViews, viewId: Int, look: Look) {
        when {
            Build.VERSION.SDK_INT < Build.VERSION_CODES.S -> tintImage(views, viewId, look.color { it.surface })
            look.style.surface == WidgetSurface.AUTO -> views.setColorStateList(viewId, "setImageTintList", R.color.anaa_widget_surface)
            else -> views.setColorStateList(viewId, "setImageTintList", ColorStateList.valueOf(look.day.surface))
        }
    }

    /** From Android 12 the launcher resolves the colour itself, so it follows day and night mode. */
    private fun applyColor(views: RemoteViews, viewId: Int, @ColorRes color: Int) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            views.setColorStateList(viewId, "setTextColor", color)
        } else {
            views.setTextColor(viewId, app.getColor(color))
        }
    }

    private fun openPrayer(appWidgetId: Int): PendingIntent = PendingIntent.getActivity(
        app,
        appWidgetId,
        MainActivity.prayerIntent(app).setData(Uri.parse("anaa://prayer/$appWidgetId")),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    /** One of the three lines: its row, and for each side a text and a countdown. */
    private data class LineIds(val row: Int, val right: Int, val rightClock: Int, val left: Int, val leftClock: Int)

    private companion object {
        const val DIVIDER_DP = 16
        /** The most layouts by size a widget may be given. */
        const val MAX_SIZES = 16
        const val PROGRESS_MAX = 1000
        val LINES = listOf(
            LineIds(R.id.pd_line_0, R.id.pd_l0_r, R.id.pd_l0_rc, R.id.pd_l0_l, R.id.pd_l0_lc),
            LineIds(R.id.pd_line_1, R.id.pd_l1_r, R.id.pd_l1_rc, R.id.pd_l1_l, R.id.pd_l1_lc),
            LineIds(R.id.pd_line_2, R.id.pd_l2_r, R.id.pd_l2_rc, R.id.pd_l2_l, R.id.pd_l2_lc),
        )
        val MARKS = listOf(R.id.pd_mark_0, R.id.pd_mark_1, R.id.pd_mark_2, R.id.pd_mark_3, R.id.pd_mark_4)
        /** The box's line: clear, without competing with the words. */
        const val BOX_LINE_ALPHA = 150
        val DAY_CHROME = Chrome(
            root = R.id.pd_root,
            bg = R.id.pd_bg,
            pattern = R.id.pd_pattern,
            divider = R.id.pd_divider,
            progress = R.id.pd_progress,
            gradient = R.id.pd_gradient,
            lines = LINES,
        )
        val NEXT_CHROME = Chrome(
            root = R.id.nx_root,
            bg = R.id.nx_bg,
            pattern = R.id.nx_pattern,
            divider = R.id.nx_divider,
            progress = R.id.nx_progress,
            gradient = R.id.nx_gradient,
            lines = listOf(
                LineIds(R.id.nx_line_0, R.id.nx_l0_r, R.id.nx_l0_rc, R.id.nx_l0_l, R.id.nx_l0_lc),
                LineIds(R.id.nx_line_1, R.id.nx_l1_r, R.id.nx_l1_rc, R.id.nx_l1_l, R.id.nx_l1_lc),
            ),
        )
        val CELLS = listOf(
            Triple(R.id.pd_cell_0, R.id.pd_name_0, R.id.pd_time_0),
            Triple(R.id.pd_cell_1, R.id.pd_name_1, R.id.pd_time_1),
            Triple(R.id.pd_cell_2, R.id.pd_name_2, R.id.pd_time_2),
            Triple(R.id.pd_cell_3, R.id.pd_name_3, R.id.pd_time_3),
            Triple(R.id.pd_cell_4, R.id.pd_name_4, R.id.pd_time_4),
        )
    }
}
