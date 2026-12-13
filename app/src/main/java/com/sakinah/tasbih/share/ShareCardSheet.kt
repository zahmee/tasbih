package com.sakinah.tasbih.share

import android.graphics.Bitmap
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.sakinah.tasbih.R
import com.sakinah.tasbih.calendar.HijriDate
import com.sakinah.tasbih.data.DhikrEntry
import com.sakinah.tasbih.data.HisnCatalog
import com.sakinah.tasbih.data.displayArabic
import com.sakinah.tasbih.ui.calendar.CalendarChoices
import java.time.LocalDateTime
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** What a share sheet is opened on. */
sealed interface ShareSubject {
    /**
     * The day's card from the home screen, whose text the hour, the weekday and the season
     * choose. [hijri] is today's Hijri day, for its season; [moment] opens on a given moment,
     * as after the morning's adhkar are done.
     */
    data class Today(val hijri: HijriDate?, val moment: CardMoment? = null) : ShareSubject

    /** The dhikr the reader shows, under its chapter's title. */
    data class Entry(val entry: DhikrEntry, val label: String) : ShareSubject

    /** An occasion's card on its own day, shared from the calendar ahead of it. */
    data class SeasonOn(val hijri: HijriDate, val season: Season) : ShareSubject
}

/**
 * The card before it is sent: its picture as it will arrive, and the few choices it offers.
 * From the home screen it is the day's card, whose text the time and the day choose; from the
 * reader it is the dhikr being read; from the calendar, an occasion's. Two taps share it.
 */
@Composable
fun ShareCardSheet(
    catalog: HisnCatalog,
    dates: CardDates,
    showDiacritics: Boolean,
    onDismiss: () -> Unit,
    subject: ShareSubject,
) {
    val context = LocalContext.current
    val now = remember { LocalDateTime.now() }
    // Its fonts are read on first use, away from the screen's thread.
    val renderer = remember { lazy { ShareCardRenderer(context.applicationContext) } }

    val season = when (subject) {
        is ShareSubject.Today -> subject.hijri?.let(Seasons::of)
        is ShareSubject.SeasonOn -> subject.season
        is ShareSubject.Entry -> null
    }
    val moments = when (subject) {
        is ShareSubject.Today -> ShareMoments.available(now.dayOfWeek, season)
        is ShareSubject.SeasonOn -> listOf(CardMoment.SEASON)
        is ShareSubject.Entry -> emptyList()
    }
    val initialMoment = when (subject) {
        is ShareSubject.Today -> subject.moment?.takeIf { it in moments } ?: ShareMoments.default(now.hour, now.dayOfWeek, season)
        is ShareSubject.SeasonOn -> CardMoment.SEASON
        is ShareSubject.Entry -> CardMoment.MORNING
    }
    var moment by rememberSaveable { mutableStateOf(initialMoment) }
    var offset by rememberSaveable { mutableIntStateOf(0) }
    var size by rememberSaveable { mutableStateOf(CardSize.STORY) }
    var theme by rememberSaveable {
        mutableStateOf(if (subject is ShareSubject.Entry) ShareMoments.defaultTheme(now.hour) else ShareMoments.defaultTheme(now.hour, initialMoment))
    }
    var showHijri by rememberSaveable { mutableStateOf(true) }
    var showGregorian by rememberSaveable { mutableStateOf(true) }
    var showReference by rememberSaveable { mutableStateOf(true) }
    var dedication by rememberSaveable { mutableStateOf(Dedication.NONE) }
    var frame by rememberSaveable { mutableStateOf(ShareStyle.frame(context)) }
    var backdrop by rememberSaveable { mutableStateOf(ShareStyle.backdrop(context)) }

    val momentLabels = mapOf(
        CardMoment.MORNING to stringResource(R.string.share_label_morning),
        CardMoment.EVENING to stringResource(R.string.share_label_evening),
        CardMoment.FRIDAY to stringResource(R.string.share_label_friday),
        CardMoment.MERIT to stringResource(R.string.share_label_merit),
        CardMoment.SEASON to season?.let { stringResource(it.labelRes) }.orEmpty(),
    )
    val fridayNote = stringResource(R.string.share_friday_note)
    val choices = remember(subject, moment, catalog, season) {
        if (subject is ShareSubject.Entry) emptyList() else ShareMoments.choices(moment, catalog, season)
    }
    val content = remember(subject, moment, offset, choices, showDiacritics) {
        when (subject) {
            is ShareSubject.Entry -> CardContent(
                subject.label,
                cardText(displayArabic(subject.entry.text, showDiacritics)),
                subject.entry.repetitions,
                cardReference(subject.entry.reference),
            )
            else -> ShareMoments.pick(moment, choices, now.toLocalDate().toEpochDay(), offset)?.let { picked ->
                CardContent(
                    label = momentLabels.getValue(moment),
                    text = cardText(displayArabic(picked.text, showDiacritics)),
                    repetitions = picked.repetitions,
                    reference = cardReference(picked.reference),
                    note = if (moment == CardMoment.FRIDAY) fridayNote else "",
                )
            }
        }
    }
    val dedicationText = dedication.textRes?.let { stringResource(it) }.orEmpty()
    val spec = content?.let { ShareCardSpec(it, dates, size, theme, showHijri, showGregorian, showReference, dedicationText, frame, backdrop) }

    var picture by remember { mutableStateOf<Bitmap?>(null) }
    var rendering by remember { mutableStateOf(true) }
    var postFits by remember { mutableStateOf(true) }
    LaunchedEffect(spec) {
        if (spec == null) return@LaunchedEffect
        rendering = true
        val (drawn, postOk) = withContext(Dispatchers.Default) {
            val cards = renderer.value
            val postOk = cards.fits(spec.copy(size = CardSize.POST))
            // A dhikr too long for a post takes the taller card rather than being cut.
            val target = if (spec.size == CardSize.POST && !postOk) spec.copy(size = CardSize.STORY) else spec
            cards.render(target) to postOk
        }
        postFits = postOk
        if (!postOk && spec.size == CardSize.POST) size = CardSize.STORY
        picture = drawn
        rendering = false
    }

    ShareSheetFrame(
        title = stringResource(
            when (subject) {
                is ShareSubject.Today -> R.string.share_today
                is ShareSubject.Entry -> R.string.share_entry
                is ShareSubject.SeasonOn -> R.string.share_occasion
            },
        ),
        picture = picture,
        rendering = rendering,
        previewDescription = stringResource(R.string.share_preview, content?.label.orEmpty()),
        onDismiss = onDismiss,
        text = spec?.let { { CardSharing.text(context, it) } },
    ) {
        if (subject is ShareSubject.Today) {
            ChoiceChips(
                options = moments,
                selected = moment,
                label = {
                    when (it) {
                        CardMoment.SEASON -> momentLabels.getValue(CardMoment.SEASON)
                        CardMoment.FRIDAY -> stringResource(R.string.share_moment_friday)
                        CardMoment.MORNING -> stringResource(R.string.share_moment_morning)
                        CardMoment.EVENING -> stringResource(R.string.share_moment_evening)
                        CardMoment.MERIT -> stringResource(R.string.share_moment_merit)
                    }
                },
                tag = { "share_moment_${it.name.lowercase()}" },
                onSelect = { moment = it; offset = 0 },
                modifier = Modifier.testTag("share_moments"),
            )
        }
        if (choices.size > 1) {
            TextButton(onClick = { offset += 1 }, modifier = Modifier.align(Alignment.CenterHorizontally).testTag("share_another")) {
                Icon(Icons.Outlined.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(stringResource(R.string.share_another))
            }
        }

        OptionLabel(stringResource(R.string.share_size))
        CalendarChoices(
            options = CardSize.entries,
            selected = size,
            label = { stringResource(if (it == CardSize.STORY) R.string.share_size_story else R.string.share_size_post) },
            onSelect = { size = it },
            enabled = { it == CardSize.STORY || postFits },
            modifier = Modifier.testTag("share_sizes"),
        )
        if (!postFits && picture != null) {
            Text(
                stringResource(R.string.share_too_long_for_post),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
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
            OptionChip(stringResource(R.string.share_show_hijri), showHijri, "share_show_hijri") { showHijri = it }
            OptionChip(stringResource(R.string.share_show_gregorian), showGregorian, "share_show_gregorian") { showGregorian = it }
            OptionChip(stringResource(R.string.share_show_reference), showReference, "share_show_reference") { showReference = it }
        }

        OptionLabel(stringResource(R.string.share_dedication))
        ChoiceChips(
            options = Dedication.entries,
            selected = dedication,
            label = { option -> option.textRes?.let { stringResource(it) } ?: stringResource(R.string.share_dedication_none) },
            tag = { "share_dedication_${it.name.lowercase()}" },
            onSelect = { dedication = it },
            modifier = Modifier.testTag("share_dedications"),
        )
    }
}

/** Ivory, night and sand, as a row of three. */
@Composable
internal fun ThemeChoices(selected: CardTheme, onSelect: (CardTheme) -> Unit) {
    CalendarChoices(
        options = CardTheme.entries,
        selected = selected,
        label = {
            stringResource(
                when (it) {
                    CardTheme.DAY -> R.string.share_theme_day
                    CardTheme.NIGHT -> R.string.share_theme_night
                    CardTheme.SAND -> R.string.share_theme_sand
                },
            )
        },
        onSelect = onSelect,
        modifier = Modifier.testTag("share_themes"),
    )
}
