package com.achu.stockscreener.core

import java.time.LocalTime
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min

data class Features(
    val last: Bar,
    val prevClose: Double,
    val sma20: Double,
    val sma50: Double,
    val sma200: Double,
    val rsi: Double,
    val prevRsi: Double,
    val macdHist: Double,
    val prevMacdHist: Double,
    val macdAboveSignal: Boolean,
    val atr: Double,
    val avgVolume20: Double,
    val low3: Double,
    val swingLow8: Double,
    val high52: Double,
    val prior60High: Double,
    val return5Pct: Double,
) {
    val dayChangePct: Double = (last.close - prevClose) / prevClose * 100.0
    val volumeRatio: Double = if (avgVolume20 == 0.0) 0.0 else last.volume / avgVolume20
}

fun featuresOf(chart: ChartPayload): Features? {
    val bars = chart.bars.filter { it.high > 0 && it.low > 0 && it.close > 0 && it.high >= it.low }
    if (bars.size < 210) return null
    val closes = bars.map { it.close }
    val sma20 = Indicators.sma(closes, 20) ?: return null
    val sma50 = Indicators.sma(closes, 50) ?: return null
    val sma200 = Indicators.sma(closes, 200) ?: return null
    val rsi = Indicators.rsi(closes) ?: return null
    val prevRsi = Indicators.rsi(closes.dropLast(1)) ?: return null
    val macd = Indicators.macd(closes) ?: return null
    val atr = Indicators.atr(bars) ?: return null
    val avgVolume = Indicators.sma(bars.dropLast(1).map { it.volume }, 20) ?: return null
    if (atr <= 0.0 || avgVolume < 0.0) return null
    val last = bars.last()
    val window = bars.takeLast(252)
    val prior = bars.dropLast(1)
    return Features(
        last = last,
        prevClose = prior.last().close,
        sma20 = sma20,
        sma50 = sma50,
        sma200 = sma200,
        rsi = rsi,
        prevRsi = prevRsi,
        macdHist = macd.histogram,
        prevMacdHist = macd.prevHistogram,
        macdAboveSignal = macd.line > macd.signal,
        atr = atr,
        avgVolume20 = avgVolume,
        low3 = bars.takeLast(3).minOf { it.low },
        swingLow8 = bars.takeLast(8).minOf { it.low },
        high52 = chart.fiftyTwoWeekHigh ?: window.maxOf { it.high },
        prior60High = prior.takeLast(60).maxOf { it.high },
        return5Pct = (last.close - bars[bars.size - 6].close) / bars[bars.size - 6].close * 100.0,
    )
}

fun regimeFromDaily(nifty: ChartPayload?): MarketRegime {
    val features = nifty?.let(::featuresOf)
    if (features == null) {
        return MarketRegime(
            allowSwingLongs = false,
            allowIntradayLongs = false,
            allowIntradayShorts = false,
            summary = "Nifty history did not load. No ideas are shown when the market regime is unknown.",
        )
    }
    val allow = features.last.close > features.sma200 &&
        features.last.close > features.sma50 &&
        features.return5Pct > -3.0
    val summary = if (allow) {
        "Nifty is above its 50-day and 200-day averages, with a 5-day change of ${signedPct(features.return5Pct)}. New longs can be considered."
    } else {
        "Nifty is outside a healthy uptrend (last ${inr(features.last.close)}, 50-day ${inr(features.sma50)}, 200-day ${inr(features.sma200)}, 5-day ${signedPct(features.return5Pct)}). New longs stay off."
    }
    return MarketRegime(
        allowSwingLongs = allow,
        allowIntradayLongs = false,
        allowIntradayShorts = false,
        summary = summary,
    )
}

object GuardedScreener {
    fun analyze(
        daily: List<Pair<Stock, ChartPayload?>>,
        intraday: Map<String, ChartPayload?>,
        niftyDaily: ChartPayload?,
        niftyIntraday: ChartPayload?,
        filters: ScreenFilters,
    ): ScreenResult {
        val loaded = daily.mapNotNull { (stock, chart) -> chart?.let { stock to it } }
        val failed = daily.count { it.second == null }
        val regimeBase = regimeFromDaily(niftyDaily)
        val phase = MarketClock.phase(filters.nowEpochSec)
        val previousClose = phase == MarketPhase.CLOSED
        val ranked = rankSwingIdeas(loaded, filters.fundamentals, previousClose)
        val dayTrades = rankIntradayIdeas(loaded, previousClose)
        val buys = ranked.count { it.verdict == "Buy" || it.verdict == "Sell" }
        return ScreenResult(
            suggestions = ranked + dayTrades,
            refusals = emptyList(),
            regimeSummary = regimeBase.summary,
            scanned = loaded.size,
            failedToLoad = failed,
            blockedByRegime = false,
            sessionNote = if (previousClose) {
                "The market is closed, so this 1–5 day swing check uses the previous close. $buys of ${ranked.size} names score 6 or higher."
            } else {
                "1–5 day swing check on the latest price. $buys of ${ranked.size} names score 6 or higher."
            },
            pricedFromPreviousClose = previousClose,
        )
    }
}
