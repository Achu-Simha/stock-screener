package com.achu.stockscreener.core

import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs

enum class TradeLane(val id: String, val menu: String) {
    UPSIDE("upside", "Macha! Just buy it off."),
    RISK("risk", "Risk ide,but, worth ide!"),
    DARK("dark", "Nodu maga, Click aagbodu!"),
    DAY("day", "ivatthe! eegle!"),
    ;

    companion object {
        fun fromId(id: String): TradeLane = entries.firstOrNull { it.id == id } ?: UPSIDE
    }
}

enum class SortKey(val id: String, val label: String) {
    LANE("lane", "Page order"),
    SCORE("score", "Swing score"),
    RISK("risk", "Risk %"),
    COMBINED("combined", "Score and risk"),
    ;

    companion object {
        fun fromId(id: String): SortKey = entries.firstOrNull { it.id == id } ?: LANE
    }
}

enum class SortDir(val id: String) {
    DESC("desc"),
    ASC("asc"),
    ;

    companion object {
        fun fromId(id: String): SortDir = entries.firstOrNull { it.id == id } ?: DESC
    }
}

fun List<Suggestion>.applySort(key: SortKey, direction: SortDir): List<Suggestion> {
    val ascending = direction == SortDir.ASC
    return when (key) {
        SortKey.LANE -> this
        SortKey.SCORE -> if (ascending) sortedBy { it.swingScore ?: 0.0 } else sortedByDescending { it.swingScore ?: 0.0 }
        SortKey.RISK -> if (ascending) sortedBy { it.riskPct } else sortedByDescending { it.riskPct }
        SortKey.COMBINED -> if (ascending) {
            sortedBy { (it.swingScore ?: 0.0) * it.riskPct }
        } else {
            sortedByDescending { (it.swingScore ?: 0.0) * it.riskPct }
        }
    }
}

fun List<Suggestion>.forLane(lane: TradeLane): List<Suggestion> = when (lane) {
    TradeLane.DAY -> filter { it.horizon == Horizon.INTRADAY }
        .sortedByDescending { it.expectedReturnPct ?: Double.NEGATIVE_INFINITY }
    TradeLane.UPSIDE -> filter { it.horizon != Horizon.INTRADAY }
        .sortedByDescending { it.expectedReturnPct ?: Double.NEGATIVE_INFINITY }
    TradeLane.RISK -> {
        val ranked = filter { it.horizon != Horizon.INTRADAY }
            .sortedByDescending { it.riskPct * ((it.expectedReturnPct ?: 0.0).coerceAtLeast(0.0)) }
        val bothHigh = ranked.filter { it.riskPct >= 3.0 && (it.expectedReturnPct ?: 0.0) >= 3.0 }
        if (bothHigh.isNotEmpty()) bothHigh else ranked
    }
    TradeLane.DARK -> {
        val swings = filter { it.horizon != Horizon.INTRADAY }
        val unsure = swings.filter { (it.verdict ?: "Watch") == "Watch" || (it.swingScore ?: 0.0) < 6.0 }
        val pool = if (unsure.isNotEmpty()) unsure else swings
        pool.sortedBy { abs((it.swingScore ?: 5.0) - 5.0) }
    }
}

private val tradeDateFormat: DateTimeFormatter =
    DateTimeFormatter.ofPattern("d MMM yyyy", Locale.US)

fun formatTradeDate(epochAsOf: Long, nowEpochSec: Long, sessions: Int): Pair<String, String> {
    val entry = MarketClock.entryDate(epochAsOf, nowEpochSec)
    val exit = if (sessions <= 0) entry else MarketClock.exitDate(entry, sessions)
    return entry.format(tradeDateFormat) to exit.format(tradeDateFormat)
}
