package com.sakinah.tasbih.share

import com.sakinah.tasbih.calendar.HijriCalendar
import com.sakinah.tasbih.calendar.HijriDate
import com.sakinah.tasbih.calendar.HijriMonth
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/** One line of the day's times: the prayer's name and its time, sunrise set apart as not a prayer. */
data class TimeRow(val name: String, val time: String, val muted: Boolean = false)

/**
 * The day's prayer times as a picture, as families and mosques send them to their groups. The
 * place's name is the user's to leave off.
 */
data class TimesCardSpec(
    val title: String,
    val place: String,
    val rows: List<TimeRow>,
    val dates: CardDates,
    val size: CardSize = CardSize.STORY,
    val theme: CardTheme = CardTheme.DAY,
    val showHijri: Boolean = true,
    val showGregorian: Boolean = true,
    val showPlace: Boolean = true,
    val frame: CardFrame = CardFrame.MIHRAB,
    val backdrop: CardBackdrop = CardBackdrop.GLOW,
)

/** A day of Ramadan in the timetable: its day of the month, its Gregorian date and its six times. */
data class ImsakiyaDay(val day: String, val date: String, val times: List<String>, val friday: Boolean = false)

/** Ramadan's timetable for the user's place, on one tall picture. */
data class ImsakiyaSpec(
    val title: String,
    val subtitle: String,
    val place: String,
    val note: String,
    /** The columns' names, from the right: the day, the date, then the six times. */
    val columns: List<String>,
    val days: List<ImsakiyaDay>,
    val theme: CardTheme = CardTheme.DAY,
    val showPlace: Boolean = true,
    val frame: CardFrame = CardFrame.MIHRAB,
    val backdrop: CardBackdrop = CardBackdrop.GLOW,
)

object Ramadan {
    const val MONTH = 9

    /** How long before Ramadan its timetable is offered: about two months, from Rajab on. */
    const val OFFERED_DAYS_BEFORE = 60L

    /** The Ramadan under way, or the next one. */
    fun next(calendar: HijriCalendar, today: LocalDate): HijriMonth? {
        val hijri: HijriDate = calendar.fromGregorian(today) ?: return null
        return HijriMonth(if (hijri.month <= MONTH) hijri.year else hijri.year + 1, MONTH)
    }

    /** Ramadan's days, from its first to its last, with the user's corrections of its start and end. */
    fun days(calendar: HijriCalendar, month: HijriMonth): List<LocalDate> {
        val first = calendar.toGregorian(HijriDate(month.year, month.month, 1)) ?: return emptyList()
        val length = calendar.lengthOf(month) ?: return emptyList()
        return (0 until length).map { first.plusDays(it.toLong()) }
    }

    /** Whether the timetable is worth offering [today]: in Ramadan, or within two months of it. */
    fun offered(calendar: HijriCalendar, today: LocalDate): Boolean {
        val month = next(calendar, today) ?: return false
        val first = calendar.toGregorian(HijriDate(month.year, month.month, 1)) ?: return false
        return ChronoUnit.DAYS.between(today, first) <= OFFERED_DAYS_BEFORE
    }
}
