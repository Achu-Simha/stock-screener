package com.achu.stockscreener.core

import java.util.Locale
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt

data class Fundamentals(
    val revenueGrowthPct: Double? = null,
    val profitMarginPct: Double? = null,
    val debtToEquity: Double? = null,
    val earningsGrowthPct: Double? = null,
)

data class SwingParts(
    val rsi: Int,
    val movingAverage: Int,
    val bollinger: Int,
    val momentum: Int,
    val pattern: Int,
    val financials: Int,
    val earnings: Int,
    val overall: Double,
    val patternName: String,
)

private const val RSI_WEIGHT = 30.0 / 110.0
private const val MA_WEIGHT = 20.0 / 110.0
private const val BB_WEIGHT = 15.0 / 110.0
private const val MOMENTUM_WEIGHT = 10.0 / 110.0
private const val PATTERN_WEIGHT = 10.0 / 110.0
private const val FINANCIAL_WEIGHT = 15.0 / 110.0
private const val EARNINGS_WEIGHT = 10.0 / 110.0

fun rankSwingIdeas(
    loaded: List<Pair<Stock, ChartPayload>>,
    fundamentals: Map<String, Fundamentals>,
    previousClose: Boolean,
): List<Suggestion> {
    return loaded.mapNotNull { (stock, chart) ->
        swingSuggestion(stock, chart, fundamentals[stock.symbol], previousClose)
    }.sortedByDescending { it.swingScore ?: 0.0 }
}

internal fun swingSuggestion(
    stock: Stock,
    chart: ChartPayload,
    fundamentals: Fundamentals?,
    previousClose: Boolean,
): Suggestion? {
    val bars = chart.bars.filter { it.close > 0 && it.high >= it.low }
    if (bars.size < 50) return null
    val closes = bars.map { it.close }
    val entry = closes.last()
    val prevClose = closes[closes.size - 2]
    val sma5 = Indicators.sma(closes, 5) ?: return null
    val sma20 = Indicators.sma(closes, 20) ?: return null
    val sma50 = Indicators.sma(closes, 50) ?: return null
    val rsi = Indicators.rsi(closes) ?: return null
    val atr = Indicators.atr(bars) ?: return null
    val std = standardDeviation(closes.takeLast(20))
    val upper = sma20 + 2 * std
    val lower = sma20 - 2 * std
    val roc = ((entry - closes[closes.size - 6]) / closes[closes.size - 6]) * 100.0
    val averageVolume = Indicators.sma(bars.dropLast(1).map { it.volume }, 20) ?: return null
    val volumeRatio = if (averageVolume <= 0) 1.0 else bars.last().volume / averageVolume
    val parts = scoreSwing(
        rsi = rsi,
        close = entry,
        sma5 = sma5,
        sma20 = sma20,
        sma50 = sma50,
        upper = upper,
        lower = lower,
        roc = roc,
        volumeRatio = volumeRatio,
        pattern = detectPattern(bars, atr),
        fundamentals = fundamentals,
    )
    val longSwing = entry >= sma20 && roc >= -1.0
    val side = if (longSwing) Side.LONG else Side.SHORT
    val risk = (1.2 * atr).coerceIn(entry * 0.012, entry * 0.06)
    val stop = if (side == Side.LONG) entry - risk else entry + risk
    var targetDistance = max(1.3 * risk, min(abs(upper - entry), entry * 0.05))
    if (side == Side.SHORT) targetDistance = max(1.3 * risk, min(abs(entry - lower), entry * 0.05))
    targetDistance = targetDistance.coerceAtMost(entry * 0.08)
    val target = if (side == Side.LONG) entry + targetDistance else entry - targetDistance
    val pace = max(0.45 * atr, entry * 0.004)
    val sessions = ceil(targetDistance / pace).toInt().coerceIn(1, 5)
    val expectedReturn = if (side == Side.LONG) targetDistance / entry * 100 else -targetDistance / entry * 100
    val verdict = when {
        parts.overall >= 6.0 && side == Side.LONG -> "Buy"
        parts.overall >= 6.0 -> "Sell"
        else -> "Watch"
    }
    val priceWord = if (previousClose) "Previous close" else "Last price"
    return Suggestion(
        stock = stock,
        setup = Setup.TERM_PLAN,
        side = side,
        horizon = Horizon.SWING,
        entry = entry,
        stop = stop,
        target1 = target,
        target2 = null,
        rewardRisk = targetDistance / risk,
        guardScore = 0,
        halfSize = false,
        rsi = rsi,
        dayChangePct = (entry - prevClose) / prevClose * 100.0,
        volumeRatio = volumeRatio,
        asOfEpochSec = bars.last().timeSec,
        reasons = listOf(
            "RSI ${formatNum(rsi)} scores ${parts.rsi}/10. Below 30 is the oversold reading in this check.",
            "5/20/50-day averages score ${parts.movingAverage}/10. Short average ${inr(sma5)}, 20-day ${inr(sma20)}.",
            "Bollinger band (20-day, 2 standard deviations) scores ${parts.bollinger}/10. Upper ${inr(upper)}, lower ${inr(lower)}.",
            "5-day rate of change is ${signedPct(roc)} on ${formatNum(volumeRatio)}× average volume, score ${parts.momentum}/10. Very heavy volume is treated as a climax, not a better signal.",
            "${parts.patternName} scores ${parts.pattern}/10.",
            financialLine(fundamentals, parts.financials),
            earningsLine(fundamentals, parts.earnings),
            "$priceWord ${inr(entry)}. Weighted score ${formatNum(parts.overall)}. A buy or sell needs 6.0. Risk is ${plainPct(risk / entry * 100)} to the stop.",
        ),
        exitPlan = listOf(
            "This is a 1–5 day swing. The expected path is about $sessions trading sessions.",
            "Work from ${inr(entry)}. Exit the idea if price trades ${inr(stop)}.",
            "The planned exit is ${inr(target)}.",
            "A score under 6 is a watch, not a buy.",
        ),
        expectedReturnPct = expectedReturn,
        expectedSessions = sessions,
        holdingLabel = "$sessions trading days, inside a 1–5 day swing",
        swingScore = parts.overall,
        verdict = verdict,
    )
}

internal fun scoreSwing(
    rsi: Double,
    close: Double,
    sma5: Double,
    sma20: Double,
    sma50: Double,
    upper: Double,
    lower: Double,
    roc: Double,
    volumeRatio: Double,
    pattern: Pair<String, Int>,
    fundamentals: Fundamentals?,
): SwingParts {
    val rsiScore = rsiPoints(rsi)
    val maScore = movingAveragePoints(close, sma5, sma20, sma50)
    val bandScore = bollingerPoints(close, sma20, upper, lower)
    val momentumScore = momentumPoints(roc, volumeRatio, close, sma20)
    val financialScore = financialPoints(fundamentals)
    val earningsScore = earningsPoints(fundamentals)
    val overall = RSI_WEIGHT * rsiScore +
        MA_WEIGHT * maScore +
        BB_WEIGHT * bandScore +
        MOMENTUM_WEIGHT * momentumScore +
        PATTERN_WEIGHT * pattern.second +
        FINANCIAL_WEIGHT * financialScore +
        EARNINGS_WEIGHT * earningsScore
    return SwingParts(rsiScore, maScore, bandScore, momentumScore, pattern.second, financialScore, earningsScore, overall, pattern.first)
}

internal fun rsiPoints(rsi: Double): Int = when {
    rsi < 30.0 -> 9
    rsi < 40.0 -> 7
    rsi < 55.0 -> 6
    rsi < 70.0 -> 5
    else -> 3
}

internal fun movingAveragePoints(close: Double, sma5: Double, sma20: Double, sma50: Double): Int = when {
    close > sma5 && sma5 > sma20 && sma20 > sma50 -> 9
    close > sma20 && sma5 > sma20 -> 8
    close > sma20 -> 6
    close > sma50 -> 4
    else -> 2
}

internal fun bollingerPoints(close: Double, mid: Double, upper: Double, lower: Double): Int = when {
    close >= upper -> 9
    upper > mid && close > mid && (close - mid) / (upper - mid) > 0.5 -> 7
    close > mid -> 6
    close <= lower -> 3
    else -> 4
}

internal fun momentumPoints(roc: Double, volumeRatio: Double, close: Double, sma20: Double): Int {
    var score = when {
        roc > 8.0 -> 9
        roc > 5.0 -> 8
        roc > 2.0 -> 6
        roc > 0.0 -> 5
        roc > -5.0 -> 4
        else -> 2
    }
    if (roc < -5.0 && close < sma20) score = 8
    score = when {
        volumeRatio > 2.8 -> min(score, 5)
        volumeRatio >= 1.2 && abs(roc) > 2.0 -> min(10, score + 1)
        volumeRatio < 0.7 -> max(1, score - 2)
        else -> score
    }
    return score
}

internal fun financialPoints(fundamentals: Fundamentals?): Int {
    if (fundamentals == null) return 5
    val parts = mutableListOf<Int>()
    fundamentals.revenueGrowthPct?.let { growth ->
        parts += when {
            growth > 15.0 -> 9
            growth > 10.0 -> 8
            growth > 0.0 -> 6
            growth > -5.0 -> 4
            else -> 2
        }
    }
    fundamentals.profitMarginPct?.let { margin ->
        parts += when {
            margin > 15.0 -> 9
            margin > 8.0 -> 7
            margin > 0.0 -> 5
            else -> 2
        }
    }
    fundamentals.debtToEquity?.let { ratio ->
        parts += when {
            ratio < 0.5 -> 9
            ratio < 1.0 -> 7
            ratio < 2.0 -> 5
            else -> 3
        }
    }
    return if (parts.isEmpty()) 5 else parts.average().roundToInt().coerceIn(1, 10)
}

internal fun earningsPoints(fundamentals: Fundamentals?): Int {
    val growth = fundamentals?.earningsGrowthPct ?: return 5
    return when {
        growth > 15.0 -> 8
        growth > 5.0 -> 7
        growth > 0.0 -> 6
        else -> 3
    }
}

internal fun detectPattern(bars: List<Bar>, atr: Double): Pair<String, Int> {
    if (bars.size < 15) return "No swing pattern" to 4
    val recent = bars.takeLast(15)
    val early = recent.take(5)
    val late = recent.takeLast(5)
    val earlyRange = early.maxOf { it.high } - early.minOf { it.low }
    val lateRange = late.maxOf { it.high } - late.minOf { it.low }
    val triangle = late.maxOf { it.high } < early.maxOf { it.high } &&
        late.minOf { it.low } > early.minOf { it.low } &&
        earlyRange > 0 && lateRange < earlyRange * 0.75
    if (triangle) return "Contracting triangle" to 8
    val impulse = bars.dropLast(4).takeLast(8)
    if (impulse.size >= 2) {
        val move = (impulse.last().close - impulse.first().close) / impulse.first().close
        val flagRange = bars.takeLast(4).maxOf { it.high } - bars.takeLast(4).minOf { it.low }
        if (abs(move) > 0.04 && flagRange < max(atr * 1.3, impulse.last().close * 0.02)) {
            return "Flag after a thrust" to 8
        }
    }
    return "No named triangle or flag" to 4
}

private fun financialLine(fundamentals: Fundamentals?, score: Int): String {
    if (fundamentals == null || (fundamentals.revenueGrowthPct == null && fundamentals.profitMarginPct == null && fundamentals.debtToEquity == null)) {
        return "Financials were not on the public feed, so that check stays neutral at $score/10."
    }
    val revenue = fundamentals.revenueGrowthPct?.let { "revenue ${signedPct(it)}" } ?: "revenue unavailable"
    val margin = fundamentals.profitMarginPct?.let { "margin ${plainPct(it)}" } ?: "margin unavailable"
    val debt = fundamentals.debtToEquity?.let { "debt/equity ${formatNum(it)}" } ?: "debt/equity unavailable"
    return "Financials score $score/10 from reported $revenue, $margin, $debt. The buy example in the notes looks for revenue growth above 10%."
}

private fun earningsLine(fundamentals: Fundamentals?, score: Int): String {
    val growth = fundamentals?.earningsGrowthPct
    return if (growth == null) {
        "Earnings growth was not on the public feed, so that check stays neutral at $score/10. Analyst surprise is not in this free series."
    } else {
        "Reported earnings growth is ${signedPct(growth)}, score $score/10. Analyst surprise is not in this free series, so the score uses reported growth."
    }
}

private fun standardDeviation(values: List<Double>): Double {
    if (values.isEmpty()) return 0.0
    val mean = values.average()
    val variance = values.sumOf { (it - mean) * (it - mean) } / values.size
    return sqrt(variance)
}

private fun formatNum(value: Double): String = String.format(Locale.US, "%.1f", value)
