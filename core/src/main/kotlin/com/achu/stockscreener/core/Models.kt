package com.achu.stockscreener.core

import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.text.NumberFormat
import java.util.Locale

enum class Cap { LARGE, MID }

enum class Side { LONG, SHORT }

enum class Horizon { SWING, INTRADAY }

enum class Setup {
    TREND_PULLBACK,
    BREAKOUT_52W,
    OVERSOLD_BOUNCE,
    ORB_LONG,
    ORB_SHORT,
    TERM_PLAN,
}

enum class Preset(val label: String, val horizon: Horizon) {
    GUARDED("Guarded swing", Horizon.SWING),
    PULLBACK("Pullback", Horizon.SWING),
    BREAKOUT("Near 52-week high", Horizon.SWING),
    BOUNCE("RSI bounce", Horizon.SWING),
    INTRADAY("Intraday range", Horizon.INTRADAY),
    TERM("Term plan", Horizon.SWING),
}

enum class Term(
    val label: String,
    val sessions: Int,
    val stopAtr: Double,
    val minStopPct: Double,
    val maxStopPct: Double,
    val rewardMultiple: Double,
    val paceFraction: Double,
) {
    DAY("1 day", 1, 0.40, 0.003, 0.018, 1.35, 0.55),
    WEEK("1 week", 5, 1.35, 0.008, 0.040, 2.00, 0.40),
    MONTH("1 month", 21, 2.00, 0.015, 0.080, 2.20, 0.35),
    QUARTER("3 months", 63, 2.60, 0.030, 0.120, 2.50, 0.30),
    HALF_YEAR("6 months", 126, 3.20, 0.040, 0.160, 2.80, 0.28),
    YEAR("1 year", 252, 3.80, 0.050, 0.220, 3.00, 0.25),
}

enum class MarketPhase { CLOSED, OPENING, TRADEABLE, TOO_LATE }

data class Stock(
    val symbol: String,
    val name: String,
    val sector: String,
    val cap: Cap,
    val nifty50: Boolean,
)

data class Bar(
    val timeSec: Long,
    val open: Double,
    val high: Double,
    val low: Double,
    val close: Double,
    val volume: Double,
)

data class ChartPayload(
    val symbol: String,
    val bars: List<Bar>,
    val fiftyTwoWeekHigh: Double?,
    val fiftyTwoWeekLow: Double?,
)

data class Suggestion(
    val stock: Stock,
    val setup: Setup,
    val side: Side,
    val horizon: Horizon,
    val entry: Double,
    val stop: Double,
    val target1: Double,
    val target2: Double?,
    val rewardRisk: Double,
    val guardScore: Int,
    val halfSize: Boolean,
    val rsi: Double,
    val dayChangePct: Double,
    val volumeRatio: Double,
    val asOfEpochSec: Long,
    val reasons: List<String>,
    val exitPlan: List<String>,
    val expectedReturnPct: Double? = null,
    val expectedSessions: Int? = null,
    val holdingLabel: String? = null,
    val swingScore: Double? = null,
    val verdict: String? = null,
) {
    val id: String = "${stock.symbol}-${setup.name}-${expectedSessions ?: 0}"
    val riskPerShare: Double = kotlin.math.abs(entry - stop)
    val riskPct: Double = if (entry == 0.0) 0.0 else riskPerShare / entry * 100.0
}

data class Refusal(
    val stock: Stock,
    val reason: String,
)

data class ScreenResult(
    val suggestions: List<Suggestion>,
    val refusals: List<Refusal>,
    val regimeSummary: String,
    val scanned: Int,
    val failedToLoad: Int,
    val blockedByRegime: Boolean,
    val sessionNote: String?,
    val pricedFromPreviousClose: Boolean = false,
)

data class ScreenFilters(
    val preset: Preset = Preset.GUARDED,
    val sector: String? = null,
    val cap: Cap? = null,
    val minGuardScore: Int = 74,
    val term: Term = Term.MONTH,
    val fundamentals: Map<String, Fundamentals> = emptyMap(),
    val nowEpochSec: Long = System.currentTimeMillis() / 1000,
)

data class SizedTrade(
    val shares: Int,
    val positionValue: Double,
    val maxLoss: Double,
    val gainAtTarget1: Double,
    val gainAtTarget2: Double?,
    val riskPercentUsed: Double,
    val blockedReason: String?,
)

data class MarketRegime(
    val allowSwingLongs: Boolean,
    val allowIntradayLongs: Boolean,
    val allowIntradayShorts: Boolean,
    val summary: String,
)

object MarketClock {
    val zone: ZoneId = ZoneId.of("Asia/Kolkata")

    fun phase(nowEpochSec: Long): MarketPhase {
        val zdt = Instant.ofEpochSecond(nowEpochSec).atZone(zone)
        val day = zdt.dayOfWeek
        if (day == java.time.DayOfWeek.SATURDAY || day == java.time.DayOfWeek.SUNDAY) {
            return MarketPhase.CLOSED
        }
        val time = zdt.toLocalTime()
        return when {
            time < LocalTime.of(9, 15) -> MarketPhase.CLOSED
            time < LocalTime.of(9, 35) -> MarketPhase.OPENING
            time < LocalTime.of(14, 30) -> MarketPhase.TRADEABLE
            time < LocalTime.of(15, 30) -> MarketPhase.TOO_LATE
            else -> MarketPhase.CLOSED
        }
    }

    fun date(epochSec: Long): LocalDate =
        Instant.ofEpochSecond(epochSec).atZone(zone).toLocalDate()

    fun nextTradingDay(day: LocalDate): LocalDate {
        var cursor = day.plusDays(1)
        while (cursor.dayOfWeek == java.time.DayOfWeek.SATURDAY || cursor.dayOfWeek == java.time.DayOfWeek.SUNDAY) {
            cursor = cursor.plusDays(1)
        }
        return cursor
    }

    fun entryDate(asOfEpochSec: Long, nowEpochSec: Long): LocalDate {
        val priced = date(asOfEpochSec)
        return if (phase(nowEpochSec) == MarketPhase.CLOSED) nextTradingDay(priced) else priced
    }

    fun exitDate(entry: LocalDate, sessions: Int): LocalDate {
        var cursor = entry
        repeat(sessions.coerceAtLeast(1)) {
            cursor = nextTradingDay(cursor)
        }
        return cursor
    }

    fun time(epochSec: Long): LocalTime =
        Instant.ofEpochSecond(epochSec).atZone(zone).toLocalTime()
}

fun inr(value: Double): String {
    val format = NumberFormat.getNumberInstance(Locale.forLanguageTag("en-IN"))
    format.minimumFractionDigits = 2
    format.maximumFractionDigits = 2
    return "₹${format.format(value)}"
}

fun signedPct(value: Double): String =
    String.format(Locale.US, "%+.2f%%", value)

fun plainPct(value: Double): String =
    String.format(Locale.US, "%.2f%%", value)
