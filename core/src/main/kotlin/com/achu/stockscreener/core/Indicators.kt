package com.achu.stockscreener.core

import kotlin.math.abs

object Indicators {
    fun sma(values: List<Double>, period: Int): Double? {
        if (period <= 0 || values.size < period) return null
        return values.takeLast(period).average()
    }

    fun ema(values: List<Double>, period: Int): List<Double> {
        if (period <= 0 || values.size < period) return emptyList()
        val k = 2.0 / (period + 1)
        val out = MutableList(values.size) { Double.NaN }
        var prev = values.take(period).average()
        out[period - 1] = prev
        for (i in period until values.size) {
            prev = values[i] * k + prev * (1 - k)
            out[i] = prev
        }
        return out
    }

    fun rsi(closes: List<Double>, period: Int = 14): Double? {
        if (closes.size < period + 1) return null
        var gain = 0.0
        var loss = 0.0
        for (i in 1..period) {
            val delta = closes[i] - closes[i - 1]
            if (delta >= 0) gain += delta else loss -= delta
        }
        var avgGain = gain / period
        var avgLoss = loss / period
        for (i in period + 1 until closes.size) {
            val delta = closes[i] - closes[i - 1]
            val up = if (delta > 0) delta else 0.0
            val down = if (delta < 0) -delta else 0.0
            avgGain = (avgGain * (period - 1) + up) / period
            avgLoss = (avgLoss * (period - 1) + down) / period
        }
        if (avgLoss == 0.0) return 100.0
        val rs = avgGain / avgLoss
        return 100.0 - (100.0 / (1.0 + rs))
    }

    data class Macd(
        val line: Double,
        val signal: Double,
        val histogram: Double,
        val prevHistogram: Double,
    )

    fun macd(closes: List<Double>): Macd? {
        val ema12 = ema(closes, 12)
        val ema26 = ema(closes, 26)
        if (ema12.isEmpty() || ema26.isEmpty()) return null
        val line = closes.indices.map { i ->
            if (ema12[i].isNaN() || ema26[i].isNaN()) Double.NaN else ema12[i] - ema26[i]
        }
        val start = line.indexOfFirst { !it.isNaN() }
        if (start < 0) return null
        val compact = line.drop(start)
        val signal = ema(compact, 9)
        if (signal.size < 2) return null
        val last = signal.lastIndex
        if (signal[last].isNaN() || signal[last - 1].isNaN()) return null
        val histogram = compact[last] - signal[last]
        val prev = compact[last - 1] - signal[last - 1]
        return Macd(compact[last], signal[last], histogram, prev)
    }

    fun atr(bars: List<Bar>, period: Int = 14): Double? {
        if (bars.size < period + 1) return null
        val trueRanges = ArrayList<Double>(bars.size - 1)
        for (i in 1 until bars.size) {
            val current = bars[i]
            val prevClose = bars[i - 1].close
            trueRanges += maxOf(
                current.high - current.low,
                abs(current.high - prevClose),
                abs(current.low - prevClose),
            )
        }
        if (trueRanges.size < period) return null
        var value = trueRanges.take(period).average()
        for (i in period until trueRanges.size) {
            value = (value * (period - 1) + trueRanges[i]) / period
        }
        return value
    }
}
