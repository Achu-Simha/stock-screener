package com.achu.stockscreener.core

import java.util.Locale
import kotlin.math.abs
import kotlin.math.min

fun rankIntradayIdeas(
    loaded: List<Pair<Stock, ChartPayload>>,
    previousClose: Boolean,
): List<Suggestion> {
    return loaded.mapNotNull { (stock, chart) ->
        intradaySuggestion(stock, chart, previousClose)
    }.sortedByDescending { it.swingScore ?: 0.0 }
}

internal fun intradaySuggestion(
    stock: Stock,
    chart: ChartPayload,
    previousClose: Boolean,
): Suggestion? {
    val bars = chart.bars.filter { it.close > 0 && it.high >= it.low && it.open > 0 }
    if (bars.size < 20) return null
    val closes = bars.map { it.close }
    val last = bars.last()
    val entry = last.close
    val sma20 = Indicators.sma(closes, 20) ?: return null
    val atr = Indicators.atr(bars) ?: return null
    if (atr <= 0.0 || entry <= 0.0) return null
    val averageVolume = Indicators.sma(bars.dropLast(1).map { it.volume }, 20) ?: return null
    if (averageVolume <= 0.0) return null
    val volumeRatio = last.volume / averageVolume
    val atrPct = atr / entry
    if (atrPct < 0.008 || atrPct > 0.07) return null
    if (volumeRatio < 0.85) return null
    val dayMovePct = (entry - last.open) / last.open * 100.0
    val longDay = dayMovePct >= 0.30 && entry >= sma20
    val shortDay = dayMovePct <= -0.30 && entry < sma20
    if (!longDay && !shortDay) return null
    val side = if (longDay) Side.LONG else Side.SHORT
    val risk = (0.45 * atr).coerceIn(entry * 0.0035, entry * 0.016)
    val targetDistance = min(1.25 * risk, 0.55 * atr)
    if (targetDistance < 0.80 * risk) return null
    val stop = if (side == Side.LONG) entry - risk else entry + risk
    val target = if (side == Side.LONG) entry + targetDistance else entry - targetDistance
    val expectedReturn = if (side == Side.LONG) targetDistance / entry * 100 else -targetDistance / entry * 100
    val span = (last.high - last.low) / atr
    val rangeScore = if (span in 0.35..1.35) 8 else 5
    val volumeScore = when {
        volumeRatio > 2.8 -> 5
        volumeRatio >= 1.2 -> 8
        volumeRatio >= 1.0 -> 7
        else -> 6
    }
    val directionScore = when {
        abs(dayMovePct) >= 1.5 -> 8
        abs(dayMovePct) >= 0.8 -> 7
        else -> 6
    }
    val dayScore = 0.40 * volumeScore + 0.35 * directionScore + 0.25 * rangeScore
    val prevClose = closes[closes.size - 2]
    val priceWord = if (previousClose) "Last session close" else "Last price"
    val entryLine = if (side == Side.LONG) {
        if (previousClose) {
            "Entry: on the next session, buy near ${inr(entry)} only after the open holds above the stop ${inr(stop)}. If the open gaps through that stop, skip the trade."
        } else {
            "Entry: buy near ${inr(entry)} while price stays above today's open ${inr(last.open)} and above the stop ${inr(stop)}. If the next print gaps through the stop, skip the trade."
        }
    } else if (previousClose) {
        "Entry: on the next session, sell near ${inr(entry)} only after the open holds below the stop ${inr(stop)}. If the open gaps through that stop, skip the trade."
    } else {
        "Entry: sell near ${inr(entry)} while price stays below today's open ${inr(last.open)} and below the stop ${inr(stop)}. If the next print gaps through the stop, skip the trade."
    }
    val exitLine = if (side == Side.LONG) {
        "Exit: sell at ${inr(target)} if it trades in the same session. If it does not, leave the position by 15:15 IST that same day. Do not carry this overnight."
    } else {
        "Exit: cover at ${inr(target)} if it trades in the same session. If it does not, buy back by 15:15 IST that same day. Do not carry this overnight."
    }
    return Suggestion(
        stock = stock,
        setup = if (side == Side.LONG) Setup.ORB_LONG else Setup.ORB_SHORT,
        side = side,
        horizon = Horizon.INTRADAY,
        entry = entry,
        stop = stop,
        target1 = target,
        target2 = null,
        rewardRisk = targetDistance / risk,
        guardScore = 0,
        halfSize = false,
        rsi = Indicators.rsi(closes) ?: 50.0,
        dayChangePct = (entry - prevClose) / prevClose * 100.0,
        volumeRatio = volumeRatio,
        asOfEpochSec = last.timeSec,
        reasons = listOf(
            "$priceWord ${inr(entry)}. The session opened at ${inr(last.open)}, ${signedPct(dayMovePct)} from the open.",
            "Average true range is ${plainPct(atrPct * 100)} of price. The stop uses about 0.45 of that range, capped inside 0.35% to 1.6% of price.",
            "Volume is ${String.format(Locale.US, "%.1f", volumeRatio)}× the prior 20-day average. A reading above 2.8× is treated as a climax, so the day score does not rise with that extra volume.",
            "The 20-day average is ${inr(sma20)}. A long day trade needs the last price above that average and above the open. A short day trade needs the last price below both.",
            "Day score ${String.format(Locale.US, "%.1f", dayScore)}. This plan is one cash session. The exit date is the same trading day as the entry.",
        ),
        exitPlan = listOf(
            entryLine,
            exitLine,
            "The stop at ${inr(stop)} is the planned loss. A gap can lose more than that stop.",
        ),
        expectedReturnPct = expectedReturn,
        expectedSessions = 0,
        holdingLabel = "Same trading day",
        swingScore = dayScore,
        verdict = if (side == Side.LONG) "Buy" else "Sell",
    )
}
