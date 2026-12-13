package com.sakinah.tasbih.share

import android.graphics.Bitmap
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.sakinah.tasbih.R
import com.sakinah.tasbih.calendar.HijriMonth
import com.sakinah.tasbih.prayer.Prayer
import com.sakinah.tasbih.prayer.PrayerSchedule
import com.sakinah.tasbih.ui.calendar.CalendarChoices
import com.sakinah.tasbih.ui.calendar.CalendarText
import com.sakinah.tasbih.ui.prayer.PrayerText
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** The day's times, or Ramadan's whole timetable. */
enum class PrayerShareKind { TODAY, IMSAKIYA }

/**
 * Shares the times of the user's place as a picture, as families and mosques pass them round:
 * today's, or Ramadan's timetable from two months before it until its end. The place's name is
 * on the picture unless the user takes it off.
 */
@Composable
fun PrayerShareSheet(
    schedule: PrayerSchedule,
    calendarText: CalendarText?,
    onDismiss: () -> Unit,
    initial: PrayerShareKind = PrayerShareKind.TODAY,
    /** A Ramadan the user is looking at, instead of the one under way or next. */
    ramadanMonth: HijriMonth? = null,
) {
    val context = LocalContext.current
    val text = remember(context) { PrayerText(context) }
    val renderer = remember { lazy { ShareCardRenderer(context.applicationContext) } }
    val today = remember(schedule) { schedule.today(Instant.now()) }
    val ramadan = remember(calendarText, today, ramadanMonth) { ramadanMonth ?: calendarText?.let { Ramadan.next(it.calendar, today) } }
    val kinds = listOfNotNull(
        PrayerShareKind.TODAY,
        PrayerShareKind.IMSAKIYA.takeIf {
            ramadan != null && (ramadanMonth != null || calendarText?.let { Ramadan.offered(it.calendar, today) } == true)
        },
    )

    var kind by rememberSaveable { mutableStateOf(initial.takeIf { it in kinds } ?: PrayerShareKind.TODAY) }
    var size by rememberSaveable { mutableStateOf(CardSize.STORY) }
    var theme by rememberSaveable { mutableStateOf(CardTheme.DAY) }
    var frame by rememberSaveable { mutableStateOf(ShareStyle.frame(context)) }
    var backdrop by rememberSaveable { mutableStateOf(ShareStyle.backdrop(context)) }
    var showHijri by rememberSaveable { mutableStateOf(true) }
    var showGregorian by rememberSaveable { mutableStateOf(true) }
    var showPlace by rememberSaveable { mutableStateOf(true) }

    val title = stringResource(R.string.share_prayer_card_title)
    val timesSpec = remember(schedule, calendarText, today, size, theme, showHijri, showGregorian, showPlace, frame, backdrop) {
        val day = schedule.day(today)
        TimesCardSpec(
            title = title,
            place = schedule.place.name,
            rows = Prayer.entries.map { TimeRow(text.name(it, day[it]), text.time(day[it]), muted = it == Prayer.SUNRISE) },
            // The times are the daytime's, so the Hijri date is the daytime's too, whatever the hour.
            dates = calendarText?.let { CardSharing.datesOn(it, today) } ?: CardSharing.dates(null, schedule),
            size = size,
            theme = theme,
            showHijri = showHijri,
            showGregorian = showGregorian,
            showPlace = showPlace,
            frame = frame,
            backdrop = backdrop,
        )
    }
    val imsakiyaTitle = ramadan?.let { stringResource(R.string.share_imsakiya_title, calendarText?.number(it.year).orEmpty()) }.orEmpty()
    val columns = listOf(stringResource(R.string.share_imsakiya_day), stringResource(R.string.share_imsakiya_date)) +
        Prayer.entries.map { text.name(it) }
    val note = stringResource(R.string.prayer_month_ramadan_note)
    val imsakiyaSpec = remember(schedule, calendarText, ramadan, theme, showPlace, frame, backdrop) {
        val calendar = calendarText ?: return@remember null
        val month = ramadan ?: return@remember null
        val days = Ramadan.days(calendar.calendar, month).map(schedule::day)
        if (days.isEmpty()) return@remember null
        ImsakiyaSpec(
            title = imsakiyaTitle,
            subtitle = range(calendar, days.first().date, days.last().date),
            place = schedule.place.name,
            note = note,
            columns = columns,
            days = days.mapIndexed { index, day ->
                ImsakiyaDay(
                    day = calendar.number(index + 1),
                    date = "${calendar.number(day.date.dayOfMonth)}/${calendar.number(day.date.monthValue)}",
                    times = Prayer.entries.map { text.clock(day[it]) },
                    friday = day.date.dayOfWeek == DayOfWeek.FRIDAY,
                )
            },
            theme = theme,
            showPlace = showPlace,
            frame = frame,
            backdrop = backdrop,
        )
    }

    var picture by remember { mutableStateOf<Bitmap?>(null) }
    var rendering by remember { mutableStateOf(true) }
    LaunchedEffect(kind, timesSpec, imsakiyaSpec) {
        rendering = true
        picture = withContext(Dispatchers.Default) {
            when (kind) {
                PrayerShareKind.TODAY -> renderer.value.renderTimes(timesSpec)
                PrayerShareKind.IMSAKIYA -> imsakiyaSpec?.let(renderer.value::renderImsakiya)
            }
        }
        rendering = false
    }

    ShareSheetFrame(
        title = stringResource(R.string.share_prayer),
        picture = picture,
        rendering = rendering,
        previewDescription = stringResource(if (kind == PrayerShareKind.TODAY) R.string.share_times_preview else R.string.share_imsakiya_preview),
        onDismiss = onDismiss,
        text = if (kind == PrayerShareKind.TODAY) ({ CardSharing.text(context, timesSpec) }) else null,
        previewHeight = if (kind == PrayerShareKind.IMSAKIYA) 460 else 380,
    ) {
        if (kinds.size > 1) {
            CalendarChoices(
                options = kinds,
                selected = kind,
                label = { stringResource(if (it == PrayerShareKind.TODAY) R.string.share_prayer_today else R.string.share_prayer_imsakiya) },
                onSelect = { kind = it },
                modifier = Modifier.testTag("share_prayer_kinds"),
            )
        }
        if (kind == PrayerShareKind.TODAY) {
            OptionLabel(stringResource(R.string.share_size))
            CalendarChoices(
                options = CardSize.entries,
                selected = size,
                label = { stringResource(if (it == CardSize.STORY) R.string.share_size_story else R.string.share_size_post) },
                onSelect = { size = it },
                modifier = Modifier.testTag("share_sizes"),
            )
        }
        OptionLabel(stringResource(R.string.share_theme))
        ThemeChoices(theme) { theme = it }
        PaperChoices(
            theme = theme,
            backdrop = backdrop,
            frame = frame,
            onBackdrop = { backdrop = it; ShareStyle.save(context, it) },
            onFrame = { frame = it; ShareStyle.save(context, it) },
        )
        OptionLabel(stringResource(R.string.share_on_card))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            if (kind == PrayerShareKind.TODAY) {
                OptionChip(stringResource(R.string.share_show_hijri), showHijri, "share_show_hijri") { showHijri = it }
                OptionChip(stringResource(R.string.share_show_gregorian), showGregorian, "share_show_gregorian") { showGregorian = it }
            }
            OptionChip(stringResource(R.string.share_show_place), showPlace, "share_show_place") { showPlace = it }
        }
    }
}

/** «١٨ فبراير – ١٩ مارس ٢٠٢٧», with the year written once when both days share it. */
private fun range(text: CalendarText, from: LocalDate, to: LocalDate): String {
    fun day(date: LocalDate, withYear: Boolean) =
        "${text.number(date.dayOfMonth)} ${text.gregorianMonthName(date.monthValue)}" + if (withYear) " ${text.number(date.year)}" else ""
    return "${day(from, from.year != to.year)} – ${day(to, true)}"
}
