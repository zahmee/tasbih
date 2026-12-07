package com.sakinah.tasbih.ui.prayer

import android.app.Application
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.outlined.ViewList
import androidx.compose.material.icons.outlined.Alarm
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material.icons.outlined.TextFields
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.ui.graphics.vector.ImageVector
import com.sakinah.tasbih.ui.SettingsTab
import com.sakinah.tasbih.ui.TabbedSettingsPage
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.absolutePadding
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.material3.Surface
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.sakinah.tasbih.R
import com.sakinah.tasbih.prayer.ObligatoryPrayers
import com.sakinah.tasbih.prayer.Prayer
import com.sakinah.tasbih.prayer.PrayerPhase
import com.sakinah.tasbih.prayer.PrayerSchedule
import com.sakinah.tasbih.ui.KhatamDivider
import com.sakinah.tasbih.ui.KhatamMark
import com.sakinah.tasbih.ui.SettingToggleRow
import com.sakinah.tasbih.ui.calendar.CalendarChoices
import com.sakinah.tasbih.ui.calendar.CalendarHint
import com.sakinah.tasbih.ui.calendar.CalendarText
import com.sakinah.tasbih.ui.calendar.MonthForm
import com.sakinah.tasbih.widget.MihrabOrnament
import com.sakinah.tasbih.widget.LineColor
import com.sakinah.tasbih.widget.LineItem
import com.sakinah.tasbih.widget.NextMark
import com.sakinah.tasbih.widget.PlacedPrayerWidget
import com.sakinah.tasbih.widget.PrayerWidgetKind
import com.sakinah.tasbih.widget.PrayerWidgetStyle
import com.sakinah.tasbih.widget.PrayerWidgetStyleRepository
import com.sakinah.tasbih.widget.PrayerWidgetUpdater
import com.sakinah.tasbih.widget.TimeBar
import com.sakinah.tasbih.widget.WidgetAccent
import com.sakinah.tasbih.widget.WidgetDhikr
import com.sakinah.tasbih.widget.WidgetInk
import com.sakinah.tasbih.widget.WidgetIntensity
import com.sakinah.tasbih.widget.WidgetLine
import com.sakinah.tasbih.widget.WidgetOrnaments
import com.sakinah.tasbih.widget.WidgetOrnament
import com.sakinah.tasbih.widget.WidgetPalette
import com.sakinah.tasbih.widget.WidgetScale
import com.sakinah.tasbih.widget.WidgetSurface
import com.sakinah.tasbih.widget.WidgetWeight
import com.sakinah.tasbih.widget.IslamicFrames
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class PrayerWidgetStyleViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = PrayerWidgetStyleRepository(application)

    /** The widget whose look is shown; null is the default, for widgets placed later. */
    private val target = MutableStateFlow<Int?>(null)

    /** The look shown, with the widget it belongs to, so one shown before is never taken for it. */
    @OptIn(ExperimentalCoroutinesApi::class)
    val style: StateFlow<Pair<Int?, PrayerWidgetStyle>?> = target
        .flatMapLatest { id -> repository.style(id).map { id to it } }
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    fun open(appWidgetId: Int?) {
        target.value = appWidgetId
    }

    /** Saved, then every prayer widget on the home screen is drawn again. */
    fun update(change: (PrayerWidgetStyle) -> PrayerWidgetStyle) {
        val (id, current) = style.value ?: return
        viewModelScope.launch {
            repository.save(id, change(current))
            PrayerWidgetUpdater(getApplication()).updateAll()
        }
    }

    fun reset() = update { PrayerWidgetStyle() }

    /** «نسخ الشكل من أداة أخرى»: the look of [sourceId] for the widget shown. */
    fun copyFrom(sourceId: Int) {
        val (id, _) = style.value ?: return
        viewModelScope.launch {
            repository.save(id, repository.current(sourceId))
            PrayerWidgetUpdater(getApplication()).updateAll()
        }
    }

    /** «تطبيق على كل الأدوات»: the look shown for every day and next-prayer widget on the home screen. */
    fun applyToAll() {
        val (_, current) = style.value ?: return
        viewModelScope.launch {
            repository.saveAll(PrayerWidgetKind.placedStyled(getApplication()).map { it.appWidgetId }, current)
            PrayerWidgetUpdater(getApplication()).updateAll()
        }
    }
}

/** The four tabs the options are gathered under. */
private enum class StyleTab { CONTENT, COLORS, FONT, ORNAMENT }

/**
 * The prayer widgets' customisation: the preview of the chosen widget stays on top while the
 * options below it, gathered in four tabs, scroll. Opened from the prayer settings, or from a
 * widget's own «customise», on that widget.
 */
@Composable
fun PrayerWidgetStyleScreen(
    schedule: PrayerSchedule?,
    calendarText: CalendarText?,
    onBack: () -> Unit,
    startOnNext: Boolean = false,
    appWidgetId: Int? = null,
    viewModel: PrayerWidgetStyleViewModel = viewModel(),
) {
    LaunchedEffect(appWidgetId) { viewModel.open(appWidgetId) }
    val shown by viewModel.style.collectAsStateWithLifecycle()
    val placed = rememberPlacedWidgets()
    val current = shown?.takeIf { it.first == appWidgetId }?.second ?: return
    // A widget's own look is of its kind; the default serves both, so both can be previewed.
    val widget = placed.firstOrNull { it.appWidgetId == appWidgetId }
    var chosenNext by rememberSaveable(startOnNext) { mutableStateOf(startOnNext) }
    val next = widget?.let { it.kind == PrayerWidgetKind.NEXT } ?: chosenNext
    var tab by rememberSaveable { mutableStateOf(StyleTab.CONTENT) }
    var copying by rememberSaveable { mutableStateOf(false) }
    var applying by rememberSaveable { mutableStateOf(false) }
    val others = placed.filter { it.appWidgetId != appWidgetId }
    if (copying) {
        AlertDialog(
            onDismissRequest = { copying = false },
            title = { Text(stringResource(R.string.widget_copy_from_title)) },
            text = {
                Column {
                    others.forEach { other ->
                        TextButton(
                            onClick = {
                                copying = false
                                viewModel.copyFrom(other.appWidgetId)
                            },
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("widget_copy_${other.appWidgetId}"),
                        ) { Text(widgetLabel(other), modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Start) }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { copying = false }) { Text(stringResource(R.string.widget_cancel)) } },
        )
    }
    if (applying) {
        AlertDialog(
            onDismissRequest = { applying = false },
            title = { Text(stringResource(R.string.widget_apply_all)) },
            text = { Text(stringResource(R.string.widget_apply_all_confirm)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        applying = false
                        viewModel.applyToAll()
                    },
                    modifier = Modifier.testTag("widget_apply_all_confirm"),
                ) { Text(stringResource(R.string.widget_apply)) }
            },
            dismissButton = { TextButton(onClick = { applying = false }) { Text(stringResource(R.string.widget_cancel)) } },
        )
    }
    TabbedSettingsPage(
        title = widget?.let { widgetLabel(it) } ?: stringResource(R.string.widget_style_title),
        onBack = onBack,
        tag = "prayer_widget_style",
        tabs = StyleTab.entries.map { SettingsTab(tabLabel(it), tabIcon(it), "widget_tab_${it.name.lowercase()}") },
        selected = tab.ordinal,
        onSelect = { tab = StyleTab.entries[it] },
        actions = {
            IconButton(onClick = viewModel::reset, modifier = Modifier.testTag("widget_reset")) {
                Icon(Icons.Outlined.Restore, stringResource(R.string.widget_reset))
            }
        },
        header = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                ExactAlarmRow()
                if (widget == null) {
                    if (placed.isNotEmpty()) CalendarHint(stringResource(R.string.widget_default_hint))
                    WidgetSwitch(next) { chosenNext = it }
                }
                if (next) NextPreview(current, schedule, calendarText) else WidgetPreview(current, schedule, calendarText)
                if (widget != null && others.isNotEmpty()) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(
                            onClick = { copying = true },
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("widget_copy_from"),
                        ) { Text(stringResource(R.string.widget_copy_from), textAlign = TextAlign.Center) }
                        OutlinedButton(
                            onClick = { applying = true },
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("widget_apply_all"),
                        ) { Text(stringResource(R.string.widget_apply_all), textAlign = TextAlign.Center) }
                    }
                }
            }
        },
    ) {
        when (tab) {
            StyleTab.CONTENT -> contentOptions(current, next, calendarText, viewModel)
            StyleTab.COLORS -> colorOptions(current, viewModel)
            StyleTab.FONT -> fontOptions(current, viewModel)
            StyleTab.ORNAMENT -> ornamentOptions(current, viewModel)
        }
    }
}

/** The day's and next prayer's widgets on the home screen, read again each time the page comes back. */
@Composable
private fun rememberPlacedWidgets(): List<PlacedPrayerWidget> {
    val context = LocalContext.current
    var placed by remember { mutableStateOf(PrayerWidgetKind.placedStyled(context)) }
    androidx.lifecycle.compose.LifecycleResumeEffect(Unit) {
        placed = PrayerWidgetKind.placedStyled(context)
        onPauseOrDispose { }
    }
    return placed
}

/** «مواقيت اليوم ٢»: a widget's kind and its number among those of its kind. */
@Composable
internal fun widgetLabel(widget: PlacedPrayerWidget): String = stringResource(
    R.string.widget_placed_label,
    stringResource(if (widget.kind == PrayerWidgetKind.NEXT) R.string.widget_section_next else R.string.widget_section_day),
    com.sakinah.tasbih.data.arabicNumber(widget.number),
)

/**
 * The prayer widgets on the home screen, each with a small live preview of its own look, its
 * kind and its number; a tap opens that widget's look.
 */
@Composable
internal fun PlacedPrayerWidgets(schedule: PrayerSchedule?, calendarText: CalendarText?, onOpen: (Int) -> Unit) {
    val context = LocalContext.current
    val placed = rememberPlacedWidgets()
    val repository = remember(context) { PrayerWidgetStyleRepository(context) }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.testTag("placed_widgets")) {
        CalendarHint(stringResource(if (placed.isEmpty()) R.string.widget_placed_none else R.string.widget_placed_hint))
        placed.forEach { widget ->
            val style by remember(repository, widget.appWidgetId) { repository.style(widget.appWidgetId) }
                .collectAsStateWithLifecycle(null)
            Surface(
                onClick = { onOpen(widget.appWidgetId) },
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth().testTag("placed_widget_${widget.appWidgetId}"),
            ) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(widgetLabel(widget), style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                        Icon(Icons.Outlined.Palette, null, tint = MaterialTheme.colorScheme.primary)
                    }
                    style?.let { look ->
                        Box(Modifier.fillMaxWidth().shrunk(0.7f)) {
                            if (widget.kind == PrayerWidgetKind.NEXT) {
                                NextPreview(look, schedule, calendarText)
                            } else {
                                WidgetPreview(look, schedule, calendarText)
                            }
                        }
                    }
                }
            }
        }
    }
}

/** Laid out at the full width it is given, then drawn at [scale] of it, and as small on the page. */
private fun Modifier.shrunk(scale: Float): Modifier = layout { measurable, constraints ->
    val width = (constraints.maxWidth / scale).toInt()
    val placeable = measurable.measure(androidx.compose.ui.unit.Constraints(minWidth = width, maxWidth = width))
    val shownWidth = (placeable.width * scale).toInt()
    val shownHeight = (placeable.height * scale).toInt()
    layout(shownWidth, shownHeight) {
        placeable.placeWithLayer((shownWidth - placeable.width) / 2, (shownHeight - placeable.height) / 2) {
            scaleX = scale
            scaleY = scale
        }
    }
}

/**
 * Asks for exact alarms while the app may not set them. The widget's clock turns at each adhan,
 * iqama and end of the count after it only when the app redraws it then; without exact alarms
 * Android may hold that back for minutes, and a countdown past its time shows a minus.
 */
@Composable
private fun ExactAlarmRow() {
    val context = LocalContext.current
    var allowed by remember { mutableStateOf(com.sakinah.tasbih.alerts.PrayerAlarms.canScheduleExact(context)) }
    androidx.lifecycle.compose.LifecycleResumeEffect(Unit) {
        allowed = com.sakinah.tasbih.alerts.PrayerAlarms.canScheduleExact(context)
        onPauseOrDispose { }
    }
    val screen = com.sakinah.tasbih.alerts.AlertHealth.exactAlarmSettings(context)
    if (allowed || screen == null) return
    Surface(
        onClick = { runCatching { context.startActivity(screen) } },
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.secondaryContainer,
        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
        modifier = Modifier.fillMaxWidth().testTag("widget_exact_alarms"),
    ) {
        Row(Modifier.padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Outlined.Alarm, null)
            Text(
                stringResource(R.string.widget_exact_alarms),
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(start = 12.dp).weight(1f),
            )
        }
    }
}

/** Which widget the preview shows and the lines belong to; the look is shared by both. */
@Composable
private fun WidgetSwitch(next: Boolean, onNext: (Boolean) -> Unit) {
    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().testTag("widget_switch")) {
        listOf(false to R.string.widget_section_day, true to R.string.widget_section_next).forEachIndexed { index, (isNext, label) ->
            SegmentedButton(
                colors = com.sakinah.tasbih.ui.approvedSegmentedColors(),
                selected = next == isNext,
                onClick = { onNext(isNext) },
                shape = SegmentedButtonDefaults.itemShape(index = index, count = 2),
            ) { Text(stringResource(label), maxLines = 1) }
        }
    }
}

@Composable
private fun tabLabel(tab: StyleTab): String = stringResource(
    when (tab) {
        StyleTab.CONTENT -> R.string.widget_tab_content
        StyleTab.COLORS -> R.string.widget_tab_colors
        StyleTab.FONT -> R.string.widget_tab_font
        StyleTab.ORNAMENT -> R.string.widget_tab_ornament
    },
)

private fun tabIcon(tab: StyleTab): ImageVector = when (tab) {
    StyleTab.CONTENT -> Icons.AutoMirrored.Outlined.ViewList
    StyleTab.COLORS -> Icons.Outlined.Palette
    StyleTab.FONT -> Icons.Outlined.TextFields
    StyleTab.ORNAMENT -> Icons.Outlined.AutoAwesome
}

/** What the chosen widget says: its lines, how the dates are written, the bar, and a way to place it. */
private fun LazyListScope.contentOptions(
    current: PrayerWidgetStyle,
    next: Boolean,
    calendarText: CalendarText?,
    viewModel: PrayerWidgetStyleViewModel,
) {
    val lines = if (next) current.nextLines else current.lines
    val max = if (next) PrayerWidgetStyle.MAX_NEXT_LINES else PrayerWidgetStyle.MAX_LINES
    fun change(update: (MutableList<WidgetLine>) -> Unit) = viewModel.update { s ->
        if (next) s.copy(nextLines = s.nextLines.toMutableList().also(update)) else s.copy(lines = s.lines.toMutableList().also(update))
    }
    item(key = "lines_hint_$next") { CalendarHint(stringResource(if (next) R.string.widget_next_lines_hint else R.string.widget_lines_hint)) }
    lines.forEachIndexed { index, line ->
        item(key = "line_${next}_$index") {
            LineEditor(
                number = index + 1,
                line = line,
                style = current,
                // The day widget's first line is a heading, in the accent.
                fallback = if (!next && index == 0) WidgetPalette::accent else WidgetPalette::textSoft,
                onChange = { changed -> change { it[index] = changed } },
                onRemove = { change { it.removeAt(index) } },
            )
        }
    }
    if (lines.size < max) {
        item(key = "add_line_$next") {
            TextButton(
                onClick = { change { it.add(WidgetLine(LineItem.COUNTDOWN)) } },
                modifier = Modifier.testTag(if (next) "widget_add_next_line" else "widget_add_line"),
            ) {
                Icon(Icons.Outlined.Add, null, Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.widget_add_line))
            }
        }
    }
    item(key = "hijri_month") {
        MonthFormChoice(
            stringResource(R.string.widget_hijri_month),
            current.hijriMonth,
            calendarText?.hijriDate(LocalDate.now(), current.hijriMonth),
            "widget_hijri_month",
        ) { choice -> viewModel.update { it.copy(hijriMonth = choice) } }
    }
    item(key = "gregorian_month") {
        MonthFormChoice(
            stringResource(R.string.widget_gregorian_month),
            current.gregorianMonth,
            calendarText?.gregorianDate(LocalDate.now(), current.gregorianMonth),
            "widget_gregorian_month",
        ) { choice -> viewModel.update { it.copy(gregorianMonth = choice) } }
    }
    item(key = "progress") {
        SettingToggleRow(
            stringResource(R.string.widget_progress),
            stringResource(R.string.widget_progress_hint),
            current.progress,
            { on -> viewModel.update { it.copy(progress = on) } },
            "widget_progress",
        )
    }
    item(key = "place_$next") { PlaceWidgetButton(next) }
}

/** How a date writes its month, with today's date so written, as the widget may not show that date. */
@Composable
private fun MonthFormChoice(title: String, selected: MonthForm, today: String?, tag: String, onSelect: (MonthForm) -> Unit) {
    Labelled(title) {
        CalendarChoices(
            options = MonthForm.entries,
            selected = selected,
            label = {
                stringResource(
                    when (it) {
                        MonthForm.NAME -> R.string.widget_month_name
                        MonthForm.NUMBERED -> R.string.widget_month_numbered
                        MonthForm.DIGITS -> R.string.widget_month_digits
                    },
                )
            },
            onSelect = onSelect,
            modifier = Modifier.testTag(tag),
        )
        if (!today.isNullOrEmpty()) CalendarHint(today)
    }
}

/** Asks the launcher to place the chosen widget, or says how to where it cannot be asked. */
@Composable
private fun PlaceWidgetButton(next: Boolean) {
    val context = LocalContext.current
    OutlinedButton(
        onClick = {
            val manager = AppWidgetManager.getInstance(context)
            val kind = if (next) PrayerWidgetKind.NEXT else PrayerWidgetKind.DAY
            val asked = manager.isRequestPinAppWidgetSupported &&
                manager.requestPinAppWidget(ComponentName(context, kind.receiver), null, null)
            if (!asked) Toast.makeText(context, R.string.cal_add_widget_manually, Toast.LENGTH_LONG).show()
        },
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
    ) {
        Icon(Icons.Outlined.Add, null)
        Text(stringResource(if (next) R.string.prayer_add_next_widget else R.string.prayer_add_day_widget), Modifier.padding(start = 8.dp))
    }
}

/** The paper and every colour of the words, for both widgets. */
private fun LazyListScope.colorOptions(current: PrayerWidgetStyle, viewModel: PrayerWidgetStyleViewModel) {
    item(key = "look_hint") { CalendarHint(stringResource(R.string.widget_look_hint)) }
    item(key = "surface") {
        Labelled(stringResource(R.string.widget_surface)) {
            Swatches(
                options = WidgetSurface.entries,
                selected = current.surface,
                color = { surfaceSample(it) },
                label = { surfaceLabel(it) },
                onSelect = { choice -> viewModel.update { it.copy(surface = choice) } },
            )
        }
    }
    item(key = "opacity") {
        Labelled(stringResource(R.string.widget_opacity, com.sakinah.tasbih.data.arabicNumber(current.opacity))) {
            // Saved when the finger lifts, so the widget is not redrawn at every step.
            var value by remember(current.opacity) { mutableStateOf(current.opacity.toFloat()) }
            Slider(
                value = value,
                onValueChange = { value = it },
                onValueChangeFinished = { viewModel.update { it.copy(opacity = value.toInt()) } },
                valueRange = 0f..100f,
                steps = 19,
                modifier = Modifier.testTag("widget_opacity"),
            )
        }
    }
    item(key = "ink") {
        Labelled(stringResource(R.string.widget_ink)) {
            CalendarChoices(
                options = WidgetInk.entries,
                selected = current.ink,
                label = {
                    stringResource(
                        when (it) {
                            WidgetInk.AUTO -> R.string.cal_automatic
                            WidgetInk.DARK -> R.string.widget_ink_dark
                            WidgetInk.LIGHT -> R.string.widget_ink_light
                        },
                    )
                },
                onSelect = { choice -> viewModel.update { it.copy(ink = choice) } },
            )
        }
    }
    item(key = "accent") {
        Labelled(stringResource(R.string.widget_accent)) {
            Swatches(
                options = WidgetAccent.entries,
                selected = current.accent,
                color = { Color(WidgetPalette.of(current.copy(accent = it, surface = WidgetSurface.IVORY), false).accent) },
                label = { accentLabel(it) },
                onSelect = { choice -> viewModel.update { it.copy(accent = choice) } },
            )
        }
    }
    item(key = "name_color") {
        LineColorRow(stringResource(R.string.widget_name_color), current, current.nameColor, WidgetPalette::textSoft, "widget_name_color") { choice ->
            viewModel.update { it.copy(nameColor = choice) }
        }
    }
    item(key = "time_color") {
        LineColorRow(stringResource(R.string.widget_time_color), current, current.timeColor, WidgetPalette::text, "widget_time_color") { choice ->
            viewModel.update { it.copy(timeColor = choice) }
        }
    }
    item(key = "prayers_box") {
        SettingToggleRow(
            stringResource(R.string.widget_prayers_box),
            stringResource(R.string.widget_prayers_box_hint),
            current.prayersBox,
            { on -> viewModel.update { it.copy(prayersBox = on) } },
            "widget_prayers_box",
        )
    }
    if (current.prayersBox) {
        item(key = "box_surface") {
            Labelled(stringResource(R.string.widget_box_surface)) {
                Swatches(
                    options = WidgetSurface.entries - WidgetSurface.AUTO,
                    selected = current.boxSurface,
                    color = { surfaceSample(it) },
                    label = { surfaceLabel(it) },
                    onSelect = { choice -> viewModel.update { it.copy(boxSurface = choice) } },
                )
            }
        }
        item(key = "box_opacity") {
            Labelled(stringResource(R.string.widget_box_opacity, com.sakinah.tasbih.data.arabicNumber(current.boxOpacity))) {
                var value by remember(current.boxOpacity) { mutableStateOf(current.boxOpacity.toFloat()) }
                Slider(
                    value = value,
                    onValueChange = { value = it },
                    onValueChangeFinished = { viewModel.update { it.copy(boxOpacity = value.toInt()) } },
                    valueRange = 0f..100f,
                    steps = 19,
                    modifier = Modifier.testTag("widget_box_opacity"),
                )
                CalendarHint(stringResource(R.string.widget_box_opacity_hint))
            }
        }
        item(key = "box_line") {
            SettingToggleRow(
                stringResource(R.string.widget_box_line),
                stringResource(R.string.widget_box_line_hint),
                current.boxLine,
                { on -> viewModel.update { it.copy(boxLine = on) } },
                "widget_box_line",
            )
        }
    }
    if (current.progress) {
        item(key = "progress_gradient") {
            SettingToggleRow(
                stringResource(R.string.widget_progress_gradient),
                stringResource(R.string.widget_progress_gradient_hint),
                current.progressGradient,
                { on -> viewModel.update { it.copy(progressGradient = on) } },
                "widget_progress_gradient",
            )
        }
        if (!current.progressGradient) {
            item(key = "progress_color") {
                LineColorRow(stringResource(R.string.widget_progress_color), current, current.progressColor, WidgetPalette::accent, "widget_progress_color") { choice ->
                    viewModel.update { it.copy(progressColor = choice) }
                }
            }
        }
    }
}

/** The size of the words and their weights. */
private fun LazyListScope.fontOptions(current: PrayerWidgetStyle, viewModel: PrayerWidgetStyleViewModel) {
    item(key = "scale") {
        Labelled(stringResource(R.string.widget_scale)) {
            CalendarChoices(
                options = WidgetScale.entries,
                selected = current.scale,
                label = {
                    stringResource(
                        when (it) {
                            WidgetScale.SMALL -> R.string.widget_scale_small
                            WidgetScale.MEDIUM -> R.string.widget_scale_medium
                            WidgetScale.LARGE -> R.string.widget_scale_large
                        },
                    )
                },
                onSelect = { choice -> viewModel.update { it.copy(scale = choice) } },
            )
        }
    }
    item(key = "weight") {
        Labelled(stringResource(R.string.widget_weight)) {
            CalendarChoices(
                options = WidgetWeight.entries,
                selected = current.weight,
                label = { weightLabel(it) },
                onSelect = { choice -> viewModel.update { it.copy(weight = choice) } },
            )
        }
    }
    item(key = "time_weight") {
        Labelled(stringResource(R.string.widget_time_weight)) {
            CalendarChoices(
                options = WidgetWeight.entries,
                selected = current.timeWeight,
                label = { weightLabel(it) },
                onSelect = { choice -> viewModel.update { it.copy(timeWeight = choice) } },
            )
            CalendarHint(stringResource(R.string.widget_weight_hint))
        }
    }
    item(key = "digits") { com.sakinah.tasbih.ui.DigitsSetting() }
}

/** The Islamic touch, and how the next prayer stands out. */
private fun LazyListScope.ornamentOptions(current: PrayerWidgetStyle, viewModel: PrayerWidgetStyleViewModel) {
    item(key = "ornament") {
        Labelled(stringResource(R.string.widget_ornament)) {
            OrnamentChips(
                // The frame is kept only to read old choices, which now show as the pattern.
                options = WidgetOrnament.entries - WidgetOrnament.FRAME,
                selected = current.ornament,
                label = {
                    stringResource(
                        when (it) {
                            WidgetOrnament.NONE -> R.string.widget_ornament_none
                            WidgetOrnament.DIVIDER -> R.string.widget_ornament_divider
                            WidgetOrnament.PATTERN, WidgetOrnament.FRAME -> R.string.widget_ornament_pattern
                            WidgetOrnament.KUFIC_CORNERS -> R.string.widget_ornament_kufic
                            WidgetOrnament.ARABESQUE_CORNERS -> R.string.widget_ornament_arabesque
                            WidgetOrnament.CROWNED_FRAME -> R.string.widget_ornament_crowned
                            WidgetOrnament.WINGS -> R.string.widget_ornament_wings
                            WidgetOrnament.FLOURISH -> R.string.widget_ornament_flourish
                            WidgetOrnament.STEPPED_CORNERS -> R.string.widget_ornament_stepped
                        },
                    )
                },
                onSelect = { choice -> viewModel.update { it.copy(ornament = choice) } },
            )
            CalendarHint(stringResource(R.string.widget_ornament_hint))
        }
    }
    if (current.ornament == WidgetOrnament.PATTERN || IslamicFrames.framesWidget(current.ornament)) {
        item(key = "pattern_intensity") {
            Labelled(stringResource(R.string.widget_pattern_intensity)) {
                CalendarChoices(
                    options = WidgetIntensity.entries,
                    selected = current.patternIntensity,
                    label = { intensityLabel(it) },
                    onSelect = { choice -> viewModel.update { it.copy(patternIntensity = choice) } },
                )
            }
        }
    }
    item(key = "next_mark") {
        Labelled(stringResource(R.string.widget_next_mark)) {
            CalendarChoices(
                options = NextMark.entries,
                selected = current.nextMark,
                label = {
                    stringResource(
                        when (it) {
                            NextMark.FILLED -> R.string.widget_mark_filled
                            NextMark.FAINT -> R.string.widget_mark_faint
                            NextMark.OUTLINE -> R.string.widget_mark_outline
                        },
                    )
                },
                onSelect = { choice -> viewModel.update { it.copy(nextMark = choice) } },
            )
        }
    }
    item(key = "mark_color") {
        LineColorRow(stringResource(R.string.widget_mark_color), current, current.markColor, WidgetPalette::accent, "widget_mark_color") { choice ->
            viewModel.update { it.copy(markColor = choice) }
        }
    }
    item(key = "mark_current") {
        Labelled(stringResource(R.string.widget_mark_which)) {
            CalendarChoices(
                options = listOf(false, true),
                selected = current.markCurrent,
                label = { stringResource(if (it) R.string.widget_mark_current else R.string.widget_mark_next) },
                onSelect = { choice -> viewModel.update { it.copy(markCurrent = choice) } },
            )
        }
    }
    item(key = "intensity") {
        Labelled(stringResource(R.string.widget_intensity)) {
            CalendarChoices(
                options = WidgetIntensity.entries,
                selected = current.intensity,
                label = { intensityLabel(it) },
                onSelect = { choice -> viewModel.update { it.copy(intensity = choice) } },
            )
        }
    }
}

/**
 * One colour, as a single row: its swatch and name, opening the whole choice in a dialog. Keeps
 * the colours tab short where a row of twelve swatches per colour made it long.
 */
@Composable
private fun LineColorRow(
    title: String,
    style: PrayerWidgetStyle,
    selected: LineColor,
    fallback: (WidgetPalette) -> Int,
    tag: String,
    onSelect: (LineColor) -> Unit,
) {
    val palette = WidgetPalette.of(style, MaterialTheme.colorScheme.surface.luminance() < 0.5f)
    var open by rememberSaveable { mutableStateOf(false) }
    val shown = Color(palette.line(selected) ?: fallback(palette))
    val name = lineColorLabel(selected)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clickable(role = Role.Button) { open = true }
            .semantics { contentDescription = "$title: $name" }
            .testTag(tag),
    ) {
        Text(title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
        Box(Modifier.size(22.dp).clip(CircleShape).background(shown).border(1.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape))
        Spacer(Modifier.width(8.dp))
        Text(name, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Icon(Icons.AutoMirrored.Outlined.KeyboardArrowLeft, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    if (open) {
        AlertDialog(
            onDismissRequest = { open = false },
            title = { Text(title) },
            text = {
                LineColors(style, selected, fallback) {
                    onSelect(it)
                    open = false
                }
            },
            confirmButton = { TextButton(onClick = { open = false }) { Text(stringResource(R.string.close)) } },
        )
    }
}

@Composable
private fun Labelled(title: String, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(title, style = MaterialTheme.typography.titleMedium)
        content()
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun <T> Swatches(
    options: List<T>,
    selected: T,
    color: @Composable (T) -> Color,
    label: @Composable (T) -> String,
    onSelect: (T) -> Unit,
    wrap: Boolean = false,
) {
    val colors = MaterialTheme.colorScheme
    // A single row that scrolls sideways keeps a long choice to one line; a dialog wraps instead.
    val arrange: @Composable (@Composable () -> Unit) -> Unit = { content ->
        if (wrap) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) { content() }
        } else {
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(12.dp)) { content() }
        }
    }
    arrange {
        options.forEach { option ->
            val chosen = option == selected
            val fill = color(option)
            val name = label(option)
            // The chosen colour is brought into sight when the row first shows, wherever it lies.
            val sight = remember { BringIntoViewRequester() }
            if (chosen && !wrap) LaunchedEffect(Unit) { sight.bringIntoView() }
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.bringIntoViewRequester(sight)) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(fill)
                        .border(if (chosen) 3.dp else 1.dp, if (chosen) colors.primary else colors.outlineVariant, CircleShape)
                        .selectable(chosen, role = Role.RadioButton) { onSelect(option) }
                        .semantics { contentDescription = name },
                ) {
                    if (chosen) Icon(Icons.Outlined.Check, null, tint = if (fill.luminance() < 0.5f) Color.White else Color.Black)
                }
                Text(name, style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant, maxLines = 1)
            }
        }
    }
}

@Composable
private fun surfaceSample(surface: WidgetSurface): Color =
    Color(WidgetPalette.of(PrayerWidgetStyle(surface = surface), MaterialTheme.colorScheme.surface.luminance() < 0.5f).surface)

@Composable
private fun surfaceLabel(surface: WidgetSurface): String = stringResource(
    when (surface) {
        WidgetSurface.AUTO -> R.string.cal_automatic
        WidgetSurface.IVORY -> R.string.widget_surface_ivory
        WidgetSurface.WHITE -> R.string.widget_surface_white
        WidgetSurface.SAND -> R.string.widget_surface_sand
        WidgetSurface.STONE -> R.string.widget_surface_stone
        WidgetSurface.SKY -> R.string.widget_surface_sky
        WidgetSurface.ROSE -> R.string.widget_surface_rose
        WidgetSurface.PINE -> R.string.widget_surface_pine
        WidgetSurface.NAVY -> R.string.widget_surface_navy
        WidgetSurface.MAROON -> R.string.widget_surface_maroon
        WidgetSurface.COFFEE -> R.string.widget_surface_coffee
        WidgetSurface.NIGHT -> R.string.widget_surface_night
        WidgetSurface.BLACK -> R.string.widget_surface_black
    },
)

@Composable
private fun weightLabel(weight: WidgetWeight): String = stringResource(
    when (weight) {
        WidgetWeight.REGULAR -> R.string.widget_weight_regular
        WidgetWeight.BOLD -> R.string.widget_weight_bold
    },
)

@Composable
private fun intensityLabel(intensity: WidgetIntensity): String = stringResource(
    when (intensity) {
        WidgetIntensity.SOFT -> R.string.widget_intensity_soft
        WidgetIntensity.NORMAL -> R.string.widget_intensity_normal
        WidgetIntensity.STRONG -> R.string.widget_intensity_strong
    },
)

@Composable
private fun lineColorLabel(color: LineColor): String = stringResource(
    when (color) {
        LineColor.AUTO -> R.string.cal_automatic
        LineColor.INK -> R.string.widget_color_ink
        LineColor.SOFT -> R.string.widget_color_soft
        LineColor.ACCENT -> R.string.widget_color_accent
        LineColor.GREEN -> R.string.cal_color_green
        LineColor.COPPER -> R.string.cal_color_copper
        LineColor.GOLD -> R.string.widget_accent_gold
        LineColor.BLUE -> R.string.cal_color_blue
        LineColor.RED -> R.string.cal_color_red
        LineColor.PURPLE -> R.string.cal_color_purple
        LineColor.WHITE -> R.string.widget_color_white
        LineColor.BLACK -> R.string.widget_color_black
    },
)

/**
 * The colours a line of words may take, each shown as it will look on the chosen paper;
 * «automatic» shows the widget's own colour for it, [fallback].
 */
@Composable
private fun LineColors(style: PrayerWidgetStyle, selected: LineColor, fallback: (WidgetPalette) -> Int, onSelect: (LineColor) -> Unit) {
    val palette = WidgetPalette.of(style, MaterialTheme.colorScheme.surface.luminance() < 0.5f)
    Swatches(
        options = LineColor.entries,
        selected = selected,
        color = { Color(palette.line(it) ?: fallback(palette)) },
        label = { lineColorLabel(it) },
        onSelect = onSelect,
        wrap = true,
    )
}

/** Android's own font, the one a widget is drawn in, so the preview's letters are the widget's. */
private val WidgetFont = FontFamily.Default

private fun WidgetWeight.font(): FontWeight = if (this == WidgetWeight.BOLD) FontWeight.Bold else FontWeight.Normal

/** The mihrab of the widget, drawn by the widget's own code under the preview's words. */
private fun Modifier.pattern(style: PrayerWidgetStyle, palette: WidgetPalette): Modifier =
    when {
        style.ornament == WidgetOrnament.PATTERN || style.ornament == WidgetOrnament.FRAME -> drawBehind {
            val color = (palette.accent and 0x00FFFFFF) or (palette.patternAlpha shl 24)
            drawIntoCanvas {
                MihrabOrnament.draw(it.nativeCanvas, size.width, size.height, 1.dp.toPx(), color)
            }
        }
        IslamicFrames.framesWidget(style.ornament) -> drawBehind {
            val color = (palette.accent and 0x00FFFFFF) or (palette.frameAlpha shl 24)
            drawIntoCanvas {
                IslamicFrames.draw(style.ornament, it.nativeCanvas, size.width, size.height, 1.dp.toPx(), color)
            }
        }
        else -> this
    }

/** The ornaments as chips that wrap, as nine are too many for one row of buttons. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun OrnamentChips(
    options: List<WidgetOrnament>,
    selected: WidgetOrnament,
    label: @Composable (WidgetOrnament) -> String,
    onSelect: (WidgetOrnament) -> Unit,
) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
        options.forEach { option ->
            androidx.compose.material3.FilterChip(
                colors = com.sakinah.tasbih.ui.approvedFilterChipColors(),
                selected = option == selected,
                onClick = { onSelect(option) },
                modifier = Modifier.testTag("widget_ornament_${option.name.lowercase()}"),
                label = {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(vertical = 4.dp)) {
                        OrnamentThumbnail(option)
                        Text(label(option), style = MaterialTheme.typography.labelMedium)
                    }
                },
            )
        }
    }
}

/** Actual production paths, scaled down; these are previews rather than replacement icons. */
@Composable
private fun OrnamentThumbnail(ornament: WidgetOrnament) {
    val tint = MaterialTheme.colorScheme.primary
    val paper = MaterialTheme.colorScheme.surface
    androidx.compose.foundation.Canvas(Modifier.size(width = 104.dp, height = 48.dp).background(paper, RoundedCornerShape(8.dp))) {
        drawIntoCanvas { target ->
            val canvas = target.nativeCanvas
            val u = 1.dp.toPx()
            when (ornament) {
                WidgetOrnament.PATTERN, WidgetOrnament.FRAME -> MihrabOrnament.draw(canvas, size.width, size.height, u, tint.toArgb())
                WidgetOrnament.FLOURISH -> WidgetOrnaments.flourish(canvas, center.x, center.y, size.width * 0.43f, u, tint.toArgb())
                WidgetOrnament.DIVIDER -> WidgetOrnaments.divider(canvas, center.x, center.y, size.width * 0.43f, u, tint.toArgb())
                else -> WidgetOrnaments.draw(ornament, canvas, size.width, size.height, u, tint.toArgb())
            }
        }
    }
}

/** The widget's padding for its ornament, as the widget itself keeps it. */
private fun Modifier.ornamentPadding(style: PrayerWidgetStyle): Modifier {
    val (across, down) = IslamicFrames.padding(style.ornament)
    return padding(horizontal = across.dp, vertical = (down + 2).dp)
}

/** The divider between the lines and the prayers: the ruled star, or the flourish. */
@Composable
private fun WidgetDivider(style: PrayerWidgetStyle, color: Color, modifier: Modifier) {
    androidx.compose.foundation.Canvas(modifier.fillMaxWidth().height(16.dp)) {
        drawIntoCanvas {
            if (style.ornament == WidgetOrnament.FLOURISH) {
                WidgetOrnaments.flourish(it.nativeCanvas, center.x, center.y, size.width / 2, size.height / 20f, color.toArgb())
            } else {
                WidgetOrnaments.divider(it.nativeCanvas, center.x, center.y, size.width / 2, size.height / 20f, color.toArgb())
            }
        }
    }
}

@Composable
private fun accentLabel(accent: WidgetAccent): String = stringResource(
    when (accent) {
        WidgetAccent.GREEN -> R.string.cal_color_green
        WidgetAccent.COPPER -> R.string.cal_color_copper
        WidgetAccent.GOLD -> R.string.widget_accent_gold
        WidgetAccent.BLUE -> R.string.cal_color_blue
        WidgetAccent.RED -> R.string.cal_color_red
        WidgetAccent.PURPLE -> R.string.cal_color_purple
    },
)

@Composable
private fun itemLabel(item: LineItem): String = stringResource(
    when (item) {
        LineItem.NONE -> R.string.widget_item_none
        LineItem.HIJRI_DATE -> R.string.widget_item_hijri
        LineItem.GREGORIAN_DATE -> R.string.widget_item_gregorian
        LineItem.WEEKDAY -> R.string.widget_item_weekday
        LineItem.PLACE -> R.string.widget_item_place
        LineItem.NEXT_PRAYER -> R.string.widget_item_next
        LineItem.COUNTDOWN -> R.string.widget_item_countdown
        LineItem.DHIKR -> R.string.widget_item_dhikr
    },
)

/** The bar of the time passed since the last prayer, as the widgets draw it. */
@Composable
private fun ProgressPreview(schedule: PrayerSchedule, now: Instant, palette: WidgetPalette, style: PrayerWidgetStyle) {
    val share = com.sakinah.tasbih.widget.passedShare(schedule.previous(now).time.toInstant(), schedule.next(now).time.toInstant(), now) / 1000f
    if (style.progressGradient) {
        // Drawn by the widget's own code, so the two cannot differ.
        androidx.compose.foundation.Canvas(
            Modifier.fillMaxWidth().padding(horizontal = TimeBar.MARGIN_DP.dp, vertical = 4.dp).height(TimeBar.HEIGHT_DP.dp),
        ) {
            drawIntoCanvas { TimeBar.draw(it.nativeCanvas, size.width, size.height, share, palette.darkPaper) }
        }
        return
    }
    val track = Color(palette.textSoft).copy(alpha = 0.25f)
    Box(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 6.dp, vertical = 4.dp)
            .height(4.dp)
            .clip(RoundedCornerShape(2.dp))
            .background(track),
    ) {
        Box(Modifier.fillMaxWidth(share).height(4.dp).clip(RoundedCornerShape(2.dp)).background(Color(palette.progress(style))))
    }
}

/** The small widget of the next prayer, as it will look. */
@Composable
private fun NextPreview(style: PrayerWidgetStyle, schedule: PrayerSchedule?, calendarText: CalendarText?) {
    val context = LocalContext.current
    val night = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val palette = WidgetPalette.of(style, night)
    val text = remember(context) { PrayerText(context) }
    val accent = Color(palette.accent)
    val now = Instant.now()
    val next = schedule?.next(now)
    val countdownTemplate = previewClock(schedule, now, PrayerText(LocalContext.current))
    val weight = style.weight.font()
    Box(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(if (night) Color(0xFF1B2A35) else Color(0xFF6E8FA8))
            .padding(14.dp),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier
                .width(190.dp)
                .clip(RoundedCornerShape(22.dp))
                .background(Color(palette.surface).copy(alpha = style.opacity / 100f))
                .pattern(style, palette)
                .ornamentPadding(style)
                .testTag("widget_next_preview"),
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                Text(
                    next?.let { text.name(it.prayer, it.time) } ?: stringResource(R.string.prayer_title),
                    color = Color(palette.line(style.nameColor) ?: palette.accent),
                    fontSize = 15.sp,
                    fontFamily = WidgetFont,
                    fontWeight = weight,
                )
                Text(
                    next?.let { text.time(it.time) } ?: "–",
                    color = Color(palette.line(style.timeColor) ?: palette.text),
                    fontSize = 26.sp,
                    fontFamily = WidgetFont,
                    fontWeight = style.timeWeight.font(),
                )
                val lines = style.nextLines.filterNot { it.isEmpty }
                if (style.ornament != WidgetOrnament.NONE && lines.isNotEmpty()) {
                    WidgetDivider(style, accent.copy(alpha = 0.7f), Modifier.padding(horizontal = 30.dp, vertical = 2.dp))
                }
                lines.forEach { line ->
                    Row(Modifier.fillMaxWidth()) {
                        val single = line.right == LineItem.NONE || line.left == LineItem.NONE
                        listOf(line.right, line.left).filter { it != LineItem.NONE }.forEachIndexed { side, item ->
                            Text(
                                sample(item, style, schedule, calendarText, text, now, countdownTemplate),
                                color = Color(palette.line(line.color) ?: palette.textSoft),
                                fontSize = 12.sp,
                                fontFamily = WidgetFont,
                                fontWeight = if (item == LineItem.COUNTDOWN) FontWeight.Normal else weight,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                textAlign = if (single) TextAlign.Center else if (side == 0) TextAlign.Start else TextAlign.End,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
                if (style.progress && schedule != null) ProgressPreview(schedule, now, palette, style)
            }
        }
    }
}

/** One line: what stands on its right and on its left, its colour, and a way to remove it. */
@Composable
private fun LineEditor(
    number: Int,
    line: WidgetLine,
    style: PrayerWidgetStyle,
    fallback: (WidgetPalette) -> Int,
    onChange: (WidgetLine) -> Unit,
    onRemove: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                stringResource(R.string.widget_line_number, com.sakinah.tasbih.data.arabicNumber(number)),
                style = MaterialTheme.typography.titleSmall,
                modifier = Modifier.weight(1f),
            )
            IconButton(onClick = onRemove) { Icon(Icons.Outlined.Close, stringResource(R.string.widget_remove_line)) }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ItemChooser(stringResource(R.string.widget_side_right), line.right, { onChange(line.copy(right = it)) }, Modifier.weight(1f))
            ItemChooser(stringResource(R.string.widget_side_left), line.left, { onChange(line.copy(left = it)) }, Modifier.weight(1f))
        }
        LineColorRow(stringResource(R.string.widget_line_color), style, line.color, fallback, "widget_line_color_$number") { onChange(line.copy(color = it)) }
    }
}

@Composable
private fun ItemChooser(label: String, selected: LineItem, onSelect: (LineItem) -> Unit, modifier: Modifier) {
    var open by rememberSaveable { mutableStateOf(false) }
    Box(modifier) {
        Column {
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            OutlinedButton(onClick = { open = true }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                Text(itemLabel(selected), maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            LineItem.entries.forEach { item ->
                DropdownMenuItem(text = { Text(itemLabel(item)) }, onClick = {
                    open = false
                    onSelect(item)
                })
            }
        }
    }
}

/**
 * The widget as it will look, drawn from the same palette as the widget itself. A sketch, not
 * the launcher's own drawing, so sizes are close rather than exact.
 */
@Composable
private fun WidgetPreview(style: PrayerWidgetStyle, schedule: PrayerSchedule?, calendarText: CalendarText?) {
    val context = LocalContext.current
    val night = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val palette = WidgetPalette.of(style, night)
    val text = remember(context) { PrayerText(context) }
    val scale = when (style.scale) {
        WidgetScale.SMALL -> 0.86f
        WidgetScale.MEDIUM -> 1f
        WidgetScale.LARGE -> 1.18f
    }
    val weight = style.weight.font()
    val accent = Color(palette.accent)
    val shape = RoundedCornerShape(22.dp)
    val now = Instant.now()
    val next = schedule?.next(now)
    val day = next?.let { schedule.day(it.time.toLocalDate()) }
    val countdownTemplate = previewClock(schedule, now, PrayerText(LocalContext.current))

    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        // A strip of the home screen behind it, so transparency can be seen.
        Box(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(if (night) Color(0xFF1B2A35) else Color(0xFF6E8FA8))
                .padding(14.dp),
        ) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .clip(shape)
                    .background(Color(palette.surface).copy(alpha = style.opacity / 100f))
                    .pattern(style, palette)
                    .ornamentPadding(style)
                    .testTag("widget_preview"),
            ) {
              BoxWithConstraints {
                val marked = if (style.markCurrent) schedule?.current(now)?.prayer ?: next?.prayer else next?.prayer
                // As in the widget: the lines' ends meet the outer edges of Fajr's words and Isha's.
                val measurer = androidx.compose.ui.text.rememberTextMeasurer()
                val density = androidx.compose.ui.platform.LocalDensity.current
                fun words(prayer: Prayer): Float {
                    fun width(words: String, size: Float, bold: WidgetWeight) = measurer.measure(
                        words,
                        androidx.compose.ui.text.TextStyle(fontSize = size.sp, fontFamily = WidgetFont, fontWeight = bold.font()),
                    ).size.width / density.density
                    val name = width(text.name(prayer, day?.get(prayer)), 13 * scale, if (prayer == marked) WidgetWeight.BOLD else style.weight)
                    val clock = width(
                        day?.let { text.clock(it[prayer]) } ?: "–",
                        (if (com.sakinah.tasbih.data.DigitStyle.western) 13.5f else 15f) * scale,
                        style.timeWeight,
                    )
                    return maxOf(name, clock)
                }
                val insets = com.sakinah.tasbih.widget.LineInsets.of(
                    row = maxWidth.value,
                    box = if (style.prayersBox) 3f else 0f,
                    right = words(ObligatoryPrayers.first()),
                    left = words(ObligatoryPrayers.last()),
                )
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    style.lines.filterNot { it.isEmpty }.forEachIndexed { index, line ->
                        val color = Color(palette.line(line.color) ?: if (index == 0) palette.accent else palette.textSoft)
                        Row(Modifier.fillMaxWidth().absolutePadding(left = insets.left.dp, right = insets.right.dp)) {
                            val single = line.right == LineItem.NONE || line.left == LineItem.NONE
                            listOf(line.right, line.left).filter { it != LineItem.NONE }.forEachIndexed { side, item ->
                                Text(
                                    sample(item, style, schedule, calendarText, text, now, countdownTemplate),
                                    color = color,
                                    fontSize = (12 * scale).sp,
                                    fontFamily = WidgetFont,
                                    fontWeight = if (item == LineItem.COUNTDOWN) FontWeight.Normal else weight,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    textAlign = if (single) TextAlign.Center else if (side == 0) TextAlign.Start else TextAlign.End,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }
                    if (style.ornament != WidgetOrnament.NONE && style.lines.any { !it.isEmpty }) {
                        WidgetDivider(style, accent.copy(alpha = 0.7f), Modifier.padding(horizontal = 60.dp, vertical = 2.dp))
                    }
                    val inner = WidgetPalette.inner(style, night)
                    val boxShape = RoundedCornerShape(10.dp)
                    Row(
                        Modifier
                            .fillMaxWidth()
                            // The box's own margin is added, so the times keep the room they have without it.
                            .height(((52 * scale) + if (style.prayersBox) 6 else 0).dp)
                            .then(
                                if (style.prayersBox) {
                                    Modifier
                                        .background(Color(WidgetPalette.boxColor(style)).copy(alpha = style.boxOpacity / 100f), boxShape)
                                        .then(if (style.boxLine) Modifier.border(1.dp, accent.copy(alpha = 150 / 255f), boxShape) else Modifier)
                                        .padding(3.dp)
                                } else {
                                    Modifier
                                },
                            ),
                    ) {
                        val nameColor = inner.line(style.nameColor)
                        val timeColor = inner.line(style.timeColor)
                        val markAccent = Color(inner.accent)
                        ObligatoryPrayers.forEach { prayer ->
                            val isNext = prayer == marked
                            val tile = RoundedCornerShape(12.dp)
                            val markAlpha = inner.markAlpha / 255f
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center,
                                modifier = Modifier.weight(1f).fillMaxHeight().padding(2.dp),
                            ) {
                                Text(
                                    text.name(prayer, day?.get(prayer)),
                                    color = Color(nameColor ?: if (isNext) inner.accent else inner.textSoft),
                                    fontSize = (13 * scale).sp,
                                    fontFamily = WidgetFont,
                                    fontWeight = (if (isNext) WidgetWeight.BOLD else style.weight).font(),
                                    maxLines = 1,
                                )
                                // As in the widget: the next prayer is marked round its time alone.
                                Text(
                                    day?.let { text.clock(it[prayer]) } ?: "–",
                                    color = Color(if (isNext) inner.nextText(style.nextMark) else timeColor ?: inner.text),
                                    // As in the widget, the wider Arabic digits «123» a little smaller.
                                    fontSize = ((if (com.sakinah.tasbih.data.DigitStyle.western) 13.5f else 15f) * scale).sp,
                                    fontFamily = WidgetFont,
                                    fontWeight = style.timeWeight.font(),
                                    maxLines = 1,
                                    softWrap = false,
                                    // The sketch's cells are a little narrower than the widget's; a time is never cut.
                                    overflow = TextOverflow.Visible,
                                    modifier = Modifier
                                        .then(
                                            when {
                                                !isNext -> Modifier
                                                style.nextMark == NextMark.OUTLINE -> Modifier.border(1.5.dp, markAccent.copy(alpha = markAlpha), tile)
                                                else -> Modifier.background(markAccent.copy(alpha = markAlpha), tile)
                                            },
                                        )
                                        .padding(horizontal = 5.dp, vertical = 1.dp),
                                )
                            }
                        }
                    }
                    if (style.progress && schedule != null) ProgressPreview(schedule, now, palette, style)
                }
              }
            }
        }
    }
}

/** The countdown line as the widget shows it now: to the adhan, to the iqama, or up from the iqama. */
@Composable
private fun previewClock(schedule: PrayerSchedule?, now: Instant, text: PrayerText): String {
    val phase = schedule?.phase(now) ?: return ""
    fun clock(span: Duration): String {
        val left = span.abs()
        return "%d:%02d:%02d".format(java.util.Locale.ROOT, left.toHours(), left.toMinutes() % 60, left.seconds % 60)
    }
    return when (phase) {
        is PrayerPhase.ToAdhan -> stringResource(
            R.string.widget_countdown,
            text.name(phase.next.prayer, phase.next.time),
            "\u2066" + clock(Duration.between(now, phase.next.time.toInstant())) + "\u2069",
        )
        is PrayerPhase.ToIqama -> stringResource(
            R.string.widget_iqama_countdown,
            text.name(phase.prayer.prayer, phase.prayer.time),
            "\u2066" + clock(Duration.between(now, phase.iqama.toInstant())) + "\u2069",
        )
        // This line isolates the sign with the clock itself.
        is PrayerPhase.SinceIqama -> stringResource(
            R.string.widget_since_iqama,
            text.name(phase.prayer.prayer, phase.prayer.time),
            clock(Duration.between(phase.iqama.toInstant(), now)),
        )
    }
}

private fun sample(item: LineItem, style: PrayerWidgetStyle, schedule: PrayerSchedule?, calendarText: CalendarText?, text: PrayerText, now: Instant, countdown: String): String {
    val next = schedule?.next(now)
    // Today's date, as on the widget, not the next prayer's, which after Isha is tomorrow's.
    val date = schedule?.today(now) ?: LocalDate.now()
    val hijriDay = if (schedule != null && calendarText != null) {
        com.sakinah.tasbih.calendar.hijriDayFor(
            date,
            now,
            schedule.day(date)[com.sakinah.tasbih.prayer.Prayer.MAGHRIB].toInstant(),
            calendarText.settings.hijriDayFromMaghrib,
        )
    } else {
        date
    }
    return when (item) {
        LineItem.NONE -> ""
        LineItem.HIJRI_DATE -> calendarText?.hijriDate(hijriDay, style.hijriMonth).orEmpty()
        LineItem.GREGORIAN_DATE -> calendarText?.gregorianDate(date, style.gregorianMonth).orEmpty()
        LineItem.WEEKDAY -> calendarText?.weekday(date.dayOfWeek).orEmpty()
        LineItem.PLACE -> schedule?.place?.name.orEmpty()
        LineItem.NEXT_PRAYER -> next?.let { "${text.name(it.prayer, it.time)} ${text.time(it.time)}" }.orEmpty()
        LineItem.COUNTDOWN -> countdown
        LineItem.DHIKR -> WidgetDhikr[LocalDate.now().dayOfYear % WidgetDhikr.size]
    }
}
