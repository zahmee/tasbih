package com.sakinah.tasbih.ui

import android.graphics.Color as AndroidColor
import androidx.activity.ComponentActivity
import androidx.activity.compose.LocalActivity
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.ui.draw.drawBehind
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.toMutableStateList
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.runtime.saveable.listSaver
import kotlinx.coroutines.launch
import com.sakinah.tasbih.data.DhikrEntry
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.ui.NavDisplay
import com.sakinah.tasbih.R
import com.sakinah.tasbih.data.ThemeMode
import com.sakinah.tasbih.ui.theme.SakinahTheme
import com.sakinah.tasbih.ui.theme.LocalSakinahBrandColors
import com.sakinah.tasbih.ui.calendar.CalendarScreen
import com.sakinah.tasbih.ui.calendar.CalendarSettingsScreen
import com.sakinah.tasbih.ui.calendar.CalendarText
import com.sakinah.tasbih.ui.calendar.CalendarViewModel
import com.sakinah.tasbih.ui.calendar.ConverterScreen
import com.sakinah.tasbih.ui.calendar.OccasionsScreen
import com.sakinah.tasbih.ui.prayer.AlertSettingsScreen
import com.sakinah.tasbih.ui.prayer.PlaceScreen
import com.sakinah.tasbih.ui.prayer.PrayerMonthScreen
import com.sakinah.tasbih.ui.prayer.PrayerSettingsScreen
import com.sakinah.tasbih.ui.prayer.PrayerTimesScreen
import com.sakinah.tasbih.ui.prayer.PrayerViewModel
import com.sakinah.tasbih.ui.prayer.QiblaScreen
import androidx.compose.material3.adaptive.ExperimentalMaterial3AdaptiveApi
import androidx.compose.material3.adaptive.currentWindowAdaptiveInfoV2
import androidx.compose.material3.adaptive.layout.calculatePaneScaffoldDirective
import androidx.compose.material3.adaptive.navigation3.ListDetailSceneStrategy
import androidx.compose.material3.adaptive.navigation3.rememberListDetailSceneStrategy
import androidx.navigation3.scene.SinglePaneSceneStrategy
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalContext
import java.time.LocalDate

private sealed interface AppDestination {
    data object Home : AppDestination
    data object Library : AppDestination
    data object Tasbih : AppDestination
    data object TasbihPhrases : AppDestination
    /**
     * The one settings tree, since November 28, 2026: its list of sections, opened by the gear on
     * the day's page, and the sections each tab's gear opens directly. On a wide screen a section
     * opened from the list shows beside it.
     */
    data object SettingsHub : AppDestination
    data object AppearanceSettings : AppDestination
    data class DhikrSettings(val tab: DhikrSettingsTab = DhikrSettingsTab.READING) : AppDestination
    data object WidgetSettings : AppDestination
    /** The clock for a tablet on a wall, opened from the day's clock or its shortcut. */
    data object WallClock : AppDestination
    data object Achievements : AppDestination
    data object About : AppDestination
    data class Reader(val collectionId: String, val reviewCompleted: Boolean = false) : AppDestination
    /** [startEpochDay] is the day whose month opens first; null opens today's month. */
    data class Calendar(val startEpochDay: Long? = null) : AppDestination
    data object CalendarOccasions : AppDestination
    data object CalendarConverter : AppDestination
    data object CalendarSettings : AppDestination
    data object Prayer : AppDestination
    data object PrayerLocation : AppDestination
    data object PrayerOptions : AppDestination
    data object Qibla : AppDestination
    data object PrayerAlerts : AppDestination
    data object PrayerMonth : AppDestination
    /** The look of the widget [appWidgetId], or the default look for widgets placed later. */
    data class PrayerWidgetStyle(val appWidgetId: Int? = null) : AppDestination
    /** The wird; [addOnEpochDay] opens a new task of one time on that day, as the calendar asks. */
    data class Wird(val addOnEpochDay: Long? = null) : AppDestination
}

private fun AppDestination.route(): String = when (this) {
    AppDestination.Home -> "home"
    AppDestination.Library -> "library"
    AppDestination.Tasbih -> "tasbih"
    AppDestination.TasbihPhrases -> "phrases"
    AppDestination.SettingsHub -> "settings-hub"
    AppDestination.AppearanceSettings -> "appearance-settings"
    is AppDestination.DhikrSettings -> "dhikr-settings:${tab.name}"
    AppDestination.WidgetSettings -> "widget-settings"
    AppDestination.WallClock -> "wall-clock"
    AppDestination.Achievements -> "achievements"
    AppDestination.About -> "about"
    is AppDestination.Reader -> "reader:$collectionId:$reviewCompleted"
    is AppDestination.Calendar -> "calendar:${startEpochDay ?: ""}"
    AppDestination.CalendarOccasions -> "calendar-occasions"
    AppDestination.CalendarConverter -> "calendar-converter"
    AppDestination.CalendarSettings -> "calendar-settings"
    AppDestination.Prayer -> "prayer"
    AppDestination.PrayerLocation -> "prayer-location"
    AppDestination.PrayerOptions -> "prayer-options"
    AppDestination.Qibla -> "qibla"
    AppDestination.PrayerAlerts -> "prayer-alerts"
    AppDestination.PrayerMonth -> "prayer-month"
    is AppDestination.PrayerWidgetStyle -> "prayer-widget-style:${appWidgetId ?: ""}"
    is AppDestination.Wird -> "wird:${addOnEpochDay ?: ""}"
}

private fun destinationFromRoute(route: String): AppDestination? = when (route) {
    "home" -> AppDestination.Home
    "library" -> AppDestination.Library
    "tasbih" -> AppDestination.Tasbih
    "phrases" -> AppDestination.TasbihPhrases
    "settings-hub" -> AppDestination.SettingsHub
    "appearance-settings" -> AppDestination.AppearanceSettings
    "widget-settings" -> AppDestination.WidgetSettings
    "wall-clock" -> AppDestination.WallClock
    // Saved by versions before the one settings tree: each page opens where its options now are.
    "adhkar-settings" -> AppDestination.DhikrSettings(DhikrSettingsTab.READING)
    "tasbih-settings" -> AppDestination.DhikrSettings(DhikrSettingsTab.TASBIH)
    "sound" -> AppDestination.DhikrSettings(DhikrSettingsTab.SOUND)
    "general-settings" -> AppDestination.SettingsHub
    "prayer-reliability" -> AppDestination.PrayerAlerts
    // Saved by versions with the «more» tab.
    "settings" -> AppDestination.SettingsHub
    "achievements" -> AppDestination.Achievements
    "about" -> AppDestination.About
    "calendar-occasions" -> AppDestination.CalendarOccasions
    "calendar-converter" -> AppDestination.CalendarConverter
    "calendar-settings" -> AppDestination.CalendarSettings
    "prayer" -> AppDestination.Prayer
    "prayer-location" -> AppDestination.PrayerLocation
    "prayer-options" -> AppDestination.PrayerOptions
    "qibla" -> AppDestination.Qibla
    "prayer-alerts" -> AppDestination.PrayerAlerts
    "prayer-month" -> AppDestination.PrayerMonth
    "prayer-widget-style" -> AppDestination.PrayerWidgetStyle()
    else -> runCatching {
        val parts = route.split(':')
        when (parts.first()) {
            "reader" -> AppDestination.Reader(parts[1], parts.getOrNull(2).toBoolean())
            "dhikr-settings" -> AppDestination.DhikrSettings(DhikrSettingsTab.valueOf(parts[1]))
            "settings" -> when (SettingsSection.valueOf(parts[1])) {
                SettingsSection.Reading -> AppDestination.DhikrSettings(DhikrSettingsTab.READING)
                SettingsSection.Tasbih -> AppDestination.DhikrSettings(DhikrSettingsTab.TASBIH)
                SettingsSection.DailyReset -> AppDestination.DhikrSettings(DhikrSettingsTab.RESET)
                SettingsSection.Appearance -> AppDestination.AppearanceSettings
            }
            "calendar" -> AppDestination.Calendar(parts.getOrNull(1)?.toLongOrNull())
            "prayer-widget-style" -> AppDestination.PrayerWidgetStyle(parts.getOrNull(1)?.toIntOrNull())
            // A request to add is not carried over a restart: the page opens as it is.
            "wird" -> AppDestination.Wird()
            else -> null
        }
    }.getOrNull()
}

@Composable
fun SakinahApp(
    viewModel: SakinahViewModel = viewModel(),
    openRequest: AppOpenRequest? = null,
    onOpenRequestHandled: () -> Unit = {},
) {
    LifecycleResumeEffect(viewModel) {
        viewModel.refreshDailyState()
        onPauseOrDispose { }
    }
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val activity = LocalActivity.current
    val systemDark = isSystemInDarkTheme()
    val darkTheme = when (state.themeMode) {
        ThemeMode.System -> systemDark
        ThemeMode.Light -> false
        ThemeMode.Dark -> true
    }
    // Only when the theme turns, not on every count of the tasbih.
    DisposableEffect(darkTheme, activity) {
        val style = if (darkTheme) {
            SystemBarStyle.dark(AndroidColor.TRANSPARENT)
        } else {
            SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT)
        }
        (activity as? ComponentActivity)?.enableEdgeToEdge(
            statusBarStyle = style,
            navigationBarStyle = style,
        )
        onDispose { }
    }

    // Arabic is the only released locale for now. Keeping direction at the app root makes
    // the first launch correct even when the device language is not Arabic. When more
    // locales are shipped, this provider can follow the selected content language.
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        SakinahTheme(
            dynamicColor = state.dynamicColorEnabled,
            themeMode = state.themeMode,
            arabicFontStyle = state.arabicFontStyle,
        ) {
            Surface(
                modifier = Modifier.fillMaxSize(),
                color = MaterialTheme.colorScheme.background,
            ) {
                SakinahNavigation(
                    state = state,
                    viewModel = viewModel,
                    openRequest = openRequest,
                    onOpenRequestHandled = onOpenRequestHandled,
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3AdaptiveApi::class)
@Composable
private fun SakinahNavigation(
    state: SakinahUiState,
    viewModel: SakinahViewModel,
    openRequest: AppOpenRequest?,
    onOpenRequestHandled: () -> Unit,
) {
    val backStack = rememberSaveable(saver = listSaver<SnapshotStateList<AppDestination>, String>(
        save = { stack -> stack.map(AppDestination::route) },
        restore = { routes -> routes.mapNotNull(::destinationFromRoute).ifEmpty { listOf(AppDestination.Home) }.toMutableStateList() },
    )) { mutableStateListOf<AppDestination>(AppDestination.Home) }
    val navigationScope = rememberCoroutineScope()
    var isTasbihFocusMode by rememberSaveable { mutableStateOf(false) }
    var isReaderFocusMode by rememberSaveable { mutableStateOf(false) }
    // True while the page above the day was reached as a tab, which shows no back button of its own.
    var tabFromBar by rememberSaveable { mutableStateOf(false) }
    val latestState = rememberUpdatedState(state)
    val activity = LocalActivity.current
    val topLevelDestination = when (val destination = backStack.lastOrNull()) {
        is AppDestination.Reader -> backStack.lastOrNull { it.topLevelDestination() != null }
            .topLevelDestination() ?: AppDestination.Home
        else -> destination.topLevelDestination()
    }

    /**
     * The day stays under every other tab, so the system's back button returns to it from a
     * tab and leaves the app only from the day itself.
     */
    fun navigateTopLevel(destination: AppDestination) {
        isTasbihFocusMode = false
        isReaderFocusMode = false
        backStack.clear()
        backStack.add(AppDestination.Home)
        if (destination != AppDestination.Home) backStack.add(destination)
        tabFromBar = destination != AppDestination.Home
    }

    fun openReader(collectionId: String) {
        if (latestState.value.catalog.collection(collectionId) != null) {
            isReaderFocusMode = false
            backStack.add(AppDestination.Reader(collectionId, latestState.value.progressFor(collectionId).completed))
        }
    }

    fun openEntry(entry: DhikrEntry) {
        navigationScope.launch {
            viewModel.openReaderEntry(entry).join()
            isReaderFocusMode = false
            backStack.add(AppDestination.Reader(entry.collectionId, latestState.value.progressFor(entry.collectionId).completed))
        }
    }

    val calendarViewModel: CalendarViewModel = viewModel()
    val calendarSettings by calendarViewModel.settings.collectAsStateWithLifecycle()
    val calendarJump by calendarViewModel.jump.collectAsStateWithLifecycle()
    val calendarAgenda by calendarViewModel.agenda.collectAsStateWithLifecycle()
    var today by remember { mutableStateOf(LocalDate.now()) }
    // The day can turn while the app waits in the background, as at midnight.
    LifecycleResumeEffect(Unit) {
        today = LocalDate.now()
        calendarViewModel.refreshWidgets()
        // Events may have been added in the phone's calendar app meanwhile.
        calendarViewModel.loadAgenda()
        onPauseOrDispose { }
    }
    val context = LocalContext.current
    // Read through a state: the navigation keeps each page's content once made, so a plain value
    // would stay as it was when the page opened, before the settings had even been read.
    val calendarText by rememberUpdatedState(
        remember(calendarSettings, context) { calendarSettings?.let { CalendarText(context, it) } },
    )

    val wirdViewModel: com.sakinah.tasbih.ui.wird.WirdViewModel = viewModel()
    val wirdState by wirdViewModel.state.collectAsStateWithLifecycle()
    LifecycleResumeEffect(Unit) {
        wirdViewModel.refresh()
        onPauseOrDispose { }
    }

    fun openWird(addOn: LocalDate? = null) {
        isReaderFocusMode = false
        backStack.add(AppDestination.Wird(addOn?.toEpochDay()))
    }

    val prayerViewModel: PrayerViewModel = viewModel()
    val prayerState by prayerViewModel.state.collectAsStateWithLifecycle()
    val placeSearch by prayerViewModel.search.collectAsStateWithLifecycle()
    val prayerAlerts by prayerViewModel.alerts.collectAsStateWithLifecycle()
    // Opening the app sets the prayer alarm again: Android drops it when the app is force-stopped
    // or the exact alarm permission is withdrawn, and tells nobody.
    LifecycleResumeEffect(Unit) {
        prayerViewModel.refresh()
        prayerViewModel.followDeviceLocation()
        onPauseOrDispose { }
    }

    // The tasbih is a tab of its own, so wherever it is opened from, the bar shows it.
    fun openTasbih() = navigateTopLevel(AppDestination.Tasbih)

    fun openCalendar(date: LocalDate? = null) {
        isReaderFocusMode = false
        backStack.add(AppDestination.Calendar(date?.toEpochDay()))
    }

    // Which widget the customisation opens on: the next prayer's when its own «customise» asked.
    var widgetStyleOnNext by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(openRequest) {
        if (openRequest != null) tabFromBar = false
        when (val request = openRequest) {
            null -> Unit
            is AppOpenRequest.Calendar -> {
                isTasbihFocusMode = false
                isReaderFocusMode = false
                backStack.clear()
                backStack.add(AppDestination.Home)
                backStack.add(AppDestination.Calendar(request.date.toEpochDay()))
                if (request.showOccasions) backStack.add(AppDestination.CalendarOccasions)
                onOpenRequestHandled()
            }
            AppOpenRequest.Prayer -> {
                isTasbihFocusMode = false
                isReaderFocusMode = false
                backStack.clear()
                backStack.add(AppDestination.Home)
                backStack.add(AppDestination.Prayer)
                onOpenRequestHandled()
            }
            AppOpenRequest.Qibla -> {
                isTasbihFocusMode = false
                isReaderFocusMode = false
                backStack.clear()
                backStack.add(AppDestination.Home)
                backStack.add(AppDestination.Qibla)
                onOpenRequestHandled()
            }
            AppOpenRequest.CalendarSettings -> {
                isTasbihFocusMode = false
                isReaderFocusMode = false
                backStack.clear()
                backStack.add(AppDestination.Home)
                backStack.add(AppDestination.Calendar(null))
                backStack.add(AppDestination.CalendarSettings)
                onOpenRequestHandled()
            }
            is AppOpenRequest.Wird -> {
                isTasbihFocusMode = false
                isReaderFocusMode = false
                backStack.clear()
                backStack.add(AppDestination.Home)
                backStack.add(AppDestination.Wird())
                // A reminder of adhkar opens on them, with the wird under them to come back to.
                request.collectionId?.let { id ->
                    if (latestState.value.catalog.collection(id) != null) {
                        backStack.add(AppDestination.Reader(id, latestState.value.progressFor(id).completed))
                    }
                }
                onOpenRequestHandled()
            }
            is AppOpenRequest.WidgetStyle -> {
                isTasbihFocusMode = false
                isReaderFocusMode = false
                widgetStyleOnNext = request.next
                backStack.clear()
                backStack.add(AppDestination.Home)
                backStack.add(AppDestination.Prayer)
                backStack.add(AppDestination.PrayerWidgetStyle(request.appWidgetId))
                onOpenRequestHandled()
            }
            // From its shortcut, over the day, where back returns.
            AppOpenRequest.WallClock -> {
                isTasbihFocusMode = false
                isReaderFocusMode = false
                backStack.clear()
                backStack.add(AppDestination.Home)
                backStack.add(AppDestination.WallClock)
                onOpenRequestHandled()
            }
            // Just as a tap on the tab in the bar: back returns to the day, and leaves from there.
            AppOpenRequest.Today -> {
                navigateTopLevel(AppDestination.Home)
                onOpenRequestHandled()
            }
            AppOpenRequest.Adhkar -> {
                navigateTopLevel(AppDestination.Library)
                onOpenRequestHandled()
            }
            AppOpenRequest.Tasbih -> {
                navigateTopLevel(AppDestination.Tasbih)
                onOpenRequestHandled()
            }
        }
    }

    fun navigateBack() {
        if (isReaderFocusMode && backStack.lastOrNull() is AppDestination.Reader) {
            isReaderFocusMode = false
        } else if (backStack.size > 1) {
            backStack.removeAt(backStack.lastIndex)
            if (backStack.size == 1) tabFromBar = false
        } else {
            activity?.finish()
        }
    }

    /** A tab page shows a way back only when something lies under it, as after a widget tap. */
    fun backFor(destination: AppDestination): (() -> Unit)? =
        backStack.indexOf(destination).let { index ->
            if (index > 1 || (index == 1 && !tabFromBar)) ::navigateBack else null
        }

    /** A section opened from the settings' list, which a wide screen shows beside it. */
    fun underHub(destination: AppDestination): Boolean =
        backStack.lastIndexOf(destination).let { it > 0 && backStack[it - 1] == AppDestination.SettingsHub }

    fun openSettingsHub() {
        isReaderFocusMode = false
        if (backStack.lastOrNull() != AppDestination.SettingsHub) backStack.add(AppDestination.SettingsHub)
    }

    /** From the list, a section takes the place of the one beside it, so back returns to the list. */
    fun openSettingsArea(area: SettingsArea) {
        val destination = area.destination()
        val top = backStack.last()
        if (top != AppDestination.SettingsHub && underHub(top)) {
            backStack[backStack.lastIndex] = destination
        } else {
            backStack.add(destination)
        }
    }

    /** Leaves the settings' list, and the section beside it on a wide screen, in one step. */
    fun closeSettings() {
        val index = backStack.lastIndexOf(AppDestination.SettingsHub)
        if (index > 0) {
            while (backStack.size > index) backStack.removeAt(backStack.lastIndex)
            if (backStack.size == 1) tabFromBar = false
        } else {
            navigateBack()
        }
    }

    // A window wide enough for two panes shows a section beside the settings' list.
    val paneDirective = calculatePaneScaffoldDirective(currentWindowAdaptiveInfoV2())
    val settingsTwoPane = paneDirective.maxHorizontalPartitions > 1
    val listDetail = rememberListDetailSceneStrategy<AppDestination>(
        shouldHandleSinglePaneLayout = false,
        directive = paneDirective,
    )

    /**
     * The way from a section a tab's gear opened to the whole tree: on a wide screen the list comes
     * in beside the section, on a phone in its place. Null when the list lies under it already.
     */
    fun allSettingsFor(destination: AppDestination): (() -> Unit)? =
        if (underHub(destination)) {
            null
        } else {
            {
                val index = backStack.lastIndexOf(destination)
                if (index >= 0) {
                    if (settingsTwoPane) {
                        backStack.add(index, AppDestination.SettingsHub)
                    } else {
                        while (backStack.size > index + 1) backStack.removeAt(backStack.lastIndex)
                        backStack[index] = AppDestination.SettingsHub
                    }
                }
            }
        }

    /**
     * A section's own back arrow. Beside the list, back leaves the settings whole, as the system's
     * back does there; on its own, it returns to what lies under it.
     */
    fun sectionBack(destination: AppDestination): () -> Unit =
        if (settingsTwoPane && underHub(destination)) ::closeSettings else ::navigateBack

    /** The list's pane for the settings' list, the detail's for a section opened from it. */
    fun paneOf(destination: AppDestination): Map<String, Any> = when {
        destination == AppDestination.SettingsHub -> ListDetailSceneStrategy.listPane(detailPlaceholder = { SettingsPickSection() })
        destination.settingsArea() != null && underHub(destination) -> ListDetailSceneStrategy.detailPane()
        else -> emptyMap()
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavigationRail = maxWidth >= 600.dp
        val compactNavigationRail = maxHeight < 480.dp
        val hideTopLevelNavigation = (isReaderFocusMode && backStack.lastOrNull() is AppDestination.Reader) ||
            (isTasbihFocusMode && backStack.lastOrNull() == AppDestination.Tasbih)
        Scaffold(
            bottomBar = {
                if (topLevelDestination != null && !useNavigationRail && !hideTopLevelNavigation) {
                    AppNavigationBar(
                        selected = topLevelDestination,
                        onNavigate = ::navigateTopLevel,
                    )
                }
            },
        ) { innerPadding ->
            // Full-screen reading docks its counter to the screen edge and pads for the
            // navigation bar itself, so the bottom inset is left for it to consume.
            val layoutDirection = LocalLayoutDirection.current
            val contentPadding = if (backStack.lastOrNull() == AppDestination.WallClock) {
                // The wall clock fills the whole screen, under the bars it hides.
                PaddingValues(0.dp)
            } else if (isReaderFocusMode && backStack.lastOrNull() is AppDestination.Reader) {
                PaddingValues(
                    start = innerPadding.calculateStartPadding(layoutDirection),
                    top = innerPadding.calculateTopPadding(),
                    end = innerPadding.calculateEndPadding(layoutDirection),
                )
            } else {
                innerPadding
            }
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(contentPadding)
                    .consumeWindowInsets(contentPadding),
            ) {
                if (topLevelDestination != null && useNavigationRail && !hideTopLevelNavigation) {
                    AppNavigationRail(
                        selected = topLevelDestination,
                        onNavigate = ::navigateTopLevel,
                        compact = compactNavigationRail,
                    )
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                ) {
                    NavDisplay(
                backStack = backStack,
                entryDecorators = listOf(rememberSaveableStateHolderNavEntryDecorator()),
                sceneStrategies = listOf(listDetail, SinglePaneSceneStrategy()),
                onBack = ::navigateBack,
                entryProvider = { destination ->
                    when (destination) {
                        AppDestination.Home -> NavEntry(destination) {
                            HomeScreen(
                                state = latestState.value,
                                schedule = prayerState?.schedule,
                                calendarText = calendarText,
                                onOpenCollection = ::openReader,
                                onRetry = viewModel::retryContentLoad,
                                onOpenPrayer = { navigateTopLevel(AppDestination.Prayer) },
                                onChoosePlace = { backStack.add(AppDestination.PrayerLocation) },
                                onOpenCalendar = { navigateTopLevel(CalendarTab) },
                                onOpenQibla = { backStack.add(AppDestination.Qibla) },
                                onOpenTasbih = ::openTasbih,
                                onOpenSettings = ::openSettingsHub,
                                onOpenWallClock = { backStack.add(AppDestination.WallClock) },
                                wird = wirdState?.board,
                                onOpenWird = { openWird() },
                            )
                        }

                        is AppDestination.Wird -> NavEntry(destination) {
                            com.sakinah.tasbih.ui.wird.WirdScreen(
                                state = wirdState,
                                viewModel = wirdViewModel,
                                onBack = ::navigateBack,
                                onOpenCollection = ::openReader,
                                onChoosePlace = { backStack.add(AppDestination.PrayerLocation) },
                                addOn = destination.addOnEpochDay?.let(LocalDate::ofEpochDay),
                            )
                        }

                        AppDestination.Library -> NavEntry(destination) {
                            LibraryScreen(
                                state = latestState.value,
                                onOpenCollection = ::openReader,
                                onOpenEntry = ::openEntry,
                                onToggleFavorite = viewModel::toggleFavorite,
                                onRetry = viewModel::retryContentLoad,
                                onOpenTasbih = ::openTasbih,
                                onOpenSettings = { backStack.add(AppDestination.DhikrSettings(DhikrSettingsTab.READING)) },
                                onOpenAchievements = { backStack.add(AppDestination.Achievements) },
                            )
                        }

                        AppDestination.Tasbih -> NavEntry(destination) {
                            TasbihScreen(
                                state = latestState.value,
                                phraseAnalytics = viewModel.selectedTasbihPhraseAnalytics,
                                isFocusMode = isTasbihFocusMode,
                                onFocusModeChange = { isTasbihFocusMode = it },
                                onIncrement = viewModel::incrementTasbih,
                                onDecrement = viewModel::decrementTasbih,
                                onReset = viewModel::resetTasbih,
                                onOpenPhraseManager = {
                                    backStack.add(AppDestination.TasbihPhrases)
                                },
                                onSelectPhrase = viewModel::selectPhrase,
                                onAddCustomPhrase = viewModel::addCustomPhrase,
                                onUpdatePhrase = viewModel::updateTasbihPhrase,
                                onSetTextScale = viewModel::setTasbihTextScale,
                                onBack = backFor(destination),
                                onOpenSettings = { backStack.add(AppDestination.DhikrSettings(DhikrSettingsTab.TASBIH)) },
                                onOpenAchievements = { backStack.add(AppDestination.Achievements) },
                            )
                        }

                        AppDestination.TasbihPhrases -> NavEntry(destination) {
                            TasbihPhraseManagerScreen(
                                state = latestState.value,
                                onBack = ::navigateBack,
                                onSelectPhrase = viewModel::selectPhrase,
                                onAddCustomPhrase = viewModel::addCustomPhrase,
                                onUpdatePhrase = viewModel::updateTasbihPhrase,
                                onMovePhrase = viewModel::moveTasbihPhrase,
                                onDeletePhrase = viewModel::deleteTasbihPhrase,
                                onRestoreBuiltIns = viewModel::restoreBuiltInPhrases,
                            )
                        }

                        AppDestination.SettingsHub -> NavEntry(destination, metadata = paneOf(destination)) {
                            val top = backStack.lastOrNull()
                            SettingsHubScreen(
                                state = latestState.value,
                                prayer = prayerState,
                                alerts = prayerAlerts,
                                calendarText = calendarText,
                                selected = top?.takeIf { it != destination && underHub(it) }?.settingsArea(),
                                onOpen = ::openSettingsArea,
                                onBack = ::closeSettings,
                            )
                        }

                        AppDestination.AppearanceSettings -> NavEntry(destination, metadata = paneOf(destination)) {
                            AppearanceSettingsScreen(
                                state = latestState.value,
                                onBack = sectionBack(destination),
                                onOpenAllSettings = allSettingsFor(destination),
                                onSetThemeMode = viewModel::setThemeMode,
                                onSetArabicFontStyle = viewModel::setArabicFontStyle,
                                onSetDynamicColor = viewModel::setDynamicColor,
                            )
                        }

                        is AppDestination.DhikrSettings -> NavEntry(destination, metadata = paneOf(destination)) {
                            DhikrSettingsScreen(
                                state = latestState.value,
                                initialTab = destination.tab,
                                onBack = sectionBack(destination),
                                onOpenAllSettings = allSettingsFor(destination),
                                onSetShowDiacritics = viewModel::setShowDiacritics,
                                onSetTextScale = viewModel::setTextScale,
                                onSetShowReference = viewModel::setShowReferenceByDefault,
                                onSetAutoAdvance = viewModel::setAutoAdvanceDhikrEnabled,
                                onSetTasbihTextScale = viewModel::setTasbihTextScale,
                                onSetHaptics = viewModel::setHaptics,
                                onSetTasbihSoundEnabled = viewModel::setTasbihCompletionSoundEnabled,
                                onSetReaderSoundEnabled = viewModel::setDhikrCompletionSoundEnabled,
                                onSetSound = viewModel::setCompletionSound,
                                onSetVolume = viewModel::setCompletionSoundVolume,
                                onSetTasbihDailyReset = viewModel::setTasbihDailyReset,
                                onSetAdhkarDailyReset = viewModel::setAdhkarDailyReset,
                                onSetDailyResetTime = viewModel::setDailyResetTime,
                            )
                        }

                        AppDestination.WidgetSettings -> NavEntry(destination, metadata = paneOf(destination)) {
                            WidgetSettingsScreen(
                                schedule = prayerState?.schedule,
                                calendarText = calendarText,
                                onBack = sectionBack(destination),
                                onOpenAllSettings = allSettingsFor(destination),
                                onOpenWidgetStyle = { backStack.add(AppDestination.PrayerWidgetStyle(it)) },
                                onOpenCalendarSettings = { backStack.add(AppDestination.CalendarSettings) },
                            )
                        }

                        AppDestination.WallClock -> NavEntry(destination) {
                            com.sakinah.tasbih.ui.wallclock.WallClock(
                                window = activity?.window,
                                arabicFontStyle = latestState.value.arabicFontStyle,
                                onExit = ::navigateBack,
                            )
                        }

                        AppDestination.Achievements -> NavEntry(destination) {
                            val analytics by viewModel.activityAnalytics.collectAsStateWithLifecycle()
                            analytics?.let {
                                AchievementsScreen(
                                    analytics = it,
                                    onBack = ::navigateBack,
                                )
                            }
                        }

                        AppDestination.About -> NavEntry(destination, metadata = paneOf(destination)) {
                            AboutScreen(onBack = sectionBack(destination))
                        }

                        is AppDestination.Calendar -> NavEntry(destination) {
                            calendarText?.let { text ->
                                val maghrib = prayerState?.schedule?.day(today)?.get(com.sakinah.tasbih.prayer.Prayer.MAGHRIB)?.toInstant()
                                CalendarScreen(
                                    text = text,
                                    today = today,
                                    hijriToday = com.sakinah.tasbih.calendar.hijriDayFor(today, java.time.Instant.now(), maghrib, text.settings.hijriDayFromMaghrib),
                                    startDate = destination.startEpochDay?.let(LocalDate::ofEpochDay) ?: today,
                                    jump = calendarJump,
                                    onJumpHandled = calendarViewModel::jumpHandled,
                                    onSetPrimary = calendarViewModel::setPrimary,
                                    onCorrect = calendarViewModel::setCorrection,
                                    onOpenOccasions = { backStack.add(AppDestination.CalendarOccasions) },
                                    onOpenConverter = { backStack.add(AppDestination.CalendarConverter) },
                                    onOpenSettings = { backStack.add(AppDestination.CalendarSettings) },
                                    onBack = backFor(destination),
                                    agenda = calendarAgenda,
                                    onVisibleMonth = calendarViewModel::loadAgenda,
                                    onSetAgenda = { calendarViewModel.setAgendaEnabled(it) },
                                    // Tasks of one day or of some days only; the daily ones would fill every day.
                                    wirdOn = { date ->
                                        wirdState?.tasks.orEmpty()
                                            .filter { it.repeat != com.sakinah.tasbih.wird.WirdRepeat.DAILY }
                                            .filter { com.sakinah.tasbih.wird.WirdPlanner.occursOn(it, date, text.calendar) }
                                            .map { it.title }
                                    },
                                    onAddWird = { date -> openWird(date) },
                                    catalog = state.catalog.takeIf { it.collections.isNotEmpty() },
                                    showDiacritics = state.showDiacritics,
                                )
                            }
                        }

                        AppDestination.CalendarOccasions -> NavEntry(destination) {
                            calendarText?.let { text ->
                                OccasionsScreen(
                                    text = text,
                                    today = today,
                                    onShowDate = { date ->
                                        // Back to the month view, moved to the occasion's month.
                                        if (backStack.getOrNull(backStack.lastIndex - 1) is AppDestination.Calendar) {
                                            calendarViewModel.showDate(date)
                                            navigateBack()
                                        } else {
                                            backStack.removeAt(backStack.lastIndex)
                                            openCalendar(date)
                                        }
                                    },
                                    onAddPersonal = calendarViewModel::addPersonalOccasion,
                                    onRemovePersonal = calendarViewModel::removePersonalOccasion,
                                    onBack = ::navigateBack,
                                )
                            }
                        }

                        AppDestination.CalendarConverter -> NavEntry(destination) {
                            calendarText?.let { text ->
                                ConverterScreen(text = text, today = today, onBack = ::navigateBack)
                            }
                        }

                        AppDestination.Prayer -> NavEntry(destination) {
                            prayerState?.let { state ->
                                PrayerTimesScreen(
                                    state = state,
                                    calendarText = calendarText,
                                    onChoosePlace = { backStack.add(AppDestination.PrayerLocation) },
                                    onOpenQibla = { backStack.add(AppDestination.Qibla) },
                                    onOpenSettings = { backStack.add(AppDestination.PrayerOptions) },
                                    onBack = backFor(destination),
                                    alerts = prayerAlerts,
                                    onOpenAlerts = { backStack.add(AppDestination.PrayerAlerts) },
                                    onOpenMonth = { backStack.add(AppDestination.PrayerMonth) },
                                )
                            }
                        }

                        AppDestination.PrayerMonth -> NavEntry(destination) {
                            val schedule = prayerState?.schedule
                            val text = calendarText
                            if (schedule != null && text != null) {
                                PrayerMonthScreen(schedule = schedule, calendarText = text, onBack = ::navigateBack)
                            }
                        }

                        AppDestination.PrayerLocation -> NavEntry(destination, metadata = paneOf(destination)) {
                            PlaceScreen(
                                current = prayerState?.settings?.place,
                                search = placeSearch,
                                onSearch = prayerViewModel::search,
                                onChoose = prayerViewModel::choose,
                                onUseDeviceLocation = prayerViewModel::useDeviceLocation,
                                followDevice = prayerState?.settings?.followDevice ?: true,
                                onFollowDevice = prayerViewModel::setFollowDevice,
                                onRename = prayerViewModel::renamePlace,
                                onBack = sectionBack(destination),
                            )
                        }

                        AppDestination.PrayerOptions -> NavEntry(destination, metadata = paneOf(destination)) {
                            prayerState?.let { state ->
                                PrayerSettingsScreen(
                                    state = state,
                                    viewModel = prayerViewModel,
                                    onBack = sectionBack(destination),
                                    onOpenAllSettings = allSettingsFor(destination),
                                )
                            }
                        }

                        is AppDestination.PrayerWidgetStyle -> NavEntry(destination) {
                            com.sakinah.tasbih.ui.prayer.PrayerWidgetStyleScreen(
                                appWidgetId = destination.appWidgetId,
                                schedule = prayerState?.schedule,
                                calendarText = calendarText,
                                onBack = {
                                    widgetStyleOnNext = false
                                    navigateBack()
                                },
                                startOnNext = widgetStyleOnNext,
                            )
                        }

                        AppDestination.PrayerAlerts -> NavEntry(destination, metadata = paneOf(destination)) {
                            prayerAlerts?.let { alerts ->
                                AlertSettingsScreen(
                                    alerts = alerts,
                                    viewModel = prayerViewModel,
                                    onBack = sectionBack(destination),
                                    onOpenAllSettings = allSettingsFor(destination),
                                )
                            }
                        }

                        AppDestination.Qibla -> NavEntry(destination) {
                            QiblaScreen(
                                schedule = prayerState?.schedule,
                                satellite = prayerState?.settings?.qiblaSatellite ?: false,
                                onSatellite = prayerViewModel::setQiblaSatellite,
                                onChoosePlace = { backStack.add(AppDestination.PrayerLocation) },
                                onBack = ::navigateBack,
                            )
                        }

                        AppDestination.CalendarSettings -> NavEntry(destination, metadata = paneOf(destination)) {
                            calendarText?.let { text ->
                                CalendarSettingsScreen(
                                    text = text,
                                    viewModel = calendarViewModel,
                                    onBack = sectionBack(destination),
                                    onOpenAllSettings = allSettingsFor(destination),
                                )
                            }
                        }

                        is AppDestination.Reader -> NavEntry(destination) {
                            ReaderScreen(
                                state = latestState.value,
                                collectionId = destination.collectionId,
                                reviewCompleted = destination.reviewCompleted,
                                onUndo = { viewModel.undoDhikr(destination.collectionId) },
                                onEntryVisible = viewModel::recordVisitedEntry,
                                isFocusMode = isReaderFocusMode,
                                onFocusModeChange = { isReaderFocusMode = it },
                                onBack = ::navigateBack,
                                onIncrement = { viewModel.incrementDhikr(destination.collectionId) },
                                onAdvance = { viewModel.advanceDhikr(destination.collectionId) },
                                onNavigateDhikr = { direction ->
                                    viewModel.navigateDhikr(destination.collectionId, direction)
                                },
                                onRestart = { viewModel.restartCollection(destination.collectionId) },
                                onToggleFavorite = viewModel::toggleFavorite,
                                onAddToTasbih = viewModel::addEntryToTasbih,
                                onSetShowReferenceByDefault = viewModel::setShowReferenceByDefault,
                                onSetTextScale = viewModel::setTextScale,
                                onSetDhikrCompletionSoundEnabled = viewModel::setDhikrCompletionSoundEnabled,
                                onSetAutoAdvanceDhikrEnabled = viewModel::setAutoAdvanceDhikrEnabled,
                                schedule = prayerState?.schedule,
                                calendarText = calendarText,
                            )
                        }

                        else -> error("Unknown destination: $destination")
                    }
                },
                    )
                }
            }
        }
    }
}

/** What the app was opened to show, for example by a tap on a calendar widget. */
sealed interface AppOpenRequest {
    data class Calendar(val date: LocalDate, val showOccasions: Boolean = false) : AppOpenRequest
    data object Prayer : AppOpenRequest
    data object Qibla : AppOpenRequest

    /** The calendar's settings, from a calendar widget's own «customise». */
    data object CalendarSettings : AppOpenRequest

    /** The widgets' customisation, from a widget's own «customise», on the widget it came from. */
    data class WidgetStyle(val next: Boolean, val appWidgetId: Int? = null) : AppOpenRequest

    /** The wird, from its widget or a reminder, on [collectionId]'s adhkar when the task is their reading. */
    data class Wird(val collectionId: String? = null) : AppOpenRequest

    /** The wall clock, from its shortcut on the launcher. */
    data object WallClock : AppOpenRequest

    /** The day, the adhkar and the tasbih tabs, asked for by another app such as Natlu. */
    data object Today : AppOpenRequest
    data object Adhkar : AppOpenRequest
    data object Tasbih : AppOpenRequest
}

/** Every calendar page belongs to the calendar tab, whichever month it opened on. */
private val CalendarTab = AppDestination.Calendar()

/** The page each section of the settings opens. */
private fun SettingsArea.destination(): AppDestination = when (this) {
    SettingsArea.APPEARANCE -> AppDestination.AppearanceSettings
    SettingsArea.LOCATION -> AppDestination.PrayerLocation
    SettingsArea.PRAYER -> AppDestination.PrayerOptions
    SettingsArea.ALERTS -> AppDestination.PrayerAlerts
    SettingsArea.CALENDAR -> AppDestination.CalendarSettings
    SettingsArea.DHIKR -> AppDestination.DhikrSettings()
    SettingsArea.WIDGETS -> AppDestination.WidgetSettings
    SettingsArea.ABOUT -> AppDestination.About
}

/** The section of the settings a page is, if it is one. */
private fun AppDestination.settingsArea(): SettingsArea? = when (this) {
    AppDestination.AppearanceSettings -> SettingsArea.APPEARANCE
    AppDestination.PrayerLocation -> SettingsArea.LOCATION
    AppDestination.PrayerOptions -> SettingsArea.PRAYER
    AppDestination.PrayerAlerts -> SettingsArea.ALERTS
    AppDestination.CalendarSettings -> SettingsArea.CALENDAR
    is AppDestination.DhikrSettings -> SettingsArea.DHIKR
    AppDestination.WidgetSettings -> SettingsArea.WIDGETS
    AppDestination.About -> SettingsArea.ABOUT
    else -> null
}

private fun Any?.topLevelDestination(): AppDestination? = when (this) {
    AppDestination.Home -> AppDestination.Home
    AppDestination.Prayer -> AppDestination.Prayer
    is AppDestination.Calendar -> CalendarTab
    AppDestination.Library -> AppDestination.Library
    AppDestination.Tasbih -> AppDestination.Tasbih
    else -> null
}

/**
 * The bottom bar since November 20, 2026: the day, prayer and the calendar first, then the
 * adhkar and the tasbih, which the user wanted a tap away. The «more» tab went on November 23,
 * 2026, when each tab took its own settings behind a gear on its page; since November 28, 2026
 * each gear opens its own section of one settings tree.
 */
private data class AppTab(
    val destination: AppDestination,
    val symbol: IslamicNavSymbol,
    @androidx.annotation.StringRes val label: Int,
    val tag: String,
)

private val AppTabs = listOf(
    AppTab(AppDestination.Home, IslamicNavSymbol.Mihrab, R.string.home, "nav_home"),
    AppTab(AppDestination.Prayer, IslamicNavSymbol.Dome, R.string.nav_prayer, "nav_prayer"),
    AppTab(CalendarTab, IslamicNavSymbol.Calendar, R.string.cal_title, "nav_calendar"),
    AppTab(AppDestination.Library, IslamicNavSymbol.Manuscript, R.string.nav_adhkar, "nav_library"),
    AppTab(AppDestination.Tasbih, IslamicNavSymbol.Tasbih, R.string.my_tasbih, "nav_tasbih"),
)

@Composable
private fun AppNavigationBar(
    selected: AppDestination,
    onNavigate: (AppDestination) -> Unit,
) {
    val itemColors = NavigationBarItemDefaults.colors(
        selectedIconColor = MaterialTheme.colorScheme.primary,
        selectedTextColor = MaterialTheme.colorScheme.primary,
        indicatorColor = androidx.compose.ui.graphics.Color.Transparent,
        unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
        unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    val dividerColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
    val navigationContainer = MaterialTheme.colorScheme.surfaceContainerLow

    NavigationBar(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("app_navigation_bar")
            .drawBehind {
                drawLine(
                    color = dividerColor,
                    start = Offset(0f, 0f),
                    end = Offset(size.width, 0f),
                    strokeWidth = 1.dp.toPx(),
                )
            },
        containerColor = navigationContainer,
        tonalElevation = 0.dp,
    ) {
        AppTabs.forEach { tab ->
            NavigationBarItem(
                modifier = Modifier.testTag(tab.tag),
                selected = selected == tab.destination,
                onClick = { onNavigate(tab.destination) },
                icon = { IslamicNavigationIcon(symbol = tab.symbol, selected = selected == tab.destination) },
                label = { IslamicNavigationLabel(tab.label) },
                colors = itemColors,
            )
        }
    }
}

@Composable
private fun AppNavigationRail(
    selected: AppDestination,
    onNavigate: (AppDestination) -> Unit,
    compact: Boolean,
) {
    val itemColors = NavigationRailItemDefaults.colors(
        selectedIconColor = MaterialTheme.colorScheme.primary,
        selectedTextColor = MaterialTheme.colorScheme.primary,
        indicatorColor = MaterialTheme.colorScheme.primaryContainer,
        unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
        unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    NavigationRail(
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        windowInsets = WindowInsets(0, 0, 0, 0),
        header = if (compact) null else { {
            AnaaAppIcon(
                modifier = Modifier
                    .padding(vertical = 14.dp)
                    .size(44.dp),
            )
        } },
    ) {
        AppTabs.forEach { tab ->
            val label = stringResource(tab.label)
            NavigationRailItem(
                modifier = Modifier.testTag(tab.tag).semantics { contentDescription = label },
                selected = selected == tab.destination,
                onClick = { onNavigate(tab.destination) },
                icon = { IslamicNavigationIcon(symbol = tab.symbol, selected = selected == tab.destination) },
                label = if (compact) null else { { IslamicNavigationLabel(tab.label) } },
                colors = itemColors,
            )
        }
    }
}

@Composable
private fun IslamicNavigationLabel(labelRes: Int) {
    Text(
        text = stringResource(labelRes),
        style = MaterialTheme.typography.labelMedium,
    )
}
