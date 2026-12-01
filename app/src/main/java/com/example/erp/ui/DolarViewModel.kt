package com.example.erp.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.erp.data.ApiDolarRepository
import com.example.erp.data.CachedDolarRepository
import com.example.erp.data.DolarQuote
import com.example.erp.data.DolarRepository
import com.example.erp.data.Error
import com.example.erp.data.FileHistoryStore
import com.example.erp.data.QuoteScheduler
import com.example.erp.data.RateHistoryStore
import com.example.erp.data.RateSample
import com.example.erp.data.RateSamplingPolicy
import com.example.erp.data.SourcePreferences
import com.example.erp.data.ThemeMode
import com.example.erp.data.ThemePreferencesImpl
import com.example.erp.data.ThemeRepository
import com.example.erp.data.ThemeRepositoryImpl
import com.example.erp.data.deleteLegacyHistoryFiles
import com.example.erp.data.normalizeFavoriteSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

data class DolarUiState(
    val quotes: List<DolarQuote> = emptyList(),
    val selectedFuente: String = "usd",
    val historial: List<RateSample> = emptyList(),
    val loading: Boolean = true,
    val error: Error? = null,
    val selectedDateRate: RateSample? = null,
    val selectedDateLabel: String? = null,
    val dateLookupDone: Boolean = false,
    val futureQuote: DolarQuote? = null,
    /** Which rate the calculator converts with; see [CalculatorRateSource]. */
    val calcRateSource: CalculatorRateSource = CalculatorRateSource.TODAY,
    /** True when what is on screen came from cache because a refresh failed. */
    val isStale: Boolean = false,
    /** When the shown snapshot was captured, for the staleness notice. */
    val staleSinceEpochMillis: Long? = null,
    /** Which USDT side the calculator converts with; see [UsdtRateMode]. */
    val usdtRateMode: UsdtRateMode = UsdtRateMode.PROMEDIO,
    /** True while a manual USDT-only refresh is in flight. */
    val usdtRefreshing: Boolean = false,
    /** Inline message for a manual USDT refresh that returned nothing. */
    val usdtRefreshError: String? = null
)

/**
 * @JvmOverloads is REQUIRED: the default `viewModel()` factory reflectively
 * looks for an exact `(Application)` constructor; without it the app crashes
 * at runtime with "cannot be constructed".
 */
open class DolarViewModel @JvmOverloads constructor(
    application: Application,
    private val repository: DolarRepository = CachedDolarRepository(ApiDolarRepository(), application),
    private val historyStore: RateHistoryStore = FileHistoryStore(FileHistoryStore.defaultDir(application)),
    private val themeRepository: ThemeRepository = ThemeRepositoryImpl(ThemePreferencesImpl(application)),
    private val sourcePreferences: SourcePreferences = SourcePreferences(application)
) : AndroidViewModel(application) {

    /** One USDT sample per app-open window (flag lives as long as the ViewModel). */
    private var usdtSampledThisSession = false

    /** Raw API quotes before date transformation, for source switching. */
    private var rawApiQuotes: List<DolarQuote> = emptyList()

    /** The source the app opens on; changing it does not follow chip taps. */
    private val _favoriteSource = MutableStateFlow(sourcePreferences.favoriteSource)
    val favoriteSource: StateFlow<String> = _favoriteSource.asStateFlow()

    private val _uiState = MutableStateFlow(DolarUiState(selectedFuente = _favoriteSource.value))
    val uiState: StateFlow<DolarUiState> = _uiState.asStateFlow()

    // Expose theme flows for UI
    val theme = themeRepository.theme
    val themeMode = themeRepository.themeMode
    val dynamicColorEnabled = themeRepository.dynamicColorEnabled
    val highPrecisionScope = themeRepository.highPrecisionScope
    val calculatorSuggestionsEnabled = themeRepository.calculatorSuggestionsEnabled
    val shareAsImageEnabled = themeRepository.shareAsImageEnabled
    val amoledBlackEnabled = themeRepository.amoledBlackEnabled

    init {
        viewModelScope.launch {
            removeLegacyHistoryFiles()
            historyStore.ensureSeeded()
            // Always try to fetch historical data - merge logic handles deduplication.
            // This ensures EUR data is fetched even when USD data already exists.
            historyStore.fetchAndPopulateHistorical()
            QuoteScheduler.scheduleDailyFetch(application)
            QuoteScheduler.scheduleHourlyUsdtFetch(application)
            QuoteScheduler.scheduleUpdateChecks(application)
            load()
        }
    }

    /**
     * Sweeps the pre-unification flat history files out of `filesDir`, once, on
     * every launch.
     *
     * Those files are unreachable now that every reader and writer uses
     * `filesDir/rate_history/`, and they are not recoverable history either:
     * [RateHistoryStore.ensureSeeded] and `fetchAndPopulateHistorical` refill
     * from the API. So they are deleted, not migrated. See
     * [deleteLegacyHistoryFiles] for why that is safe and why the sweep is
     * restricted to the exact file shape.
     *
     * Running before [RateHistoryStore.ensureSeeded] is deliberate: it is cleanup
     * of a directory nothing reads any more, so the order cannot affect seeding.
     *
     * Failure is logged and swallowed. This runs in `init`, on the way to the
     * first frame, and a handful of stale bytes is never worth an app that will
     * not launch.
     */
    private suspend fun removeLegacyHistoryFiles() = withContext(Dispatchers.IO) {
        // Derived from the canonical directory rather than hardcoding filesDir, so
        // this can never drift from where FileHistoryStore.defaultDir writes.
        val legacyDir = FileHistoryStore.defaultDir(getApplication()).parentFile ?: return@withContext
        runCatching { deleteLegacyHistoryFiles(legacyDir) }
            .onSuccess { removed ->
                if (removed.isNotEmpty()) {
                    android.util.Log.i("LegacyHistory", "Removed ${removed.size} legacy history files: $removed")
                }
            }
            .onFailure { error ->
                android.util.Log.w("LegacyHistory", "Legacy history cleanup failed: ${error.message}")
            }
    }

    /**
     * Paints from what is already stored and only spends a request when the
     * stored snapshot is too old to be honest. Opening the app is not a reason
     * to hit the network: the scheduled workers already keep the cache current,
     * and a manual refresh is the explicit way to override that.
     */
    fun load(force: Boolean = false) {
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            if (!force) {
                val cached = runCatching {
                    com.example.erp.data.QuotesCache.getCached(getApplication())
                }.getOrNull()
                val age = cached?.let { now - it.timestamp } ?: Long.MAX_VALUE
                // "Fresh" is not enough: the BCV worker writes only usd+eur, so a
                // recent cache can be missing the parallel market entirely. A
                // snapshot that cannot fill every tab the UI offers is not a
                // snapshot worth rendering — that is what made the USDT tab
                // disappear until the hourly worker happened to run.
                val sources = cached?.quotes?.map { it.fuente }?.toSet().orEmpty()
                val complete = com.example.erp.data.RateSchedulePolicy.isSnapshotComplete(sources)
                // Freshness is per source. A snapshot can be seconds old because
                // the hourly USDT worker just wrote, and still carry an official
                // rate from before BCV published the next day's number.
                val fresh = cached != null && cached.quotes.isNotEmpty() &&
                    com.example.erp.data.RateSchedulePolicy.isSnapshotFresh(
                        cached.sourceTimestamps,
                        sources,
                        now
                    )
                // An official rate dated today stops being the newest after
                // BCV's publication hour, even when it was fetched recently.
                val officialStale = com.example.erp.data.RateSchedulePolicy.isOfficialRateStale(
                    cached?.quotes?.firstOrNull { it.fuente == "usd" }?.fechaActualizacion,
                    now,
                    java.time.ZoneId.systemDefault()
                )
                android.util.Log.d(
                    "DolitaLoad",
                    "cache=${sources.size} sources ($sources), age=${if (age == Long.MAX_VALUE) "none" else "${age / 1000}s"}, " +
                        "complete=$complete, fresh=$fresh, officialStale=$officialStale"
                )
                if (fresh && complete && !officialStale) {
                    // A stored snapshot that cannot be turned into state — a
                    // damaged year file, for one — is not a reason to sit on the
                    // spinner. Fall through and let the network path try.
                    if (applyQuotes(cached!!.quotes)) return@launch
                    android.util.Log.w(
                        "DolitaLoad",
                        "the stored snapshot could not be rendered; fetching"
                    )
                }
            }

            _uiState.update { it.copy(loading = true, error = null) }
            try {
                val rawQuotes = repository.getQuotes()
                // A fetch that arrived but could not be rendered is the same
                // dead end as a fetch that failed: the failure has to reach the
                // state, not disappear into a log line.
                if (!applyQuotes(rawQuotes)) {
                    throw IllegalStateException("quotes could not be rendered")
                }
            } catch (exception: Exception) {
                // A failed refresh is not a reason to blank the screen. If a
                // snapshot is already stored, render it with an honest staleness
                // notice: hiding known-good numbers because DNS is down is worse
                // than showing them late and saying so.
                val stale = runCatching {
                    com.example.erp.data.QuotesCache.getCached(getApplication())
                }.getOrNull()
                if (stale != null && stale.quotes.isNotEmpty()) {
                    // sample = false: history records confirmed rates only, and
                    // re-sampling the same stored numbers would pollute it. This
                    // is also the path that recovers when the failure came from
                    // the history file itself, because it skips the sampling.
                    if (applyQuotes(stale.quotes, sample = false)) {
                        _uiState.update {
                            it.copy(isStale = true, staleSinceEpochMillis = stale.timestamp)
                        }
                        return@launch
                    }
                }
                _uiState.update { state ->
                    state.copy(
                        loading = false,
                        error = mapExceptionToError(exception)
                    )
                }
            }
        }
    }

    /**
     * Turns raw quotes into UI state. Shared by the cached and the network path
     * so both produce the same "today vs next rate" split and the same history
     * sampling — a cached render must not differ from a fresh one.
     *
     * Returns whether the quotes reached the screen. This used to swallow that
     * answer: a render that died halfway still looked like a completed load, so
     * `loading` stayed true and the app sat on its spinner with nothing to act
     * on. The caller decides what a failed render means, so it is told.
     *
     * @param sample when false the quotes are already-stored numbers, so they
     *   are rendered but never recorded as new history samples.
     */
    private suspend fun applyQuotes(rawQuotes: List<DolarQuote>, sample: Boolean = true): Boolean {
        return runCatching {
            rawApiQuotes = rawQuotes
            val today = java.time.LocalDate.now()
            val zoneId = java.time.ZoneId.systemDefault()

                // Separar cotizaciones: las de hoy vs las de manana
                val todayQuotes = mutableListOf<DolarQuote>()
                var futureUsd: DolarQuote? = null
                var futureEur: DolarQuote? = null

                // Para buscar la tasa de ayer cuando la API devuelve fecha futura
                val yesterday = today.minusDays(1)
                val historySamples = historyStore.readCurrentYear()

                rawQuotes.forEach { quote ->
                    val quoteDate = try {
                        java.time.LocalDate.parse(quote.fechaActualizacion)
                    } catch (e: Exception) { null }

                    if (quoteDate != null && quoteDate.isAfter(today)) {
                        // Es tasa de manana -> guardar como futura
                        when (quote.fuente) {
                            "usd" -> futureUsd = quote
                            "eur" -> futureEur = quote
                        }
                        // Construir la tasa de HOY usando el campo "anterior" del API
                        // El "anterior" del API es la tasa de HOY; buscar la de AYER en el historico
                        quote.anterior?.let { anterior ->
                            val yesterdayRate = historySamples
                                .filter { it.fuente == quote.fuente }
                                .lastOrNull {
                                    java.time.Instant.ofEpochMilli(it.timestampEpochMillis)
                                        .atZone(zoneId).toLocalDate() == yesterday
                                }
                            todayQuotes.add(
                                quote.copy(
                                    promedio = anterior,
                                    fechaActualizacion = today.toString(),
                                    anterior = yesterdayRate?.precio,
                                    variacion = null
                                )
                            )
                        }
                    } else {
                        todayQuotes.add(quote)
                    }
                }

                // The source selector renders in this order, so it is fixed here
                // instead of inherited from whichever worker wrote last: a
                // refreshed cache entry used to land last, and the tabs
                // rearranged themselves between runs.
                val canonicalOrder = listOf("usd", "eur", "usdt")
                val sortedQuotes = todayQuotes.sortedBy {
                    canonicalOrder.indexOf(it.fuente).let { if (it < 0) canonicalOrder.size else it }
                }

                val selected = sortedQuotes.firstOrNull { it.fuente == _uiState.value.selectedFuente }
                    ?: sortedQuotes.firstOrNull()
                val historial = selected
                    ?.let { quote ->
                        val available = if (sample) sampleAndPersist(todayQuotes) else historySamples
                        available.filter { it.fuente == quote.fuente }
                    }
                    ?: emptyList()

                // La "proxima tasa" es el quote futuro de la fuente seleccionada
                val futureForSelected = when (_uiState.value.selectedFuente) {
                    "usd" -> futureUsd
                    "eur" -> futureEur
                    else -> null
                }

                _uiState.update {
                    it.copy(
                        quotes = sortedQuotes,
                        selectedFuente = selected?.fuente ?: it.selectedFuente,
                        historial = historial,
                        loading = false,
                        error = null,
                        // Whatever reached this point is the best render we have;
                        // any earlier staleness mark no longer applies.
                        isStale = false,
                        staleSinceEpochMillis = null,
                        futureQuote = futureForSelected
                    )
                }

                // The next-rate alert is deliberately NOT posted from this
                // render. It belongs to FetchQuotesWorker, which runs whether
                // or not the app is open. Posting it here looked harmless, but
                // NotificationState records the rate as announced before the
                // notification is posted: opening the app after BCV published
                // silently consumed the alert, and the 19:00 worker then found
                // it "already announced" and skipped. The screen already shows
                // the future rate; the background job is what tells the user
                // when they are not looking at it.
        }.onFailure {
            android.util.Log.w("DolitaLoad", "quotes could not be rendered", it)
        }.isSuccess
    }

    fun select(fuente: String) {
        if (fuente == _uiState.value.selectedFuente) return
        viewModelScope.launch {
            _uiState.update { it.copy(selectedFuente = fuente) }
            val historial = historyStore.readCurrentYear().filter { it.fuente == fuente }
            // Reconstruir futureQuote para la nueva fuente
            val today = java.time.LocalDate.now()
            val futureForSelected = rawApiQuotes.firstOrNull { quote ->
                quote.fuente == fuente && try {
                    java.time.LocalDate.parse(quote.fechaActualizacion).isAfter(today)
                } catch (e: Exception) { false }
            }
            _uiState.update {
                it.copy(
                    historial = historial,
                    futureQuote = futureForSelected,
                    // A looked-up date belongs to the currency it was searched
                    // for. Keeping it across a source switch leaves the
                    // calculator converting euros with a dollar rate while the
                    // screen still shows the old lookup result.
                    selectedDateRate = null,
                    selectedDateLabel = null,
                    dateLookupDone = false,
                    // The new source may not publish a next-day rate at all.
                    calcRateSource = when {
                        it.calcRateSource == CalculatorRateSource.SELECTED_DATE ->
                            CalculatorRateSource.TODAY
                        it.calcRateSource == CalculatorRateSource.NEXT_RATE && futureForSelected == null ->
                            CalculatorRateSource.TODAY
                        else -> it.calcRateSource
                    }
                )
            }
        }
    }

    /**
     * Persists the source the app opens on and selects it right away when the
     * current snapshot already carries it.
     *
     * If the snapshot does not carry the favorite yet, the selection is left
     * alone: `applyQuotes` falls back to the first available quote on the next
     * load, so the screen never parks on a source it cannot render.
     */
    fun setFavoriteSource(source: String) {
        val normalized = normalizeFavoriteSource(source)
        sourcePreferences.favoriteSource = normalized
        _favoriteSource.value = normalized
        if (_uiState.value.quotes.any { it.fuente == normalized }) {
            select(normalized)
        }
    }

    /**
     * Selects the USDT side the calculator converts with.
     *
     * A side the current quote does not publish is ignored instead of parking
     * the state on a mode the screen would have to disable: the average is the
     * only choice that always exists. The selection lives as long as the
     * ViewModel, so switching source and coming back keeps it.
     */
    fun setUsdtRateMode(mode: UsdtRateMode) {
        _uiState.update { state ->
            if (mode != UsdtRateMode.PROMEDIO) {
                val usdt = state.quotes.firstOrNull { it.fuente == "usdt" }
                if (usdt == null || !usdt.tieneTasa(mode)) return@update state
            }
            state.copy(usdtRateMode = mode)
        }
    }

    /**
     * Refreshes ONLY the parallel-market quote, on the user's explicit tap.
     *
     * The hourly worker owns history sampling, so this re-prices the quote on
     * screen and the cache without re-fetching BCV, re-sampling history or
     * changing the selected source or the calculator's rate date. A null answer
     * (network failure or an unreadable payload) keeps the old quote and turns
     * the failure into an inline message instead of blanking the screen.
     */
    fun refreshUsdt() {
        if (_uiState.value.usdtRefreshing) return
        // Set before launching so two taps in the same frame cannot both pass.
        _uiState.update { it.copy(usdtRefreshing = true, usdtRefreshError = null) }
        viewModelScope.launch {
            val refreshed = runCatching { repository.refreshUsdt() }.getOrNull()
            if (refreshed == null) {
                _uiState.update {
                    it.copy(
                        usdtRefreshing = false,
                        usdtRefreshError = "No se pudo actualizar USDT. Intenta de nuevo."
                    )
                }
                return@launch
            }
            rawApiQuotes = rawApiQuotes.replacingUsdt(refreshed)
            _uiState.update { state ->
                state.copy(
                    quotes = state.quotes.replacingUsdt(refreshed),
                    // A refresh can publish only one side. Falling back to the
                    // average here keeps the selected mode honest; the derived
                    // quote would silently fall back anyway, but the selector
                    // would show the missing side as selected.
                    usdtRateMode = if (
                        state.usdtRateMode != UsdtRateMode.PROMEDIO &&
                        !refreshed.tieneTasa(state.usdtRateMode)
                    ) {
                        UsdtRateMode.PROMEDIO
                    } else {
                        state.usdtRateMode
                    },
                    usdtRefreshing = false,
                    usdtRefreshError = null,
                    loading = false,
                    error = null,
                    isStale = false,
                    staleSinceEpochMillis = null
                )
            }
        }
    }

    /**
     * Replaces the USDT entry in place, or appends it when the snapshot did not
     * carry one yet. Order is the screen's tab order, so a refresh must not
     * move the source under the reader's finger.
     */
    private fun List<DolarQuote>.replacingUsdt(quote: DolarQuote): List<DolarQuote> {
        val index = indexOfFirst { it.fuente == quote.fuente }
        if (index < 0) return this + quote
        return toMutableList().also { it[index] = quote }
    }

    /**
     * Option (a): the bars are toggles, not a radio pair. Tapping the active
     * one releases it and the calculator goes back to today's rate.
     */
    fun toggleFutureRate() {
        _uiState.update { state ->
            // Nothing to select when the API has not published a next-day rate,
            // so the tap is ignored instead of parking the calculator on TODAY.
            if (state.futureQuote == null) return@update state
            state.copy(
                calcRateSource = if (state.calcRateSource == CalculatorRateSource.NEXT_RATE) {
                    CalculatorRateSource.TODAY
                } else {
                    CalculatorRateSource.NEXT_RATE
                }
            )
        }
    }

    /** Same toggle semantics as [toggleFutureRate], for the calendar-found rate. */
    fun toggleSelectedDateRate() {
        _uiState.update { state ->
            // A lookup that found no sample has no rate to use; toggling it on
            // would make the calculator show today's number under a date.
            if (state.selectedDateRate == null) return@update state
            state.copy(
                calcRateSource = if (state.calcRateSource == CalculatorRateSource.SELECTED_DATE) {
                    CalculatorRateSource.TODAY
                } else {
                    CalculatorRateSource.SELECTED_DATE
                }
            )
        }
    }

/**
     * Resolves the day the reader picked into the rate that day actually has.
     *
     * History is searched first because it is the source for every day up to and
     * including today. The published next-day rate is consulted after it because
     * that one rate deliberately lives OUTSIDE history — it has not happened yet,
     * so nothing has sampled it — and a history-only lookup answered "Sin datos
     * para el …" for exactly the day the calendar marks as published. Both
     * branches match on the day's own identity, so neither carries a neighbouring
     * day's rate forward, and a day with genuinely no rate still falls through to
     * the honest null.
     */
    fun lookupDateRate(dateMillis: Long) {
        viewModelScope.launch {
            // El DatePicker retorna midnight UTC; convertir directamente a LocalDate via UTC
            val date = Instant.ofEpochMilli(dateMillis).atOffset(ZoneOffset.UTC).toLocalDate()
            val samples = historyStore.readCurrentYear()
            val selected = _uiState.value.selectedFuente
            val zoneId = java.time.ZoneId.systemDefault()
            val sample = samples.firstOrNull {
                it.fuente == selected &&
                    com.example.erp.data.localDateOf(it.timestampEpochMillis, zoneId) == date
            } ?: nextDaySampleOf(_uiState.value.futureQuote, selected, date, zoneId)
            _uiState.update {
                it.copy(
                    selectedDateRate = sample,
                    selectedDateLabel = CalendarioDateRules.lookupLabel(date),
                    dateLookupDone = true
                )
            }
        }
    }

    fun clearDateRate() {
        _uiState.update {
            it.copy(
                selectedDateRate = null,
                selectedDateLabel = null,
                dateLookupDone = false,
                // The rate the calculator was using is being deleted right now.
                // Staying on SELECTED_DATE would keep converting at an invisible
                // rate: nothing on screen would explain where the number came from.
                calcRateSource = if (it.calcRateSource == CalculatorRateSource.SELECTED_DATE) {
                    CalculatorRateSource.TODAY
                } else {
                    it.calcRateSource
                }
            )
        }
    }

    fun setTheme(theme: com.example.erp.ui.theme.AppTheme) {
        viewModelScope.launch {
            themeRepository.setTheme(theme)
            // Si el usuario elige un tema explícito, desactivar Dynamic Color
            themeRepository.setDynamicColorEnabled(false)
        }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch {
            themeRepository.setThemeMode(mode)
        }
    }

    fun setDynamicColorEnabled(enabled: Boolean) {
        viewModelScope.launch {
            themeRepository.setDynamicColorEnabled(enabled)
        }
    }

    fun setHighPrecisionScope(scope: String) {
        viewModelScope.launch {
            themeRepository.setHighPrecisionScope(scope)
        }
    }

    fun setCalculatorSuggestionsEnabled(enabled: Boolean) {
        viewModelScope.launch {
            themeRepository.setCalculatorSuggestionsEnabled(enabled)
        }
    }

    fun setShareAsImageEnabled(enabled: Boolean) {
        viewModelScope.launch {
            themeRepository.setShareAsImageEnabled(enabled)
        }
    }

    fun setAmoledBlackEnabled(enabled: Boolean) {
        viewModelScope.launch {
            themeRepository.setAmoledBlackEnabled(enabled)
        }
    }

    internal fun mapExceptionToError(exception: Throwable): Error {
        return when (exception) {
            is java.io.IOException -> Error.NetworkError(exception.message ?: "Error de conexión")
            is org.json.JSONException -> Error.ParseError("json", exception.message ?: "Error de parseo")
            else -> Error.ApiError("unknown", -1, exception.message ?: "Error desconocido")
        }
    }

    /**
     * Samples the freshly fetched quotes into the store and returns the
     * current-year history. Runs only on load() success, so a failed fetch
     * never produces samples.
     */
    private suspend fun sampleAndPersist(quotes: List<DolarQuote>): List<RateSample> {
        val existing = historyStore.readCurrentYear()
        // Parse "previous" date from the BCV API to sample yesterday's rate
        val previousDateMillis = quotes.firstOrNull()?.fechaAnterior?.let { dateStr ->
            try {
                java.time.LocalDate.parse(dateStr, java.time.format.DateTimeFormatter.ISO_LOCAL_DATE)
                    .atStartOfDay(java.time.ZoneId.systemDefault())
                    .toInstant().toEpochMilli()
            } catch (_: Exception) { null }
        }
        val newSamples = RateSamplingPolicy.shouldSample(
            existing = existing,
            quotes = quotes,
            nowEpochMillis = System.currentTimeMillis(),
            usdtSampledThisSession = usdtSampledThisSession,
            previousDateMillis = previousDateMillis
        )
        if (newSamples.isNotEmpty()) {
            if (newSamples.any { it.fuente == "usdt" }) usdtSampledThisSession = true
            return historyStore.append(newSamples)
        }
        return existing
    }
}