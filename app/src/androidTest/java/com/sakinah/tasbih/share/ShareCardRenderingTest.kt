package com.sakinah.tasbih.share

import android.graphics.Bitmap
import android.graphics.Color
import android.util.Log
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.sakinah.tasbih.data.HisnCatalog
import com.sakinah.tasbih.data.HisnContentRepository
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/** Cards drawn on Android itself, with the bundled fonts, without opening the app or touching its data. */
@RunWith(AndroidJUnit4::class)
class ShareCardRenderingTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val renderer = ShareCardRenderer(context)
    private val catalog: HisnCatalog = HisnContentRepository(context).load()
    private val dates = CardDates("الجمعة", "٩ رجب ١٤٤٨ هـ", "١٨ ديسمبر ٢٠٢٦ م")

    private fun spec(text: String, reference: String, repetitions: Int = 1, size: CardSize = CardSize.STORY, theme: CardTheme = CardTheme.DAY) =
        ShareCardSpec(CardContent("من أذكار الصباح", cardText(text), repetitions, cardReference(reference)), dates, size, theme)

    @Test
    fun everyDhikrTheDayCardPicksFitsAStatusWithItsSource() {
        for (order in listOf(ShareMoments.MORNING_ORDER, ShareMoments.EVENING_ORDER, ShareMoments.SALAWAT_MERIT_ORDER)) {
            val collection = catalog.collections.single { it.order == order }
            val candidates = ShareMoments.candidates(collection)
            var posts = 0
            for (entry in candidates) {
                assertTrue("${entry.id} does not fit a status", renderer.fits(spec(entry.text, entry.reference, entry.repetitions)))
                if (renderer.fits(spec(entry.text, entry.reference, entry.repetitions, CardSize.POST))) posts++
            }
            Log.i("ShareCardRenderingTest", "order $order: ${candidates.size} candidates, $posts fit a post")
            // Most of the day's cards may be sent as a post too; the rest take the status shape.
            assertTrue("order $order: only $posts of ${candidates.size} fit a post", posts * 4 >= candidates.size * 3)
        }
    }

    @Test
    fun everySeasonTextAndMeritFitsAStatusAndMostFitAPost() {
        val texts = Season.entries.flatMap { season -> Seasons.entries(season, catalog).map { season.name to it } } +
            ShareMoments.merits(catalog).map { "MERIT" to it }
        val tooTallForAPost = mutableListOf<String>()
        for ((name, entry) in texts) {
            val card = spec(entry.text, entry.reference, theme = CardTheme.SAND).copy(dedication = "أحببت أن أذكّرك")
            assertTrue("$name ${entry.id} does not fit a status", renderer.fits(card))
            if (!renderer.fits(card.copy(size = CardSize.POST))) tooTallForAPost += "$name ${entry.id}"
        }
        // The sheet gives these the status's shape; with a line of dedication, a few long merits need it.
        Log.i("ShareCardRenderingTest", "too tall for a post with a dedication: $tooTallForAPost")
        assertTrue("$tooTallForAPost", tooTallForAPost.size * 5 <= texts.size)
        assertTrue(tooTallForAPost.none { it.startsWith("MERIT").not() })
    }

    @Test
    fun aDhikrTooLongForACardIsNeverCut() {
        val entries = catalog.collections.flatMap { it.entries }
        assertEquals(302, entries.size)
        val tooLong = entries.filterNot { renderer.fits(spec(it.text, it.reference, it.repetitions)) }
        Log.i("ShareCardRenderingTest", "too long for a card: ${tooLong.map { "${it.id}:${it.text.length}" }}")
        // The book's longest entry runs to some 1,900 letters, and is offered as text.
        val longest = entries.maxBy { it.text.length }
        assertTrue(longest in tooLong)
        assertNull(renderer.render(spec(longest.text, longest.reference)))
        // Nearly the whole book can still be sent as a card.
        assertTrue("${tooLong.size} entries do not fit", tooLong.size * 20 <= entries.size)
    }

    @Test
    fun cardsAreTheirFixedSizeAndPaintTheirPaperAndFooter() {
        val entry = catalog.collections.single { it.order == ShareMoments.MORNING_ORDER }.entries[3]
        for (size in CardSize.entries) for (theme in CardTheme.entries) {
            val image = requireNotNull(renderer.render(spec(entry.text, entry.reference, size = size, theme = theme)))
            assertEquals(size.width, image.width)
            assertEquals(size.height, image.height)
            // Opaque paper to the edge, so a chat's own background never shows through.
            val corner = image.getPixel(3, image.height / 2)
            assertEquals(255, Color.alpha(corner))
            // Ink somewhere in the footer's band: the wordmark is drawn.
            val footerTop = (image.height * (if (size == CardSize.STORY) 0.84f else 0.86f)).toInt()
            var inked = 0
            for (y in footerTop until image.height - 4 step 2) for (x in image.width / 4 until image.width * 3 / 4 step 2) {
                if (image.getPixel(x, y) != corner) inked++
            }
            assertTrue("$size $theme has no footer", inked > 50)
            image.recycle()
        }
    }

    @Test
    fun renderCardsForReview() {
        val folder = File(context.getExternalFilesDir(null), "share-evidence").apply { mkdirs() }
        fun save(name: String, card: ShareCardSpec) {
            val image = renderer.render(card) ?: error("$name did not fit")
            File(folder, "$name.png").outputStream().use { image.compress(Bitmap.CompressFormat.PNG, 100, it) }
            image.recycle()
        }
        val morning = catalog.collections.single { it.order == ShareMoments.MORNING_ORDER }
        val evening = catalog.collections.single { it.order == ShareMoments.EVENING_ORDER }
        val salawat = catalog.collections.single { it.order == ShareMoments.SALAWAT_MERIT_ORDER }
        val fridayEntry = salawat.entries.first()
        val friday = ShareCardSpec(
            CardContent(
                context.getString(com.sakinah.tasbih.R.string.share_label_friday), cardText(fridayEntry.text), 1,
                cardReference(fridayEntry.reference), context.getString(com.sakinah.tasbih.R.string.share_friday_note),
            ),
            dates,
        )
        save("friday-story-day", friday)
        save("friday-post-night", friday.copy(size = CardSize.POST, theme = CardTheme.NIGHT))
        val kursi = morning.entries[1]
        save("kursi-story-night", spec(kursi.text, kursi.reference, theme = CardTheme.NIGHT))
        val quls = morning.entries[2]
        save("quls-story-day", spec(quls.text, quls.reference, quls.repetitions))
        val shortEvening = ShareMoments.candidates(evening).minBy { it.text.length }
        save("evening-short-post-night", spec(shortEvening.text, shortEvening.reference, shortEvening.repetitions, CardSize.POST, CardTheme.NIGHT))
        save("no-dates-no-source", spec(morning.entries[3].text, morning.entries[3].reference).copy(showHijri = false, showGregorian = false, showReference = false))

        fun season(season: Season, index: Int, size: CardSize = CardSize.STORY, theme: CardTheme = CardTheme.SAND, dedication: String = "") {
            val entry = Seasons.entries(season, catalog)[index]
            val card = ShareCardSpec(
                CardContent(context.getString(season.labelRes), cardText(entry.text), 1, cardReference(entry.reference)),
                CardDates("الثلاثاء", "٩ ذو الحجة ١٤٤٨ هـ", "١٥ مايو ٢٠٢٧ م"), size, theme, dedication = dedication,
            )
            save("season-${season.name.lowercase()}-$index-${size.name.lowercase()}-${theme.name.lowercase()}", card)
        }
        season(Season.ARAFAH, 0)
        season(Season.ARAFAH, 1, CardSize.POST)
        season(Season.EID_AL_FITR, 0, CardSize.POST)
        season(Season.LAST_TEN, 1, theme = CardTheme.NIGHT, dedication = "لا تنسونا من صالح دعائكم")
        val merit = ShareMoments.merits(catalog)[2]
        save(
            "merit-post-day-dedication",
            ShareCardSpec(CardContent("من فضائل الذكر", cardText(merit.text), 1, cardReference(merit.reference)), dates, CardSize.POST, dedication = "صباحكم ذكر"),
        )

        val rows = listOf(
            TimeRow("الفجر", "٥:٠٥ ص"), TimeRow("الشروق", "٦:٢٨ ص", muted = true), TimeRow("الجمعة", "١١:٤٧ ص"),
            TimeRow("العصر", "٢:٤٦ م"), TimeRow("المغرب", "٥:٠٦ م"), TimeRow("العشاء", "٦:٣٦ م"),
        )
        for ((size, theme) in listOf(CardSize.STORY to CardTheme.DAY, CardSize.POST to CardTheme.NIGHT, CardSize.POST to CardTheme.SAND)) {
            val times = renderer.renderTimes(TimesCardSpec("مواقيت الصلاة", "مكة المكرمة", rows, dates, size, theme))
            assertEquals(size.height, times.height)
            File(folder, "times-${size.name.lowercase()}-${theme.name.lowercase()}.png").outputStream().use { times.compress(Bitmap.CompressFormat.PNG, 100, it) }
            times.recycle()
        }

        val digits = { n: Int -> n.toString().map { '٠' + (it - '0') }.joinToString("") }
        val ramadan = List(30) { i ->
            val date = java.time.LocalDate.of(2027, 2, 8).plusDays(i.toLong())
            ImsakiyaDay(
                digits(i + 1), "${digits(date.dayOfMonth)}/${digits(date.monthValue)}",
                listOf("٥:١٨", "٦:٣٧", "١٢:٢٩", "٣:٤٢", "٦:١٩", "٨:١٩"),
                friday = date.dayOfWeek == java.time.DayOfWeek.FRIDAY,
            )
        }
        for (theme in CardTheme.entries) {
            val table = renderer.renderImsakiya(
                ImsakiyaSpec(
                    "إمساكية رمضان ١٤٤٨ هـ", "٨ فبراير – ٩ مارس ٢٠٢٧", "مكة المكرمة",
                    "يبدأ الصيام بأذان الفجر، ويحين الإفطار بأذان المغرب.",
                    listOf("رمضان", "التاريخ", "الفجر", "الشروق", "الظهر", "العصر", "المغرب", "العشاء"),
                    ramadan, theme,
                ),
            )
            File(folder, "imsakiya-${theme.name.lowercase()}.png").outputStream().use { table.compress(Bitmap.CompressFormat.PNG, 100, it) }
            table.recycle()
        }
    }

    /**
     * Every frame and every paper, in every theme, for review; and a frame never changes how the
     * words are set, so a dhikr that fits one fits them all.
     */
    @Test
    fun renderOrnamentsForReview() {
        val folder = File(context.getExternalFilesDir(null), "ornament-evidence").apply { mkdirs() }
        fun save(name: String, image: Bitmap) {
            File(folder, "$name.png").outputStream().use { image.compress(Bitmap.CompressFormat.PNG, 100, it) }
            image.recycle()
        }
        val salawat = catalog.collections.single { it.order == ShareMoments.SALAWAT_MERIT_ORDER }
        val entry = salawat.entries.first()
        val card = ShareCardSpec(
            CardContent(context.getString(com.sakinah.tasbih.R.string.share_label_friday), cardText(entry.text), 1, cardReference(entry.reference)),
            dates,
        )
        for (frame in CardFrame.entries) {
            for (size in CardSize.entries) {
                assertEquals("$frame changed the fit", renderer.fits(card.copy(size = size)), renderer.fits(card.copy(size = size, frame = frame)))
            }
            save("frame-${frame.name.lowercase()}-story-day", renderer.render(card.copy(frame = frame))!!)
            save("frame-${frame.name.lowercase()}-post-night", renderer.render(card.copy(frame = frame, size = CardSize.POST, theme = CardTheme.NIGHT))!!)
        }
        for (theme in CardTheme.entries) for (backdrop in CardBackdrop.entries) {
            save("backdrop-${backdrop.name.lowercase()}-${theme.name.lowercase()}", renderer.render(card.copy(size = CardSize.POST, theme = theme, backdrop = backdrop))!!)
        }
        // The sheet's thumbnails, in a strip: the papers, then the frames on the glowing paper.
        for (theme in CardTheme.entries) {
            val pictures = CardBackdrop.entries.map { CardPaper.swatch(theme, it, 168, 210) } +
                CardFrame.entries.map { CardPaper.frameSwatch(theme, CardBackdrop.GLOW, it, 168, 210) }
            val strip = Bitmap.createBitmap(pictures.size * 180, 210, Bitmap.Config.ARGB_8888)
            val canvas = android.graphics.Canvas(strip)
            canvas.drawColor(Color.GRAY)
            pictures.forEachIndexed { i, picture -> canvas.drawBitmap(picture, i * 180f, 0f, null); picture.recycle() }
            save("swatches-${theme.name.lowercase()}", strip)
        }
        val rows = listOf(
            TimeRow("الفجر", "٥:٠٥ ص"), TimeRow("الشروق", "٦:٢٨ ص", muted = true), TimeRow("الجمعة", "١١:٤٧ ص"),
            TimeRow("العصر", "٢:٤٦ م"), TimeRow("المغرب", "٥:٠٦ م"), TimeRow("العشاء", "٦:٣٦ م"),
        )
        save("times-post-sand-stars-pattern", renderer.renderTimes(TimesCardSpec("مواقيت الصلاة", "مكة المكرمة", rows, dates, CardSize.POST, CardTheme.SAND, frame = CardFrame.STARS, backdrop = CardBackdrop.PATTERN)))
        save("times-story-night-manuscript-dawn", renderer.renderTimes(TimesCardSpec("مواقيت الصلاة", "مكة المكرمة", rows, dates, CardSize.STORY, CardTheme.NIGHT, frame = CardFrame.MANUSCRIPT, backdrop = CardBackdrop.DAWN)))
        val digits = { n: Int -> n.toString().map { '٠' + (it - '0') }.joinToString("") }
        val ramadan = List(30) { i ->
            val date = java.time.LocalDate.of(2027, 2, 8).plusDays(i.toLong())
            ImsakiyaDay(digits(i + 1), "${digits(date.dayOfMonth)}/${digits(date.monthValue)}", listOf("٥:١٨", "٦:٣٧", "١٢:٢٩", "٣:٤٢", "٦:١٩", "٨:١٩"), date.dayOfWeek == java.time.DayOfWeek.FRIDAY)
        }
        for ((frame, backdrop) in listOf(CardFrame.KUFIC to CardBackdrop.DAWN, CardFrame.STARS to CardBackdrop.GLOW, CardFrame.ARABESQUE to CardBackdrop.PATTERN)) {
            val table = renderer.renderImsakiya(
                ImsakiyaSpec(
                    "إمساكية رمضان ١٤٤٨ هـ", "٨ فبراير – ٩ مارس ٢٠٢٧", "مكة المكرمة", "يبدأ الصيام بأذان الفجر، ويحين الإفطار بأذان المغرب.",
                    listOf("رمضان", "التاريخ", "الفجر", "الشروق", "الظهر", "العصر", "المغرب", "العشاء"), ramadan,
                    if (frame == CardFrame.STARS) CardTheme.NIGHT else CardTheme.DAY, frame = frame, backdrop = backdrop,
                ),
            )
            save("imsakiya-${frame.name.lowercase()}-${backdrop.name.lowercase()}", table)
        }
    }
}
