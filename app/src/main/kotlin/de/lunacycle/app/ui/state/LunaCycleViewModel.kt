package de.lunacycle.app.ui.state

import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import de.lunacycle.app.di.AppDependencies
import de.lunacycle.core.data.repository.BackupExportResult
import de.lunacycle.core.data.repository.BackupImportResult
import de.lunacycle.core.data.repository.BackupPreviewResult
import de.lunacycle.core.data.repository.CsvExportResult
import de.lunacycle.core.data.repository.ImportMode
import de.lunacycle.core.data.security.PinSetResult
import de.lunacycle.core.data.security.PinUnlockResult
import de.lunacycle.core.domain.engine.DateValidator
import de.lunacycle.core.domain.engine.ValidationResult
import de.lunacycle.core.domain.model.AppLanguage
import de.lunacycle.core.domain.model.CyclePrediction
import de.lunacycle.core.domain.model.DailyLog
import de.lunacycle.core.domain.model.PeriodEpisode
import de.lunacycle.core.domain.model.TrackingGoal
import de.lunacycle.core.domain.model.UserSettings
import java.io.ByteArrayInputStream
import java.io.InputStream
import java.io.OutputStream
import java.time.LocalDate
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class LunaCycleUiState(
    val settings: UserSettings = UserSettings(),
    val episodes: List<PeriodEpisode> = emptyList(),
    val dailyLogs: List<DailyLog> = emptyList(),
    val prediction: CyclePrediction = CyclePrediction(),
    val today: LocalDate = LocalDate.now(),
    val settingsLoaded: Boolean = false,
)

class LunaCycleViewModel(
    val dependencies: AppDependencies,
) : ViewModel() {

    private val _todayOverride = MutableStateFlow(dependencies.clockProvider.today())
    private val _settingsLoaded = MutableStateFlow(false)

    val isLocked: StateFlow<Boolean> = dependencies.pinSecurityManager.isLocked

    private val _discreetTemporarilyRevealed = MutableStateFlow(false)
    val discreetTemporarilyRevealed: StateFlow<Boolean> = _discreetTemporarilyRevealed.asStateFlow()

    val uiState: StateFlow<LunaCycleUiState> = combine(
        dependencies.settingsRepository.observeSettings().map {
            _settingsLoaded.value = true
            it
        },
        dependencies.cycleRepository.observeEpisodes(),
        dependencies.cycleRepository.observeDailyLogs(),
        _todayOverride,
    ) { settings, episodes, dailyLogs, _ ->
        val today = dependencies.clockProvider.today()
        val prediction = dependencies.predictionEngine.predict(
            episodes = episodes,
            dailyLogs = dailyLogs,
            settings = settings,
            today = today,
        )
        LunaCycleUiState(
            settings = settings,
            episodes = episodes,
            dailyLogs = dailyLogs,
            prediction = prediction,
            today = today,
            settingsLoaded = true,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = LunaCycleUiState(today = dependencies.clockProvider.today()),
    )

    init {
        viewModelScope.launch {
            uiState
                .map { state -> state.settings to state.prediction }
                .distinctUntilChanged()
                .collect { (settings, prediction) ->
                    if (settings.onboardingCompleted) {
                        runCatching {
                            dependencies.reminderScheduler.reconcileReminders(settings, prediction)
                        }
                    }
                }
        }
    }

    fun refreshClock() {
        _todayOverride.value = dependencies.clockProvider.today()
    }

    fun toggleDiscreetTemporaryReveal() {
        _discreetTemporarilyRevealed.value = !_discreetTemporarilyRevealed.value
    }

    fun resetDiscreetReveal() {
        _discreetTemporarilyRevealed.value = false
    }

    suspend fun completeOnboarding(
        goal: TrackingGoal,
        lastPeriodStart: LocalDate?,
        cycleLengthDays: Int,
        periodLengthDays: Int,
        lutealPhaseDays: Int,
        language: AppLanguage,
        enablePeriodReminder: Boolean,
    ) {
        val today = dependencies.clockProvider.today()
        if (lastPeriodStart != null && !lastPeriodStart.isAfter(today)) {
            val defaultPeriod = DateValidator.clampPeriodLength(periodLengthDays)
            val candidateEnd = lastPeriodStart.plusDays((defaultPeriod - 1).toLong())
            val boundedEnd = if (candidateEnd.isAfter(today)) null else candidateEnd
            dependencies.cycleRepository.upsertPeriodEpisode(
                PeriodEpisode(
                    startDate = lastPeriodStart,
                    endDate = boundedEnd,
                ),
            )
        }

        val showFertility = goal != TrackingGoal.GENERAL_CYCLE
        dependencies.settingsRepository.updateSettings { current ->
            current.copy(
                onboardingCompleted = true,
                disclaimerAccepted = true,
                trackingGoal = goal,
                defaultCycleLengthDays = DateValidator.clampCycleLength(cycleLengthDays),
                defaultPeriodLengthDays = DateValidator.clampPeriodLength(periodLengthDays),
                defaultLutealPhaseDays = DateValidator.clampLutealPhase(lutealPhaseDays),
                showFertilityFields = showFertility,
                appLanguage = language,
                reminderSettings = current.reminderSettings.copy(
                    periodReminderEnabled = enablePeriodReminder,
                ),
            )
        }
        applyAppLanguage(language)
    }

    fun applyAppLanguage(language: AppLanguage) {
        val locales = when (language) {
            AppLanguage.SYSTEM -> LocaleListCompat.getEmptyLocaleList()
            AppLanguage.GERMAN -> LocaleListCompat.forLanguageTags("de")
            AppLanguage.ENGLISH -> LocaleListCompat.forLanguageTags("en")
        }
        AppCompatDelegate.setApplicationLocales(locales)
    }

    fun updateSettings(transform: (UserSettings) -> UserSettings) {
        viewModelScope.launch {
            dependencies.settingsRepository.updateSettings(transform)
        }
    }

    fun setLanguage(language: AppLanguage) {
        applyAppLanguage(language)
        viewModelScope.launch {
            dependencies.settingsRepository.updateSettings { it.copy(appLanguage = language) }
        }
    }

    fun dismissInsight(insightId: String) {
        updateSettings { it.copy(dismissedInsightIds = it.dismissedInsightIds + insightId) }
    }

    suspend fun toggleTodayPeriodWithSnapshot(): List<PeriodEpisode> {
        val snapshot = uiState.value.episodes
        val today = dependencies.clockProvider.today()
        val defaultDays = uiState.value.settings.defaultPeriodLengthDays
        dependencies.cycleRepository.togglePeriodDay(today, defaultDays)
        return snapshot
    }

    suspend fun restoreEpisodesSnapshot(snapshot: List<PeriodEpisode>) {
        val existing = uiState.value.episodes
        existing.forEach { dependencies.cycleRepository.deletePeriodEpisode(it.id) }
        snapshot.forEach { ep ->
            dependencies.cycleRepository.upsertPeriodEpisode(ep.copy(id = 0L))
        }
    }

    fun togglePeriodDate(date: LocalDate) {
        viewModelScope.launch {
            dependencies.cycleRepository.togglePeriodDay(
                date = date,
                defaultDurationDays = uiState.value.settings.defaultPeriodLengthDays,
            )
        }
    }

    fun savePeriodDatesBatch(
        selectedDates: Set<LocalDate>,
        rangeStart: LocalDate,
        rangeEnd: LocalDate,
    ) {
        viewModelScope.launch {
            dependencies.cycleRepository.savePeriodDatesBatch(
                selectedPeriodDates = selectedDates,
                rangeStart = rangeStart,
                rangeEnd = rangeEnd,
            )
        }
    }

    suspend fun savePeriodEpisode(episode: PeriodEpisode): ValidationResult {
        val validation = DateValidator.validatePeriodRange(
            startDate = episode.startDate,
            endDate = episode.endDate,
            today = dependencies.clockProvider.today(),
        )
        if (validation is ValidationResult.Valid) {
            dependencies.cycleRepository.upsertPeriodEpisode(episode)
        }
        return validation
    }

    fun deletePeriodEpisode(id: Long) {
        viewModelScope.launch {
            dependencies.cycleRepository.deletePeriodEpisode(id)
        }
    }

    fun saveDailyLog(log: DailyLog) {
        viewModelScope.launch {
            dependencies.cycleRepository.saveDailyLog(log)
        }
    }

    fun deleteDailyLog(date: LocalDate) {
        viewModelScope.launch {
            dependencies.cycleRepository.deleteDailyLog(date)
        }
    }

    fun setPin(pin: String): PinSetResult {
        val res = dependencies.pinSecurityManager.setPin(pin)
        if (res is PinSetResult.Success) {
            updateSettings {
                it.copy(securitySettings = it.securitySettings.copy(pinEnabled = true))
            }
        }
        return res
    }

    fun disablePin() {
        dependencies.pinSecurityManager.clearPin()
        updateSettings {
            it.copy(
                securitySettings = it.securitySettings.copy(
                    pinEnabled = false,
                    biometricEnabled = false,
                ),
            )
        }
    }

    fun unlockWithPin(pin: String): PinUnlockResult =
        dependencies.pinSecurityManager.unlockWithPin(pin)

    fun unlockWithBiometric() {
        dependencies.pinSecurityManager.unlockWithBiometric()
    }

    fun onAppBackgrounded() {
        dependencies.pinSecurityManager.onBackgrounded()
    }

    fun onAppForegrounded() {
        val timeout = uiState.value.settings.securitySettings.lockTimeout
        dependencies.pinSecurityManager.onForegrounded(timeout)
    }

    suspend fun exportJson(outputStream: OutputStream, passphrase: String?): BackupExportResult =
        dependencies.backupManager.exportJson(outputStream, passphrase)

    suspend fun previewBackup(bytes: ByteArray, passphrase: String?): BackupPreviewResult =
        dependencies.backupManager.previewBackup(ByteArrayInputStream(bytes), passphrase)

    suspend fun importBackup(bytes: ByteArray, mode: ImportMode, passphrase: String?): BackupImportResult =
        dependencies.backupManager.importJson(ByteArrayInputStream(bytes), mode, passphrase)

    suspend fun exportCsv(outputStream: OutputStream): CsvExportResult =
        dependencies.backupManager.exportCsv(outputStream)

    suspend fun resetAllData() {
        dependencies.backupManager.resetAllData()
        applyAppLanguage(AppLanguage.SYSTEM)
    }

    class Factory(
        private val dependencies: AppDependencies,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return LunaCycleViewModel(dependencies) as T
        }
    }
}
