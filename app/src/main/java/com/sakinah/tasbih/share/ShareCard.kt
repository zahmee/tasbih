package com.sakinah.tasbih.share

import com.sakinah.tasbih.data.DhikrCollection
import com.sakinah.tasbih.data.DhikrEntry
import com.sakinah.tasbih.data.DigitStyle
import com.sakinah.tasbih.data.HisnCatalog
import java.time.DayOfWeek

/**
 * A remembrance made into a picture to send, asked for by the user on December 13, 2026: the
 * day's dates, a dhikr from the book with its source, and the app's name under it, in the
 * app's own manuscript look. Nothing personal goes on it, no counts and no streaks: what is
 * shared is the reminder, not the one who sends it.
 */
data class CardContent(
    /** What the dhikr is, above it: «من أذكار الصباح», or the chapter it comes from. */
    val label: String,
    val text: String,
    val repetitions: Int = 1,
    /** The book's source line, written whole, or empty. */
    val reference: String = "",
    /** A short line under the source, as Friday's sura; empty for none. */
    val note: String = "",
)

/** The day as the card writes it. */
data class CardDates(val weekday: String, val hijri: String, val gregorian: String)

/** In pixels. A status or story fills a phone's screen; a post sits in a chat or a feed. */
enum class CardSize(val width: Int, val height: Int) {
    STORY(1080, 1920),
    POST(1080, 1350),
}

/** Ivory paper by day, the deep green of night after it, and warm sand for the days of the year. */
enum class CardTheme { DAY, NIGHT, SAND }

/**
 * The card's ornament: a frame round the paper and the divider under the date that goes with it.
 * The first five are the app's own, as on its widgets; the khatam stars came with them on
 * December 13, 2026, when the user asked for more ornament on the cards.
 */
enum class CardFrame(@param:androidx.annotation.StringRes val labelRes: Int) {
    MIHRAB(com.sakinah.tasbih.R.string.widget_ornament_pattern),
    MANUSCRIPT(com.sakinah.tasbih.R.string.widget_ornament_crowned),
    STARS(com.sakinah.tasbih.R.string.share_frame_stars),
    ARABESQUE(com.sakinah.tasbih.R.string.widget_ornament_arabesque),
    KUFIC(com.sakinah.tasbih.R.string.widget_ornament_kufic),
    STEPPED(com.sakinah.tasbih.R.string.widget_ornament_stepped),
}

/**
 * The paper under the words: plain, a light gradient in the theme's own colours, or the khatam
 * lattice faint at its edges. Light enough on every theme that the words read the same.
 */
enum class CardBackdrop(@param:androidx.annotation.StringRes val labelRes: Int) {
    GLOW(com.sakinah.tasbih.R.string.share_backdrop_glow),
    DAWN(com.sakinah.tasbih.R.string.share_backdrop_dawn),
    DUSK(com.sakinah.tasbih.R.string.share_backdrop_dusk),
    PATTERN(com.sakinah.tasbih.R.string.share_backdrop_pattern),
    PLAIN(com.sakinah.tasbih.R.string.share_backdrop_plain),
}

/**
 * A short line the sender may put above the dhikr, chosen from a few, so the card stays a
 * reminder and never becomes a greeting the religion does not know.
 */
enum class Dedication(@param:androidx.annotation.StringRes val textRes: Int?) {
    NONE(null),
    REMIND(com.sakinah.tasbih.R.string.share_dedication_remind),
    MORNING(com.sakinah.tasbih.R.string.share_dedication_morning),
    EVENING(com.sakinah.tasbih.R.string.share_dedication_evening),
    PRAY(com.sakinah.tasbih.R.string.share_dedication_pray),
}

data class ShareCardSpec(
    val content: CardContent,
    val dates: CardDates,
    val size: CardSize = CardSize.STORY,
    val theme: CardTheme = CardTheme.DAY,
    val showHijri: Boolean = true,
    val showGregorian: Boolean = true,
    val showReference: Boolean = true,
    /** The sender's line above the dhikr, or empty. */
    val dedication: String = "",
    val frame: CardFrame = CardFrame.MIHRAB,
    val backdrop: CardBackdrop = CardBackdrop.GLOW,
)

/**
 * What the day's card is about when the user shares the day from the home screen: the day's
 * season when there is one, Friday, the morning or the evening, or a merit of remembrance.
 */
enum class CardMoment { SEASON, FRIDAY, MORNING, EVENING, MERIT }

/**
 * Chooses the day's card. The morning and the evening follow the home screen's own rule for
 * its row of adhkar, so the two never disagree; Friday adds its own, about the prayer on the
 * Prophet ﷺ, from the book's chapter on its merit, and a season comes first on its days.
 */
object ShareMoments {
    const val MORNING_ORDER = 27
    const val EVENING_ORDER = 28
    const val SALAWAT_MERIT_ORDER = 108
    const val REPENTANCE_ORDER = 130
    const val REMEMBRANCE_MERIT_ORDER = 131

    /**
     * The merits of remembrance the card offers, all from the book with its sources: the chapter
     * on the merit of glorifying, praising, declaring the oneness and the greatness of Allah, but
     * its two long narrations, and from the chapter on repentance the merit of its words.
     * Chosen on December 13, 2026, for the user to review before release.
     */
    val MERITS: List<Pair<Int, Int>> =
        listOf(0, 1, 2, 3, 4, 5, 6, 7, 10, 11).map { REMEMBRANCE_MERIT_ORDER to it } + (REPENTANCE_ORDER to 2)

    /** The longest dhikr and source the day's card picks by itself; any may still be shared from the reader. */
    internal const val CARD_TEXT_LIMIT = 300
    internal const val CARD_REFERENCE_LIMIT = 160

    /** The morning adhkar from four in the morning until the hour of Asr is over, as on the home screen. */
    fun isMorning(hour: Int): Boolean = hour in 4..15

    fun featuredOrder(hour: Int): Int = if (isMorning(hour)) MORNING_ORDER else EVENING_ORDER

    fun available(day: DayOfWeek, season: Season? = null): List<CardMoment> = listOfNotNull(
        CardMoment.SEASON.takeIf { season != null },
        CardMoment.FRIDAY.takeIf { day == DayOfWeek.FRIDAY },
        CardMoment.MORNING,
        CardMoment.EVENING,
        CardMoment.MERIT,
    )

    fun default(hour: Int, day: DayOfWeek, season: Season? = null): CardMoment = when {
        season != null -> CardMoment.SEASON
        day == DayOfWeek.FRIDAY -> CardMoment.FRIDAY
        isMorning(hour) -> CardMoment.MORNING
        else -> CardMoment.EVENING
    }

    fun defaultTheme(hour: Int): CardTheme = if (isMorning(hour)) CardTheme.DAY else CardTheme.NIGHT

    /** A season's card is sand; any other follows the hour. */
    fun defaultTheme(hour: Int, moment: CardMoment): CardTheme =
        if (moment == CardMoment.SEASON) CardTheme.SAND else defaultTheme(hour)

    /** The book's chapter for a moment of the day, or null for one that draws on several. */
    fun order(moment: CardMoment): Int? = when (moment) {
        CardMoment.MORNING -> MORNING_ORDER
        CardMoment.EVENING -> EVENING_ORDER
        CardMoment.FRIDAY -> SALAWAT_MERIT_ORDER
        CardMoment.SEASON, CardMoment.MERIT -> null
    }

    /** The merits the catalog holds, in their order; a merit is not counted, so none shows its times. */
    fun merits(catalog: HisnCatalog): List<DhikrEntry> = MERITS.mapNotNull { (order, index) ->
        catalog.collections.firstOrNull { it.order == order }?.entries?.getOrNull(index)?.copy(repetitions = 1)
    }

    /** The texts a moment of the day turns through, as [pick] would. */
    fun choices(moment: CardMoment, catalog: HisnCatalog, season: Season?): List<DhikrEntry> = when (moment) {
        CardMoment.SEASON -> season?.let { Seasons.entries(it, catalog) }.orEmpty()
        CardMoment.MERIT -> merits(catalog)
        else -> catalog.collections.firstOrNull { it.order == order(moment) }?.let(::candidates).orEmpty()
    }

    /**
     * The text for [epochDay] among [choices], turning daily as [pick] does. A season opens on its
     * first text, the one that names the day, and turns only when the user asks for another.
     */
    fun pick(moment: CardMoment, choices: List<DhikrEntry>, epochDay: Long, offset: Int): DhikrEntry? {
        if (choices.isEmpty()) return null
        val start = if (moment == CardMoment.SEASON) 0L else epochDay
        return choices[Math.floorMod(start + offset, choices.size.toLong()).toInt()]
    }

    /** The entries short enough to sit well on a card, each with a source of a line or two. */
    fun candidates(collection: DhikrCollection): List<DhikrEntry> =
        collection.entries.filter { it.text.length <= CARD_TEXT_LIMIT && it.reference.length <= CARD_REFERENCE_LIMIT }
            .ifEmpty { collection.entries }

    /**
     * The entry for [epochDay], turning by one each day so a daily sender does not repeat
     * yesterday's, and [offset] more when the user asks for another.
     */
    fun pick(collection: DhikrCollection, epochDay: Long, offset: Int = 0): DhikrEntry? {
        val entries = candidates(collection)
        if (entries.isEmpty()) return null
        return entries[Math.floorMod(epochDay + offset, entries.size.toLong()).toInt()]
    }
}

/**
 * The book's text made ready for a card: Quranic braces become the ornate brackets that a
 * printed mushaf uses, and the blank lines between a dhikr's parts close to one.
 */
fun cardText(text: String): String = text
    .replace('{', '﴿')
    .replace('}', '﴾')
    .replace(Regex("[ \\t]*\\n\\s*\\n[\\s]*"), "\n")
    .trim()

/** The source in the digits the user chose: the book writes its volumes and pages as «1/ 288». */
fun cardReference(reference: String): String {
    val clean = reference.replace(Regex("\\s+"), " ").trim()
    return if (DigitStyle.western) clean else clean.map { c -> if (c in '0'..'9') '٠' + (c - '0') else c }.joinToString("")
}
