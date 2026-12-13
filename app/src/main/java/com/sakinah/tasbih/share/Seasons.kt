package com.sakinah.tasbih.share

import androidx.annotation.StringRes
import com.sakinah.tasbih.R
import com.sakinah.tasbih.calendar.HijriDate
import com.sakinah.tasbih.calendar.Occasions
import com.sakinah.tasbih.data.DhikrEntry
import com.sakinah.tasbih.data.HisnCatalog

/**
 * Every written text below was checked word for word on December 13, 2026, against the printed
 * editions of its collection (Muslim and Ibn Majah edited by Abd al-Baqi, al-Bukhari in the
 * Sultaniyya print, al-Tirmidhi edited by Shakir), with al-Albani's gradings as those editions
 * print them, and the verses against the mushaf's simple script.
 *
 * The days the card speaks of by themselves, from the app's own list of occasions and the
 * white days it marks: nothing that list leaves out comes back here. A season gives the card
 * its title and a few sourced texts, from the book where the book has one for the day, and
 * otherwise a hadith or a verse written out with its source.
 */
enum class Season(@param:StringRes val labelRes: Int) {
    NEW_YEAR(R.string.cal_occasion_new_year),
    TASUA(R.string.cal_occasion_tasua),
    ASHURA(R.string.cal_occasion_ashura),
    RAMADAN_START(R.string.cal_occasion_ramadan),
    RAMADAN(R.string.share_season_ramadan),
    LAST_TEN(R.string.cal_occasion_last_ten_nights),
    EID_AL_FITR(R.string.cal_occasion_eid_al_fitr),
    SHAWWAL(R.string.cal_occasion_six_of_shawwal),
    FIRST_TEN(R.string.cal_occasion_first_ten_dhul_hijjah),
    ARAFAH(R.string.cal_occasion_arafah),
    EID_AL_ADHA(R.string.cal_occasion_eid_al_adha),
    TASHREEQ(R.string.cal_occasion_tashreeq),
    WHITE_DAYS(R.string.share_season_white_days),
}

/** A text a season's card may carry. */
sealed interface SeasonText {
    /** Written out here, with its source. Quranic words sit in braces, as the book writes them. */
    data class Written(val text: String, val reference: String) : SeasonText

    /** An entry of the book, by its chapter's place and the entry's place in it, both from one. */
    data class Book(val order: Int, val index: Int) : SeasonText
}

object Seasons {
    /** The season [date] falls in, or null for an ordinary day. */
    fun of(date: HijriDate): Season? = when (date.month) {
        1 -> when (date.day) {
            1 -> Season.NEW_YEAR
            9 -> Season.TASUA
            10 -> Season.ASHURA
            else -> null
        }
        9 -> when {
            date.day == 1 -> Season.RAMADAN_START
            date.day < 21 -> Season.RAMADAN
            else -> Season.LAST_TEN
        }
        // The six may be fasted on any day of Shawwal after the Eid.
        10 -> if (date.day == 1) Season.EID_AL_FITR else Season.SHAWWAL
        12 -> when (date.day) {
            in 1..8 -> Season.FIRST_TEN
            9 -> Season.ARAFAH
            10 -> Season.EID_AL_ADHA
            in 11..13 -> Season.TASHREEQ
            else -> null
        }
        else -> null
    } ?: Season.WHITE_DAYS.takeIf { Occasions.isWhiteDay(date) }

    /** The texts of [season], the first being the one the card opens with. */
    fun texts(season: Season): List<SeasonText> = when (season) {
        Season.NEW_YEAR -> listOf(MUHARRAM, HILAL)
        Season.TASUA -> listOf(TASUA_FAST, ASHURA_FAST)
        Season.ASHURA -> listOf(ASHURA_FAST)
        Season.RAMADAN_START -> listOf(HILAL, RAMADAN_FAST)
        Season.RAMADAN -> listOf(RAMADAN_FAST, IFTAR, FASTING_REPLY)
        Season.LAST_TEN -> listOf(QADR_NIGHT, QADR_DUA, IFTAR)
        Season.EID_AL_FITR -> listOf(EID_AL_FITR_VERSE)
        Season.SHAWWAL -> listOf(SIX_OF_SHAWWAL)
        Season.FIRST_TEN -> listOf(TEN_DAYS)
        Season.ARAFAH -> listOf(ARAFAH_FAST, ARAFAH_DUA)
        Season.EID_AL_ADHA -> listOf(EID_AL_ADHA_VERSE, SACRIFICE)
        Season.TASHREEQ -> listOf(TASHREEQ_DAYS, TASHREEQ_VERSE)
        Season.WHITE_DAYS -> listOf(WHITE_DAYS_FAST)
    }

    /**
     * The texts of [season] as entries ready for a card. A book entry the catalog does not hold
     * is left out rather than guessed at; repetitions are not shown, as the texts are not counted.
     */
    fun entries(season: Season, catalog: HisnCatalog): List<DhikrEntry> = texts(season).mapIndexedNotNull { index, text ->
        when (text) {
            is SeasonText.Written -> DhikrEntry("season_${season.name.lowercase()}_$index", "", text.text, 1, text.reference)
            is SeasonText.Book -> catalog.collections.firstOrNull { it.order == text.order }
                ?.entries?.getOrNull(text.index)?.copy(repetitions = 1)
        }
    }

    private const val PROPHET = "قَالَ رَسُولُ اللَّهِ صَلَّى اللَّهُ عَلَيْهِ وَسَلَّمَ: "

    // From the book: the new moon, breaking the fast, the fasting man's answer, Arafah, the sacrifice.
    private val HILAL = SeasonText.Book(68, 0)
    private val IFTAR = SeasonText.Book(69, 0)
    private val FASTING_REPLY = SeasonText.Book(76, 0)
    private val ARAFAH_DUA = SeasonText.Book(120, 0)
    private val SACRIFICE = SeasonText.Book(128, 0)

    private val MUHARRAM = SeasonText.Written(
        PROPHET + "(أَفْضَلُ الصِّيَامِ بَعْدَ رَمَضَانَ شَهْرُ اللَّهِ الْمُحَرَّمُ)",
        "رواه مسلم (1163)",
    )
    private val TASUA_FAST = SeasonText.Written(
        PROPHET + "(لَئِنْ بَقِيتُ إِلَى قَابِلٍ، لَأَصُومَنَّ التَّاسِعَ)",
        "رواه مسلم (1134)",
    )
    private val ASHURA_FAST = SeasonText.Written(
        PROPHET + "(صِيَامُ يَوْمِ عَاشُورَاءَ، أَحْتَسِبُ عَلَى اللَّهِ أَنْ يُكَفِّرَ السَّنَةَ الَّتِي قَبْلَهُ)",
        "رواه مسلم (1162)",
    )
    private val RAMADAN_FAST = SeasonText.Written(
        PROPHET + "(مَنْ صَامَ رَمَضَانَ إِيمَانًا وَاحْتِسَابًا، غُفِرَ لَهُ مَا تَقَدَّمَ مِنْ ذَنْبِهِ)",
        "رواه البخاري (38) ومسلم (760)",
    )
    private val QADR_NIGHT = SeasonText.Written(
        PROPHET + "(مَنْ قَامَ لَيْلَةَ الْقَدْرِ إِيمَانًا وَاحْتِسَابًا، غُفِرَ لَهُ مَا تَقَدَّمَ مِنْ ذَنْبِهِ)",
        "رواه البخاري (1901) ومسلم (760)",
    )
    private val QADR_DUA = SeasonText.Written(
        "اللَّهُمَّ إِنَّكَ عَفُوٌّ تُحِبُّ الْعَفْوَ فَاعْفُ عَنِّي",
        "رواه الترمذي (3513) وابن ماجه (3850)، وصححه الألباني",
    )
    private val EID_AL_FITR_VERSE = SeasonText.Written(
        "{وَلِتُكْمِلُوا الْعِدَّةَ وَلِتُكَبِّرُوا اللَّهَ عَلَىٰ مَا هَدَاكُمْ وَلَعَلَّكُمْ تَشْكُرُونَ}",
        "[البقرة: 185]",
    )
    private val SIX_OF_SHAWWAL = SeasonText.Written(
        PROPHET + "(مَنْ صَامَ رَمَضَانَ، ثُمَّ أَتْبَعَهُ سِتًّا مِنْ شَوَّالٍ، كَانَ كَصِيَامِ الدَّهْرِ)",
        "رواه مسلم (1164)",
    )
    private val TEN_DAYS = SeasonText.Written(
        PROPHET + "(مَا مِنْ أَيَّامٍ الْعَمَلُ الصَّالِحُ فِيهِنَّ أَحَبُّ إِلَى اللَّهِ مِنْ هَذِهِ الْأَيَّامِ الْعَشْرِ)",
        "رواه الترمذي (757)، وصححه الألباني",
    )
    private val ARAFAH_FAST = SeasonText.Written(
        PROPHET + "(صِيَامُ يَوْمِ عَرَفَةَ، أَحْتَسِبُ عَلَى اللَّهِ أَنْ يُكَفِّرَ السَّنَةَ الَّتِي قَبْلَهُ، وَالسَّنَةَ الَّتِي بَعْدَهُ)",
        "رواه مسلم (1162)",
    )
    private val EID_AL_ADHA_VERSE = SeasonText.Written(
        "{لَن يَنَالَ اللَّهَ لُحُومُهَا وَلَا دِمَاؤُهَا وَلَٰكِن يَنَالُهُ التَّقْوَىٰ مِنكُمْ}",
        "[الحج: 37]",
    )
    private val TASHREEQ_DAYS = SeasonText.Written(
        PROPHET + "(أَيَّامُ التَّشْرِيقِ أَيَّامُ أَكْلٍ وَشُرْبٍ وَذِكْرٍ لِلَّهِ)",
        "رواه مسلم (1141)",
    )
    private val TASHREEQ_VERSE = SeasonText.Written(
        "{وَاذْكُرُوا اللَّهَ فِي أَيَّامٍ مَّعْدُودَاتٍ}",
        "[البقرة: 203]",
    )
    private val WHITE_DAYS_FAST = SeasonText.Written(
        PROPHET + "(يَا أَبَا ذَرٍّ، إِذَا صُمْتَ مِنَ الشَّهْرِ ثَلَاثَةَ أَيَّامٍ فَصُمْ ثَلَاثَ عَشْرَةَ، وَأَرْبَعَ عَشْرَةَ، وَخَمْسَ عَشْرَةَ)",
        "رواه الترمذي (761) وحسّنه، وقال الألباني: حسن صحيح",
    )
}
