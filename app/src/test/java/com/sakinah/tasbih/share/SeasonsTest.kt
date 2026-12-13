package com.sakinah.tasbih.share

import com.sakinah.tasbih.calendar.HijriCalendar
import com.sakinah.tasbih.calendar.HijriDate
import com.sakinah.tasbih.calendar.HijriMonth
import com.sakinah.tasbih.calendar.Occasion
import com.sakinah.tasbih.data.DhikrCollection
import com.sakinah.tasbih.data.DhikrEntry
import com.sakinah.tasbih.data.HisnCatalog
import com.sakinah.tasbih.data.normalizeArabicForSearch
import java.io.File
import java.time.LocalDate
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SeasonsTest {
    /** The book as the app reads it: its chapters in the order they stand in the file, numbered from one. */
    private val catalog: HisnCatalog by lazy {
        val source = File("src/main/assets/hisn_ar.json").readText()
        val book = JSONObject(source)
        val titles = book.keys().asSequence().sortedBy { source.indexOf("\"$it\"") }.toList()
        HisnCatalog(
            "ar",
            titles.mapIndexed { index, title ->
                val adhkar = book.getJSONObject(title).getJSONArray("Adhkar")
                DhikrCollection(
                    "hisn_${index + 1}", index + 1, title, null,
                    List(adhkar.length()) { i ->
                        val item = adhkar.getJSONObject(i)
                        DhikrEntry("hisn_${index + 1}_$i", "hisn_${index + 1}", item.getString("Text").trim(), item.getInt("Count"), item.getString("Reference").trim())
                    },
                )
            },
        )
    }

    private fun day(month: Int, day: Int) = HijriDate(1448, month, day)

    /** The book sets a shadda before its vowel, so words are matched without their marks. */
    private fun String.has(words: String) = normalizeArabicForSearch(this).contains(normalizeArabicForSearch(words))

    @Test
    fun `seasons follow the app's own occasions and the white days, and nothing else`() {
        assertEquals(Season.NEW_YEAR, Seasons.of(day(1, 1)))
        assertNull(Seasons.of(day(1, 2)))
        assertEquals(Season.TASUA, Seasons.of(day(1, 9)))
        assertEquals(Season.ASHURA, Seasons.of(day(1, 10)))
        assertEquals(Season.WHITE_DAYS, Seasons.of(day(1, 13)))
        assertEquals(Season.WHITE_DAYS, Seasons.of(day(7, 15)))
        assertNull(Seasons.of(day(7, 4)))
        assertNull(Seasons.of(day(7, 27)))
        assertNull(Seasons.of(day(8, 15)).takeIf { it != Season.WHITE_DAYS })
        assertEquals(Season.RAMADAN_START, Seasons.of(day(9, 1)))
        // Ramadan is fasted already, so its middle is Ramadan's and not the white days'.
        assertEquals(Season.RAMADAN, Seasons.of(day(9, 14)))
        assertEquals(Season.RAMADAN, Seasons.of(day(9, 20)))
        assertEquals(Season.LAST_TEN, Seasons.of(day(9, 21)))
        assertEquals(Season.LAST_TEN, Seasons.of(day(9, 30)))
        assertEquals(Season.EID_AL_FITR, Seasons.of(day(10, 1)))
        assertEquals(Season.SHAWWAL, Seasons.of(day(10, 2)))
        assertEquals(Season.SHAWWAL, Seasons.of(day(10, 29)))
        assertEquals(Season.FIRST_TEN, Seasons.of(day(12, 1)))
        assertEquals(Season.FIRST_TEN, Seasons.of(day(12, 8)))
        assertEquals(Season.ARAFAH, Seasons.of(day(12, 9)))
        assertEquals(Season.EID_AL_ADHA, Seasons.of(day(12, 10)))
        assertEquals(Season.TASHREEQ, Seasons.of(day(12, 13)))
        // Every occasion the calendar marks has its card on its day.
        Occasion.entries.forEach { assertNotNull(it.name, Seasons.of(day(it.month, it.day))) }
    }

    @Test
    fun `the book's texts for the seasons are the ones meant`() {
        fun chapter(order: Int) = catalog.collections.single { it.order == order }
        fun titled(order: Int, title: String) =
            assertEquals(normalizeArabicForSearch(title), normalizeArabicForSearch(chapter(order).title))
        titled(68, "دُعَاءُ رُؤْيَةِ الهِلَالِ")
        titled(69, "الدُّعَاءُ عِنْدَ إِفْطَارِ الصَّائِمِ")
        titled(76, "مَا يَقُولُ الصَّائِمُ إِذَا سَابَّهُ أَحَدٌ")
        titled(120, "الدُّعَاءُ يَوْمَ عَرَفَةَ")
        titled(128, "مَا يَقُولُ عِنْدَ الذَّبْحِ أَوْ النَّحْرِ")
        for (season in Season.entries) {
            val entries = Seasons.entries(season, catalog)
            assertEquals("$season lost a text", Seasons.texts(season).size, entries.size)
            assertTrue(entries.all { it.reference.isNotBlank() && it.repetitions == 1 })
        }
        assertTrue(Seasons.entries(Season.ARAFAH, catalog)[1].text.has("خَيْرُ الدُّعَاءِ دُعَاءُ يَوْمِ عَرَفَةَ"))
        assertTrue(Seasons.entries(Season.RAMADAN, catalog)[1].text.has("ذَهَبَ الظَّمَأُ"))
    }

    @Test
    fun `written texts fit a card, and a verse sits in its brackets with its place in the mushaf`() {
        val written = Season.entries.flatMap(Seasons::texts).filterIsInstance<SeasonText.Written>().distinct()
        assertTrue(written.size >= 12)
        for (text in written) {
            assertTrue(text.text, text.text.length <= ShareMoments.CARD_TEXT_LIMIT)
            assertTrue(text.reference, text.reference.length <= ShareMoments.CARD_REFERENCE_LIMIT)
            if (text.text.startsWith("{")) {
                assertTrue(text.text.endsWith("}"))
                assertTrue(text.reference, text.reference.matches(Regex("\\[.+: \\d+]")))
            } else {
                assertTrue(text.reference, text.reference.startsWith("رواه"))
            }
        }
    }

    @Test
    fun `merits come from the book's chapters on remembrance and repentance, uncounted`() {
        assertEquals(
            normalizeArabicForSearch("فَضْلُ التَّسْبِيحِ وَالتَّحْمِيدِ، وَالتَّهْلِيلِ، وَالتَّكْبِيرِ"),
            normalizeArabicForSearch(catalog.collections.single { it.order == ShareMoments.REMEMBRANCE_MERIT_ORDER }.title),
        )
        val merits = ShareMoments.merits(catalog)
        assertEquals(ShareMoments.MERITS.size, merits.size)
        assertTrue(merits.all { it.repetitions == 1 })
        assertTrue(merits.first().text.has("سُبْحَانَ اللَّهِ وَبِحَمْدِهِ فِي يَوْمٍ مِائَةَ مَرَّةٍ"))
        assertTrue(merits.last().text.has("فَرَّ مِنَ الزَّحْفِ"))
        // The two long narrations of the chapter are left out.
        assertTrue(merits.none { it.text.length > 300 })
    }

    @Test
    fun `a season opens on the text that names its day, and the rest turn daily`() {
        val choices = Seasons.entries(Season.ARAFAH, catalog)
        assertEquals(choices[0], ShareMoments.pick(CardMoment.SEASON, choices, 20_001, 0))
        assertEquals(choices[0], ShareMoments.pick(CardMoment.SEASON, choices, 20_002, 0))
        assertEquals(choices[1], ShareMoments.pick(CardMoment.SEASON, choices, 20_002, 1))
        val merits = ShareMoments.merits(catalog)
        assertFalse(ShareMoments.pick(CardMoment.MERIT, merits, 20_001, 0) == ShareMoments.pick(CardMoment.MERIT, merits, 20_002, 0))
        assertNull(ShareMoments.pick(CardMoment.MERIT, emptyList(), 20_001, 0))
    }

    @Test
    fun `ramadan's timetable is for the coming ramadan, offered from two months before it`() {
        val calendar = HijriCalendar()
        val today = LocalDate.of(2026, 12, 13)
        val ramadan = Ramadan.next(calendar, today)
        assertEquals(HijriMonth(1448, 9), ramadan)
        val days = Ramadan.days(calendar, ramadan!!)
        assertTrue(days.size in 29..30)
        assertEquals(HijriDate(1448, 9, 1), calendar.fromGregorian(days.first()))
        assertEquals(10, calendar.fromGregorian(days.last().plusDays(1))?.month)
        assertTrue(Ramadan.offered(calendar, today))
        assertFalse(Ramadan.offered(calendar, LocalDate.of(2026, 11, 1)))
        // In Ramadan it is this one; after it, next year's, too far off to offer.
        assertEquals(HijriMonth(1448, 9), Ramadan.next(calendar, days[10]))
        assertTrue(Ramadan.offered(calendar, days[10]))
        val shawwal = days.last().plusDays(5)
        assertEquals(HijriMonth(1449, 9), Ramadan.next(calendar, shawwal))
        assertFalse(Ramadan.offered(calendar, shawwal))
    }
}
