package com.achu.stockscreener.ui

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.achu.stockscreener.core.ChartPayload
import com.achu.stockscreener.core.Fundamentals
import com.achu.stockscreener.core.GuardedScreener
import com.achu.stockscreener.core.ScreenFilters
import com.achu.stockscreener.core.ScreenResult
import com.achu.stockscreener.core.Stock
import com.achu.stockscreener.core.Suggestion
import com.achu.stockscreener.core.Term
import com.achu.stockscreener.core.SortDir
import com.achu.stockscreener.core.SortKey
import com.achu.stockscreener.core.TradeLane
import com.achu.stockscreener.core.applySort
import com.achu.stockscreener.core.forLane
import com.achu.stockscreener.data.MarketRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class UiState(
    val acknowledged: Boolean = false,
    val loading: Boolean = false,
    val progress: String = "",
    val error: String? = null,
    val term: Term = Term.WEEK,
    val capitalText: String = "100000",
    val riskText: String = "0.5",
    val result: ScreenResult? = null,
    val selectedId: String? = null,
    val darkTheme: Boolean? = null,
    val page: Int = 0,
    val menuOpen: Boolean = false,
    val query: String = "",
    val verdictFilter: String = "All",
    val scoreNote: Boolean = false,
    val showAddMoney: Boolean = false,
    val searchOpen: Boolean = false,
    val lane: String = TradeLane.UPSIDE.id,
    val place: String = "home",
    val sortKey: String = SortKey.LANE.id,
    val sortDir: String = SortDir.DESC.id,
    val gainsOnly: Boolean = false,
    val busyVolume: Boolean = false,
) {
    fun shownSuggestions(): List<Suggestion> {
        val typed = query.trim()
        val matched = result?.suggestions.orEmpty().filter { suggestion ->
            val matchesText = typed.isEmpty() ||
                suggestion.stock.symbol.contains(typed, ignoreCase = true) ||
                suggestion.stock.name.contains(typed, ignoreCase = true)
            val matchesVerdict = verdictFilter == "All" || suggestion.verdict == verdictFilter
            val matchesGain = !gainsOnly || (suggestion.expectedReturnPct ?: 0.0) > 0.0
            val matchesVolume = !busyVolume || suggestion.volumeRatio >= 1.0
            matchesText && matchesVerdict && matchesGain && matchesVolume
        }
        return matched.forLane(TradeLane.fromId(lane)).applySort(SortKey.fromId(sortKey), SortDir.fromId(sortDir))
    }

    fun isDark(systemDark: Boolean): Boolean = darkTheme ?: systemDark
}

class ScreenerViewModel(app: Application) : AndroidViewModel(app) {
    private val repository = MarketRepository()
    private val prefs = app.getSharedPreferences("screener", Context.MODE_PRIVATE)
    private val stateFlow = MutableStateFlow(
        UiState(
            acknowledged = prefs.getBoolean(ACK, false),
            darkTheme = readDarkTheme(),
        ),
    )
    val state: StateFlow<UiState> = stateFlow.asStateFlow()

    private var daily: List<Pair<Stock, ChartPayload?>> = emptyList()
    private var intraday: Map<String, ChartPayload?> = emptyMap()
    private var niftyDaily: ChartPayload? = null
    private var niftyIntraday: ChartPayload? = null
    private var fundamentals: Map<String, Fundamentals> = emptyMap()
    private var job: Job? = null

    init {
        if (stateFlow.value.acknowledged) refresh()
    }

    fun acknowledge() {
        prefs.edit().putBoolean(ACK, true).apply()
        stateFlow.update { it.copy(acknowledged = true) }
        refresh()
    }

    fun refresh() {
        job?.cancel()
        job = viewModelScope.launch {
            stateFlow.update {
                it.copy(loading = true, error = null, menuOpen = false, progress = "Loading today's most active NSE names")
            }
            try {
                val loaded = repository.loadDaily { done, total ->
                    stateFlow.update { it.copy(progress = "Prices and financials $done of $total") }
                }
                daily = loaded.rows
                niftyDaily = loaded.nifty
                fundamentals = loaded.fundamentals
                intraday = emptyMap()
                niftyIntraday = null
                publish()
            } catch (error: Exception) {
                stateFlow.update {
                    it.copy(loading = false, error = error.message ?: "Prices could not be loaded")
                }
            }
        }
    }

    fun useDarkTheme(enabled: Boolean) {
        prefs.edit().putString(THEME, if (enabled) "dark" else "light").apply()
        stateFlow.update { it.copy(darkTheme = enabled) }
    }

    fun setTerm(term: Term) {
        stateFlow.update { it.copy(term = term, selectedId = null) }
        if (daily.isNotEmpty()) publish()
    }

    fun setCapital(value: String) {
        stateFlow.update { it.copy(capitalText = value.filter { char -> char.isDigit() }.take(9)) }
    }

    fun pressCapital(key: String) {
        val current = stateFlow.value.capitalText.trimStart('0')
        val next = when (key) {
            "del" -> current.dropLast(1)
            else -> (current + key).filter { it.isDigit() }.take(9)
        }
        setCapital(next)
    }

    fun setAddMoney(open: Boolean) {
        stateFlow.update { it.copy(showAddMoney = open, menuOpen = false) }
    }

    fun setSearchOpen(open: Boolean) {
        stateFlow.update { it.copy(searchOpen = open) }
    }

    fun setRisk(value: String) {
        val cleaned = value.filter { char -> char.isDigit() || char == '.' }.take(4)
        stateFlow.update { it.copy(riskText = cleaned) }
    }

    fun open(id: String) {
        stateFlow.update { it.copy(selectedId = id, menuOpen = false) }
    }

    fun setMenu(open: Boolean) {
        stateFlow.update { it.copy(menuOpen = open, scoreNote = if (open) it.scoreNote else false) }
    }

    fun setQuery(value: String) {
        stateFlow.update { it.copy(query = value.take(32), page = 0) }
    }

    fun setVerdictFilter(value: String) {
        stateFlow.update { it.copy(verdictFilter = value, page = 0) }
    }

    fun setLane(lane: TradeLane) {
        stateFlow.update { it.copy(lane = lane.id, page = 0, menuOpen = false, place = "lane") }
    }

    fun showHome() {
        stateFlow.update {
            it.copy(place = "home", menuOpen = false, selectedId = null, showAddMoney = false, page = 0)
        }
    }

    fun setSort(key: SortKey, direction: SortDir) {
        stateFlow.update { it.copy(sortKey = key.id, sortDir = direction.id, page = 0) }
    }

    fun setGainsOnly(enabled: Boolean) {
        stateFlow.update { it.copy(gainsOnly = enabled, page = 0) }
    }

    fun setBusyVolume(enabled: Boolean) {
        stateFlow.update { it.copy(busyVolume = enabled, page = 0) }
    }

    fun onBack() {
        val current = stateFlow.value
        when {
            current.menuOpen -> setMenu(false)
            current.showAddMoney -> setAddMoney(false)
            current.selectedId != null -> closeDetail()
            current.place == "lane" -> showHome()
        }
    }

    fun toggleScoreNote() {
        stateFlow.update { it.copy(scoreNote = !it.scoreNote) }
    }

    fun closeDetail() {
        stateFlow.update { it.copy(selectedId = null) }
    }

    private fun publish() {
        val result = GuardedScreener.analyze(
            daily = daily,
            intraday = intraday,
            niftyDaily = niftyDaily,
            niftyIntraday = niftyIntraday,
            filters = ScreenFilters(fundamentals = fundamentals),
        )
        stateFlow.update { it.copy(loading = false, result = result, error = null, progress = "", page = 0) }
    }

    fun showPage(page: Int) {
        stateFlow.update { current ->
            val pages = pageCount(current.shownSuggestions().size)
            current.copy(page = page.coerceIn(0, pages - 1))
        }
    }

    private fun readDarkTheme(): Boolean? = when (prefs.getString(THEME, "system")) {
        "dark" -> true
        "light" -> false
        else -> null
    }

    companion object {
        const val PAGE_SIZE = 10
        private const val ACK = "acknowledged"
        private const val THEME = "theme"

        fun pageCount(total: Int): Int = ((total + PAGE_SIZE - 1) / PAGE_SIZE).coerceAtLeast(1)
    }
}
