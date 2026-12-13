package com.sakinah.tasbih.share

import com.sakinah.tasbih.data.DhikrCollection
import com.sakinah.tasbih.data.DhikrEntry
import com.sakinah.tasbih.data.DigitStyle
import com.sakinah.tasbih.data.normalizeArabicForSearch
import com.sakinah.tasbih.data.timesQuantity
import java.io.File
import java.time.DayOfWeek
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ShareMomentsTest {
    @After
    fun digitsBack() = DigitStyle.use(false)

    @Test
    fun `morning runs from four until the hour of Asr is over, as on the home screen`() {
        assertFalse(ShareMoments.isMorning(3))
        assertTrue(ShareMoments.isMorning(4))
        assertTrue(ShareMoments.isMorning(15))
        assertFalse(ShareMoments.isMorning(16))
        assertEquals(ShareMoments.MORNING_ORDER, ShareMoments.featuredOrder(9))
        assertEquals(ShareMoments.EVENING_ORDER, ShareMoments.featuredOrder(21))
        assertEquals(CardTheme.DAY, ShareMoments.defaultTheme(9))
        assertEquals(CardTheme.NIGHT, ShareMoments.defaultTheme(21))
    }

    @Test
    fun `friday leads with its own card, and a season before it`() {
        assertEquals(CardMoment.FRIDAY, ShareMoments.default(9, DayOfWeek.FRIDAY))
        assertEquals(CardMoment.MORNING, ShareMoments.default(9, DayOfWeek.THURSDAY))
        assertEquals(CardMoment.EVENING, ShareMoments.default(20, DayOfWeek.THURSDAY))
        assertEquals(CardMoment.FRIDAY, ShareMoments.available(DayOfWeek.FRIDAY).first())
        assertEquals(
            listOf(CardMoment.MORNING, CardMoment.EVENING, CardMoment.MERIT),
            ShareMoments.available(DayOfWeek.SATURDAY),
        )
        // Arafah on a Friday: the day's season first, then Friday's own card.
        assertEquals(
            listOf(CardMoment.SEASON, CardMoment.FRIDAY, CardMoment.MORNING, CardMoment.EVENING, CardMoment.MERIT),
            ShareMoments.available(DayOfWeek.FRIDAY, Season.ARAFAH),
        )
        assertEquals(CardMoment.SEASON, ShareMoments.default(9, DayOfWeek.FRIDAY, Season.ARAFAH))
        assertEquals(CardTheme.SAND, ShareMoments.defaultTheme(9, CardMoment.SEASON))
        assertEquals(CardTheme.NIGHT, ShareMoments.defaultTheme(21, CardMoment.MERIT))
    }

    @Test
    fun `the day's entry turns each day and with each request for another`() {
        val collection = collection(List(4) { entry(it, "ذكر $it") })
        val today = ShareMoments.pick(collection, 20_000)
        assertNotEquals(today, ShareMoments.pick(collection, 20_001))
        assertEquals(today, ShareMoments.pick(collection, 20_004))
        assertEquals(ShareMoments.pick(collection, 20_001), ShareMoments.pick(collection, 20_000, offset = 1))
        assertEquals(ShareMoments.pick(collection, 20_003), ShareMoments.pick(collection, 20_000, offset = -1))
    }

    @Test
    fun `long entries and long sources are left to the reader`() {
        val short = entry(0, "سبحان الله")
        val long = entry(1, "ا".repeat(ShareMoments.CARD_TEXT_LIMIT + 1))
        val longSource = entry(2, "الحمد لله", "م".repeat(ShareMoments.CARD_REFERENCE_LIMIT + 1))
        assertEquals(listOf(short), ShareMoments.candidates(collection(listOf(short, long, longSource))))
        // A chapter of long entries only still has something to offer.
        assertEquals(listOf(long), ShareMoments.candidates(collection(listOf(long))))
    }

    @Test
    fun `the book's chapters behind the cards are where the cards expect them`() {
        val source = File("src/main/assets/hisn_ar.json").readText()
        val book = JSONObject(source)
        fun orderOf(title: String): Int = Regex("\"Audio\"").findAll(source.substring(0, source.indexOf("\"$title\""))).count() + 1
        val chapters = mapOf(
            "أَذْكَارُ الصَّبَاحِ" to ShareMoments.MORNING_ORDER,
            "أَذْكَارُ المَسَاءِ" to ShareMoments.EVENING_ORDER,
            "فَضْلُ الصَّلَاةِ عَلَى النَّبِيِّ صَلَّى اللَّهُ عَلَيْهِ وَسَلَّمَ" to ShareMoments.SALAWAT_MERIT_ORDER,
        )
        for ((written, order) in chapters) {
            // The book sets a shadda before its vowel, so titles are matched without their marks.
            val title = book.keys().asSequence().single { normalizeArabicForSearch(it) == normalizeArabicForSearch(written) }
            assertEquals(written, order, orderOf(title))
            val adhkar = book.getJSONObject(title).getJSONArray("Adhkar")
            val entries = List(adhkar.length()) { i ->
                val item = adhkar.getJSONObject(i)
                entry(i, item.getString("Text").trim(), item.getString("Reference").trim())
            }
            val candidates = ShareMoments.candidates(collection(entries))
            assertTrue("$title has ${candidates.size}", candidates.size >= 5)
            assertTrue(candidates.all { it.text.length <= ShareMoments.CARD_TEXT_LIMIT })
        }
    }

    @Test
    fun `quranic braces become ornate brackets and blank lines close up`() {
        assertEquals("﴿قُلْ هُوَ اللَّهُ أَحَدٌ﴾\nبِسْمِ اللَّهِ", cardText("{قُلْ هُوَ اللَّهُ أَحَدٌ}\n\n  بِسْمِ اللَّهِ \n"))
    }

    @Test
    fun `sources follow the chosen digits`() {
        DigitStyle.use(false)
        assertEquals("مسلم ٤/ ٢٠٨٨", cardReference("مسلم 4/ 2088 "))
        DigitStyle.use(true)
        assertEquals("مسلم 4/ 2088", cardReference("مسلم  4/ 2088"))
    }

    @Test
    fun `times are counted as arabic counts them`() {
        DigitStyle.use(false)
        assertEquals("مرتين", timesQuantity(2))
        assertEquals("٣ مرات", timesQuantity(3))
        assertEquals("١٠ مرات", timesQuantity(10))
        assertEquals("١١ مرة", timesQuantity(11))
        assertEquals("٣٣ مرة", timesQuantity(33))
        assertEquals("١٠٠ مرة", timesQuantity(100))
        assertEquals("١٠٣ مرات", timesQuantity(103))
    }

    private fun entry(index: Int, text: String, reference: String = "مسلم") =
        DhikrEntry("e$index", "c", text, 1, reference)

    private fun collection(entries: List<DhikrEntry>) = DhikrCollection("c", 1, "باب", null, entries)
}
