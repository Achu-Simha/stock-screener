package com.achu.stockscreener.data

import com.achu.stockscreener.core.ChartPayload
import com.achu.stockscreener.core.Fundamentals
import com.achu.stockscreener.core.Stock
import com.achu.stockscreener.core.Universe
import com.achu.stockscreener.core.parseYahooChart
import com.achu.stockscreener.core.parseYahooFundamentals
import com.achu.stockscreener.core.parseYahooMostActives
import java.net.URLEncoder
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.time.Duration

class YahooClient {
    private val http = OkHttpClient.Builder()
        .callTimeout(Duration.ofSeconds(25))
        .connectTimeout(Duration.ofSeconds(15))
        .readTimeout(Duration.ofSeconds(25))
        .build()

    fun chart(symbol: String, interval: String, range: String): ChartPayload {
        val encoded = URLEncoder.encode(symbol, Charsets.UTF_8.name())
        val url = "https://query1.finance.yahoo.com/v8/finance/chart/$encoded" +
            "?interval=$interval&range=$range&includePrePost=false"
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", USER_AGENT)
            .header("Accept", "application/json")
            .build()
        http.newCall(request).execute().use { response ->
            val body = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                throw IllegalStateException("Price request failed (${response.code}) for $symbol")
            }
            return parseYahooChart(body)
        }
    }

    fun fundamentals(symbol: String): Fundamentals {
        val encoded = URLEncoder.encode(symbol, Charsets.UTF_8.name())
        val end = System.currentTimeMillis() / 1000
        val start = end - 5L * 365 * 24 * 60 * 60
        val types = "annualTotalRevenue,annualNetIncome,quarterlyTotalDebt,quarterlyStockholdersEquity"
        val url = "https://query1.finance.yahoo.com/ws/fundamentals-timeseries/v1/finance/timeseries/$encoded" +
            "?symbol=$encoded&type=$types&period1=$start&period2=$end"
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", USER_AGENT)
            .header("Accept", "application/json")
            .build()
        http.newCall(request).execute().use { response ->
            val body = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                throw IllegalStateException("Fundamentals request failed (${response.code}) for $symbol")
            }
            return parseYahooFundamentals(body)
        }
    }

    fun mostActiveNse(limit: Int = 100): List<Stock> {
        val found = LinkedHashMap<String, Stock>()
        var start = 0
        while (found.size < limit && start < 800) {
            val page = parseYahooMostActives(get(mostActiveUrl(start)))
            if (page.received == 0) break
            for (stock in page.stocks) {
                found.putIfAbsent(stock.symbol, stock)
                if (found.size == limit) break
            }
            start += 100
        }
        if (found.isEmpty()) {
            throw IllegalStateException("Today's most active NSE names did not load.")
        }
        return found.values.take(limit)
    }

    private fun get(url: String): String {
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", USER_AGENT)
            .header("Accept", "application/json")
            .build()
        http.newCall(request).execute().use { response ->
            val body = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                throw IllegalStateException("Market list request failed (${response.code})")
            }
            return body
        }
    }

    private companion object {
        const val USER_AGENT = "Mozilla/5.0 (compatible; Streener/2.0.10)"

        fun mostActiveUrl(start: Int): String =
            "https://query1.finance.yahoo.com/v1/finance/screener/predefined/saved" +
                "?formatted=false&scrIds=most_actives_in&count=100&start=$start"
    }
}

data class DailyLoad(
    val nifty: ChartPayload?,
    val rows: List<Pair<Stock, ChartPayload?>>,
    val fundamentals: Map<String, Fundamentals>,
)

class MarketRepository(private val client: YahooClient = YahooClient()) {
    suspend fun loadDaily(
        onProgress: (Int, Int) -> Unit,
    ): DailyLoad = withContext(Dispatchers.IO) {
        coroutineScope {
            val nifty = async { runCatching { client.chart("^NSEI", "1d", "2y") }.getOrNull() }
            val loaded = fetchDaily(onProgress)
            DailyLoad(
                nifty = nifty.await(),
                rows = loaded.map { it.first to it.second },
                fundamentals = loaded.mapNotNull { (stock, _, fundamentals) ->
                    fundamentals?.let { stock.symbol to it }
                }.toMap(),
            )
        }
    }

    suspend fun loadIntraday(
        stocks: List<Stock>,
        onProgress: (Int, Int) -> Unit,
    ): Pair<ChartPayload?, Map<String, ChartPayload?>> = withContext(Dispatchers.IO) {
        coroutineScope {
            val nifty = async { runCatching { client.chart("^NSEI", "5m", "5d") }.getOrNull() }
            val rows = fetchAll(stocks, "5m", "5d", onProgress)
            nifty.await() to rows.associate { (stock, chart) -> stock.symbol to chart }
        }
    }

    private suspend fun fetchDaily(
        onProgress: (Int, Int) -> Unit,
    ): List<Triple<Stock, ChartPayload?, Fundamentals?>> = coroutineScope {
        val stocks = client.mostActiveNse()
        val gate = Semaphore(4)
        val done = AtomicInteger(0)
        stocks.map { stock ->
            async {
                gate.withPermit {
                    val symbol = Universe.yahooSymbol(stock.symbol)
                    val chart = runCatching { client.chart(symbol, "1d", "2y") }.getOrNull()
                    val fundamentals = runCatching { client.fundamentals(symbol) }.getOrNull()
                    onProgress(done.incrementAndGet(), stocks.size)
                    Triple(stock, chart, fundamentals)
                }
            }
        }.awaitAll()
    }

    private suspend fun fetchAll(
        stocks: List<Stock>,
        interval: String,
        range: String,
        onProgress: (Int, Int) -> Unit,
    ): List<Pair<Stock, ChartPayload?>> = coroutineScope {
        val gate = Semaphore(4)
        val done = AtomicInteger(0)
        stocks.map { stock ->
            async {
                gate.withPermit {
                    val chart = runCatching {
                        client.chart(Universe.yahooSymbol(stock.symbol), interval, range)
                    }.getOrNull()
                    onProgress(done.incrementAndGet(), stocks.size)
                    stock to chart
                }
            }
        }.awaitAll()
    }
}
