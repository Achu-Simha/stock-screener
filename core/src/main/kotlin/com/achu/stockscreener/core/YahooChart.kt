package com.achu.stockscreener.core

import org.json.JSONObject

fun parseYahooChart(body: String): ChartPayload {
    val chart = JSONObject(body).getJSONObject("chart")
    val error = chart.optJSONObject("error")
    if (error != null) {
        throw IllegalStateException(error.optString("description", "Chart request failed"))
    }
    val result = chart.getJSONArray("result").optJSONObject(0)
        ?: throw IllegalStateException("Chart response had no series")
    val meta = result.getJSONObject("meta")
    val timestamps = result.optJSONArray("timestamp")
    val quote = result.getJSONObject("indicators").getJSONArray("quote").getJSONObject(0)
    val opens = quote.optJSONArray("open")
    val highs = quote.optJSONArray("high")
    val lows = quote.optJSONArray("low")
    val closes = quote.optJSONArray("close")
    val volumes = quote.optJSONArray("volume")
    val bars = mutableListOf<Bar>()
    val count = timestamps?.length() ?: 0
    for (i in 0 until count) {
        if (opens == null || highs == null || lows == null || closes == null) break
        if (opens.isNull(i) || highs.isNull(i) || lows.isNull(i) || closes.isNull(i)) continue
        val volume = if (volumes == null || volumes.isNull(i)) 0.0 else volumes.getDouble(i)
        bars += Bar(
            timeSec = timestamps.getLong(i),
            open = opens.getDouble(i),
            high = highs.getDouble(i),
            low = lows.getDouble(i),
            close = closes.getDouble(i),
            volume = volume,
        )
    }
    return ChartPayload(
        symbol = meta.optString("symbol"),
        bars = bars,
        fiftyTwoWeekHigh = meta.optionalDouble("fiftyTwoWeekHigh"),
        fiftyTwoWeekLow = meta.optionalDouble("fiftyTwoWeekLow"),
    )
}

private fun JSONObject.optionalDouble(key: String): Double? =
    if (!has(key) || isNull(key)) null else optDouble(key).takeIf { !it.isNaN() }

fun parseYahooFundamentals(body: String): Fundamentals {
    val result = JSONObject(body).optJSONObject("timeseries")?.optJSONArray("result")
        ?: return Fundamentals()
    fun series(type: String): List<Double> {
        for (index in 0 until result.length()) {
            val block = result.optJSONObject(index) ?: continue
            val types = block.optJSONObject("meta")?.optJSONArray("type")
            val matches = types != null && (0 until types.length()).any { types.optString(it) == type }
            if (!matches) continue
            val rows = block.optJSONArray(type) ?: return emptyList()
            return (0 until rows.length()).mapNotNull { rowIndex ->
                val row = rows.optJSONObject(rowIndex) ?: return@mapNotNull null
                val value = row.optJSONObject("reportedValue")?.optDouble("raw") ?: return@mapNotNull null
                if (value.isNaN()) return@mapNotNull null
                row.optString("asOfDate") to value
            }.sortedBy { it.first }.map { it.second }
        }
        return emptyList()
    }
    fun growth(values: List<Double>): Double? {
        if (values.size < 2) return null
        val previous = values[values.size - 2]
        if (previous == 0.0) return null
        return (values.last() - previous) / kotlin.math.abs(previous) * 100.0
    }
    val revenue = series("annualTotalRevenue")
    val income = series("annualNetIncome")
    val debt = series("quarterlyTotalDebt")
    val equity = series("quarterlyStockholdersEquity")
    val margin = if (revenue.isNotEmpty() && income.isNotEmpty() && revenue.last() != 0.0) {
        income.last() / revenue.last() * 100.0
    } else {
        null
    }
    val debtToEquity = if (debt.isNotEmpty() && equity.isNotEmpty() && equity.last() != 0.0) {
        debt.last() / equity.last()
    } else {
        null
    }
    return Fundamentals(
        revenueGrowthPct = growth(revenue),
        profitMarginPct = margin,
        debtToEquity = debtToEquity,
        earningsGrowthPct = growth(income),
    )
}
