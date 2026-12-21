package com.achu.stockscreener.core

import org.json.JSONObject

data class MostActivePage(val received: Int, val stocks: List<Stock>)

fun parseYahooMostActives(body: String): MostActivePage {
    val quotes = JSONObject(body)
        .optJSONObject("finance")
        ?.optJSONArray("result")
        ?.optJSONObject(0)
        ?.optJSONArray("quotes")
        ?: return MostActivePage(0, emptyList())
    val stocks = mutableListOf<Stock>()
    for (index in 0 until quotes.length()) {
        val quote = quotes.optJSONObject(index) ?: continue
        if (quote.optString("quoteType") != "EQUITY") continue
        if (quote.optString("exchange") != "NSI") continue
        val raw = quote.optString("symbol")
        if (!raw.endsWith(".NS")) continue
        val symbol = raw.removeSuffix(".NS")
        if (symbol.isBlank() || stocks.any { it.symbol == symbol }) continue
        val name = quote.optString("longName").ifBlank { quote.optString("shortName") }.ifBlank { symbol }
        val marketCap = quote.optDouble("marketCap")
        val cap = if (!marketCap.isNaN() && marketCap >= LARGE_CAP_RUPEES) Cap.LARGE else Cap.MID
        stocks += Stock(symbol, name, "Most active", cap, nifty50 = false)
    }
    return MostActivePage(quotes.length(), stocks)
}

private const val LARGE_CAP_RUPEES = 200_000_000_000.0
