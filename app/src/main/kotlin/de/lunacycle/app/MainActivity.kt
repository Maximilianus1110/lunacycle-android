package de.lunacycle.app

import android.os.Bundle
import android.view.WindowManager
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Insights
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ProcessLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import de.lunacycle.app.navigation.AppRoute
import de.lunacycle.app.ui.components.DailyLogSheet
import de.lunacycle.app.ui.components.LockOverlay
import de.lunacycle.app.ui.screens.calendar.CalendarScreen
import de.lunacycle.app.ui.screens.history.HistoryScreen
import de.lunacycle.app.ui.screens.insights.InsightsScreen
import de.lunacycle.app.ui.screens.knowledge.KnowledgeScreen
import de.lunacycle.app.ui.screens.onboarding.OnboardingScreen
import de.lunacycle.app.ui.screens.settings.SettingsScreen
import de.lunacycle.app.ui.screens.today.TodayScreen
import de.lunacycle.app.ui.state.LunaCycleViewModel
import de.lunacycle.app.ui.test.TestTags
import de.lunacycle.app.ui.theme.LocalLunaCycleColors
import de.lunacycle.app.ui.theme.LunaCycleTheme
import de.lunacycle.core.domain.model.ThemeMode
import java.time.LocalDate
import kotlinx.coroutines.launch

class MainActivity : AppCompatActivity() {

    private val viewModel: LunaCycleViewModel by viewModels {
        LunaCycleViewModel.Factory((application as LunaCycleApp).dependencies)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            val isLocked by viewModel.isLocked.collectAsStateWithLifecycle()
            val discreetRevealed by viewModel.discreetTemporarilyRevealed.collectAsStateWithLifecycle()

            // Sync FLAG_SECURE dynamically (F48)
            val flagSecure = uiState.settings.securitySettings.flagSecureEnabled
            LaunchedEffect(flagSecure) {
                if (flagSecure) {
                    window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
                } else {
                    window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
                }
            }

            // ProcessLifecycleOwner observer for PIN lock timeout (F47, E18)
            DisposableEffect(this) {
                val observer = object : DefaultLifecycleObserver {
                    override fun onStop(owner: LifecycleOwner) {
                        if (!isChangingConfigurations) {
                            viewModel.onAppBackgrounded()
                        }
                    }

                    override fun onStart(owner: LifecycleOwner) {
                        viewModel.refreshClock()
                        viewModel.onAppForegrounded()
                    }
                }
                val processLifecycle = ProcessLifecycleOwner.get().lifecycle
                processLifecycle.addObserver(observer)
                onDispose {
                    processLifecycle.removeObserver(observer)
                }
            }

            val darkTheme = when (uiState.settings.themeMode) {
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }

            LunaCycleTheme(
                darkTheme = darkTheme,
                dynamicColor = uiState.settings.dynamicColorEnabled,
            ) {
                LunaCycleAppShell(
                    viewModel = viewModel,
                    isLocked = isLocked,
                    discreetRevealed = discreetRevealed,
                    onRequestBiometric = { showBiometricPrompt() },
                )
            }
        }
    }

    private fun showBiometricPrompt() {
        val executor = ContextCompat.getMainExecutor(this)
        val callback = object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                viewModel.unlockWithBiometric()
            }
        }
        val prompt = BiometricPrompt(this, executor, callback)
        val promptInfo = BiometricPrompt.PromptInfo.Builder()
            .setTitle(getString(R.string.lock_title))
            .setSubtitle(getString(R.string.lock_biometric_btn))
            .setNegativeButtonText(getString(R.string.action_cancel))
            .build()
        prompt.authenticate(promptInfo)
    }
}

@Composable
private fun LunaCycleAppShell(
    viewModel: LunaCycleViewModel,
    isLocked: Boolean,
    discreetRevealed: Boolean,
    onRequestBiometric: () -> Unit,
) {
    val context = LocalContext.current
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    var dailyLogTargetDate by remember { mutableStateOf<LocalDate?>(null) }

    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = backStackEntry?.destination
    val isTopLevelTab = currentDestination?.let { dest ->
        dest.hasRoute<AppRoute.Today>() ||
            dest.hasRoute<AppRoute.Calendar>() ||
            dest.hasRoute<AppRoute.Insights>() ||
            dest.hasRoute<AppRoute.Settings>()
    } == true

    LaunchedEffect(state.settingsLoaded, state.settings.onboardingCompleted) {
        if (!state.settingsLoaded) return@LaunchedEffect
        val onOnboarding = currentDestination?.hasRoute<AppRoute.Onboarding>() == true
        if (!state.settings.onboardingCompleted && !onOnboarding) {
            navController.navigate(AppRoute.Onboarding) {
                popUpTo(0) { inclusive = true }
            }
        } else if (state.settings.onboardingCompleted && onOnboarding) {
            navController.navigate(AppRoute.Today) {
                popUpTo(0) { inclusive = true }
            }
        }
    }

    val periodStartedMsg = stringResource(R.string.today_quick_period_started_msg)
    val periodRemovedMsg = stringResource(R.string.today_quick_period_removed_msg)
    val undoLabel = stringResource(R.string.action_undo)

    Box(modifier = Modifier.fillMaxSize()) {
        if (!state.settingsLoaded) {
            return@Box
        }
        Scaffold(
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            bottomBar = {
                if (state.settings.onboardingCompleted && isTopLevelTab) {
                    NavigationBar(
                        containerColor = LocalLunaCycleColors.current.paperCard,
                        tonalElevation = 0.dp,
                    ) {
                        val navItemColors = NavigationBarItemDefaults.colors(
                            selectedIconColor = MaterialTheme.colorScheme.primary,
                            selectedTextColor = MaterialTheme.colorScheme.primary,
                            indicatorColor = LocalLunaCycleColors.current.periodSoft,
                            unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        NavigationBarItem(
                            selected = currentDestination.hasRoute<AppRoute.Today>(),
                            onClick = {
                                navController.navigate(AppRoute.Today) {
                                    popUpTo<AppRoute.Today> { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            icon = { Icon(Icons.Default.Home, contentDescription = null) },
                            label = { Text(stringResource(R.string.nav_today)) },
                            colors = navItemColors,
                            modifier = Modifier.testTag(TestTags.NAV_TODAY),
                        )
                        NavigationBarItem(
                            selected = currentDestination.hasRoute<AppRoute.Calendar>(),
                            onClick = {
                                navController.navigate(AppRoute.Calendar) {
                                    popUpTo<AppRoute.Today> { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            icon = { Icon(Icons.Default.CalendarMonth, contentDescription = null) },
                            label = { Text(stringResource(R.string.nav_calendar)) },
                            colors = navItemColors,
                            modifier = Modifier.testTag(TestTags.NAV_CALENDAR),
                        )
                        NavigationBarItem(
                            selected = currentDestination.hasRoute<AppRoute.Insights>(),
                            onClick = {
                                navController.navigate(AppRoute.Insights) {
                                    popUpTo<AppRoute.Today> { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            icon = { Icon(Icons.Default.Insights, contentDescription = null) },
                            label = { Text(stringResource(R.string.nav_insights)) },
                            colors = navItemColors,
                            modifier = Modifier.testTag(TestTags.NAV_INSIGHTS),
                        )
                        NavigationBarItem(
                            selected = currentDestination.hasRoute<AppRoute.Settings>(),
                            onClick = {
                                navController.navigate(AppRoute.Settings) {
                                    popUpTo<AppRoute.Today> { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            icon = { Icon(Icons.Default.Settings, contentDescription = null) },
                            label = { Text(stringResource(R.string.nav_settings)) },
                            colors = navItemColors,
                            modifier = Modifier.testTag(TestTags.NAV_SETTINGS),
                        )
                    }
                }
            },
        ) { innerPadding ->
            val startDestination: AppRoute = if (state.settings.onboardingCompleted) {
                AppRoute.Today
            } else {
                AppRoute.Onboarding
            }

            NavHost(
                navController = navController,
                startDestination = startDestination,
                modifier = Modifier.padding(innerPadding),
            ) {
                composable<AppRoute.Onboarding> {
                    OnboardingScreen(
                        today = state.today,
                        initialLanguage = state.settings.appLanguage,
                        onSelectLanguageImmediate = { lang -> viewModel.setLanguage(lang) },
                        onComplete = { goal, lastPeriod, cycleLen, periodLen, lutealLen, lang, rem ->
                            scope.launch {
                                viewModel.completeOnboarding(
                                    goal = goal,
                                    lastPeriodStart = lastPeriod,
                                    cycleLengthDays = cycleLen,
                                    periodLengthDays = periodLen,
                                    lutealPhaseDays = lutealLen,
                                    language = lang,
                                    enablePeriodReminder = rem,
                                )
                            }
                        },
                    )
                }

                composable<AppRoute.Today> {
                    TodayScreen(
                        state = state,
                        discreetTemporarilyRevealed = discreetRevealed,
                        onToggleDiscreetReveal = { viewModel.toggleDiscreetTemporaryReveal() },
                        onToggleDiscreetSetting = {
                            viewModel.resetDiscreetReveal()
                            viewModel.updateSettings {
                                it.copy(
                                    securitySettings = it.securitySettings.copy(
                                        discreetHomeEnabled = !it.securitySettings.discreetHomeEnabled,
                                    ),
                                )
                            }
                        },
                        onQuickPeriodToggle = {
                            scope.launch {
                                val wasBleeding = state.episodes.any { ep ->
                                    val end = ep.endDate ?: state.today
                                    !state.today.isBefore(ep.startDate) && !state.today.isAfter(end)
                                }
                                val snapshot = viewModel.toggleTodayPeriodWithSnapshot()
                                snackbarHostState.currentSnackbarData?.dismiss()
                                val result = snackbarHostState.showSnackbar(
                                    message = if (wasBleeding) periodRemovedMsg else periodStartedMsg,
                                    actionLabel = undoLabel,
                                    duration = SnackbarDuration.Short,
                                )
                                if (result == SnackbarResult.ActionPerformed) {
                                    viewModel.restoreEpisodesSnapshot(snapshot)
                                }
                            }
                        },
                        onOpenTodayLog = { dailyLogTargetDate = state.today },
                        onOpenDailyLogForDate = { date -> dailyLogTargetDate = date },
                        onTogglePeriodDay = { date -> viewModel.togglePeriodDate(date) },
                        onOpenFullCalendar = {
                            navController.navigate(AppRoute.Calendar) {
                                popUpTo<AppRoute.Today> { saveState = true }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                        predictionEngine = viewModel.dependencies.predictionEngine,
                        onDismissInsight = { insightId -> viewModel.dismissInsight(insightId) },
                    )
                }

                composable<AppRoute.Calendar> {
                    CalendarScreen(
                        state = state,
                        cycleCalculator = viewModel.dependencies.cycleCalculator,
                        predictionEngine = viewModel.dependencies.predictionEngine,
                        onTogglePeriodDay = { date -> viewModel.togglePeriodDate(date) },
                        onSavePeriodBatch = { selected, start, end ->
                            viewModel.savePeriodDatesBatch(selected, start, end)
                        },
                        onOpenDailyLog = { date -> dailyLogTargetDate = date },
                    )
                }

                composable<AppRoute.Insights> {
                    InsightsScreen(
                        state = state,
                        onOpenHistory = { navController.navigate(AppRoute.History) },
                    )
                }

                composable<AppRoute.History> {
                    HistoryScreen(
                        state = state,
                        onBack = { navController.popBackStack() },
                        onSaveEpisode = { ep -> viewModel.savePeriodEpisode(ep) },
                        onDeleteEpisode = { id -> viewModel.deletePeriodEpisode(id) },
                        onOpenDailyLog = { date -> dailyLogTargetDate = date },
                    )
                }

                composable<AppRoute.Settings> {
                    SettingsScreen(
                        state = state,
                        onUpdateSettings = { transform -> viewModel.updateSettings(transform) },
                        onSelectLanguage = { lang -> viewModel.setLanguage(lang) },
                        onSetPin = { pin -> viewModel.setPin(pin) },
                        onDisablePin = { viewModel.disablePin() },
                        onExportJson = { out, pass -> viewModel.exportJson(out, pass) },
                        onPreviewBackup = { bytes, pass -> viewModel.previewBackup(bytes, pass) },
                        onImportBackup = { bytes, mode, pass -> viewModel.importBackup(bytes, mode, pass) },
                        onExportCsv = { out -> viewModel.exportCsv(out) },
                        onOpenKnowledge = { navController.navigate(AppRoute.Knowledge) },
                        onResetAllData = {
                            viewModel.resetAllData()
                        },
                        onShowMessage = { msg ->
                            scope.launch {
                                snackbarHostState.showSnackbar(msg)
                            }
                        },
                    )
                }

                composable<AppRoute.Knowledge> {
                    KnowledgeScreen(
                        onBack = { navController.popBackStack() },
                    )
                }
            }
        }

        dailyLogTargetDate?.let { date ->
            val existing = state.dailyLogs.firstOrNull { it.date == date }
            val yesterday = state.dailyLogs.firstOrNull { it.date == date.minusDays(1) }
            DailyLogSheet(
                date = date,
                existingLog = existing,
                yesterdayLog = yesterday,
                showFertilityFieldsDefault = state.settings.showFertilityFields,
                temperatureUnit = state.settings.temperatureUnit,
                onDismiss = { dailyLogTargetDate = null },
                onSave = { log ->
                    viewModel.saveDailyLog(log)
                    dailyLogTargetDate = null
                },
                onDelete = { d ->
                    viewModel.deleteDailyLog(d)
                    dailyLogTargetDate = null
                },
            )
        }

        if (isLocked) {
            val biometricEnabledAndAvailable = state.settings.securitySettings.biometricEnabled &&
                BiometricManager.from(context).canAuthenticate(
                    BiometricManager.Authenticators.BIOMETRIC_STRONG or
                        BiometricManager.Authenticators.BIOMETRIC_WEAK,
                ) == BiometricManager.BIOMETRIC_SUCCESS
            LockOverlay(
                biometricAvailableAndEnabled = biometricEnabledAndAvailable,
                onSubmitPin = { pin -> viewModel.unlockWithPin(pin) },
                onRequestBiometric = onRequestBiometric,
            )
        }
    }
}
