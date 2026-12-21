package com.achu.stockscreener.core

import java.time.LocalDate
import java.time.LocalTime
import java.time.ZonedDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ScreenerTest {
    private val reliance = Universe.stocks.first { it.symbol == "RELIANCE" }

    @Test
    fun mostActivesKeepsNseEquitiesInFeedOrder() {
        val body = """
            {"finance":{"result":[{"quotes":[
              {"symbol":"IDEA.NS","longName":"Vodafone Idea Limited","exchange":"NSI","quoteType":"EQUITY","marketCap":1200000000000,"regularMarketVolume":10},
              {"symbol":"PENNY.BO","longName":"BSE Only","exchange":"BSE","quoteType":"EQUITY","marketCap":1},
              {"symbol":"^NSEI","longName":"Nifty","exchange":"NSI","quoteType":"INDEX"},
              {"symbol":"PCJEWELLER.NS","shortName":"PC Jeweller","exchange":"NSI","quoteType":"EQUITY","marketCap":10000000000}
            ]}]}}
        """.trimIndent()
        val page = parseYahooMostActives(body)
        assertEquals(4, page.received)
        assertEquals(listOf("IDEA", "PCJEWELLER"), page.stocks.map { it.symbol })
        assertEquals(Cap.LARGE, page.stocks[0].cap)
        assertEquals(Cap.MID, page.stocks[1].cap)
        assertEquals("Vodafone Idea Limited", page.stocks[0].name)
    }

    @Test
    fun universeIsOneHundredDistinctNames() {
        assertEquals(100, Universe.stocks.size)
        assertEquals(100, Universe.stocks.map { it.symbol }.distinct().size)
    }

    @Test
    fun rankingKeepsEveryScoredName() {
        val chart = sampleDaily()
        val ideas = rankSwingIdeas(
            Universe.stocks.take(12).map { it to chart },
            emptyMap(),
            previousClose = true,
        )
        assertEquals(12, ideas.size)
    }

    @Test
    fun rsiOfARisingSeriesIsOneHundred() {
        val closes = (1..20).map { it.toDouble() }
        assertEquals(100.0, Indicators.rsi(closes)!!, 0.001)
    }

    @Test
    fun atrOfATwoPointRangeIsTwo() {
        val bars = (0 until 20).map { index ->
            Bar(index.toLong(), 10.0, 12.0, 10.0, 10.0, 1_000.0)
        }
        assertEquals(2.0, Indicators.atr(bars)!!, 0.001)
    }

    @Test
    fun parserDropsNullCloses() {
        val body = """
            {"chart":{"result":[{"meta":{"symbol":"T.NS","fiftyTwoWeekHigh":12.5,"fiftyTwoWeekLow":4.0},
            "timestamp":[10,11],"indicators":{"quote":[{"open":[1,1],"high":[2,2],"low":[0.5,0.5],
            "close":[1.5,null],"volume":[10,10]}]}}],"error":null}}
        """.trimIndent()
        val chart = parseYahooChart(body)
        assertEquals(1, chart.bars.size)
        assertEquals(12.5, chart.fiftyTwoWeekHigh!!, 0.001)
        assertEquals(1.5, chart.bars.single().close, 0.001)
    }

    @Test
    fun fundamentalsParserReadsReportedGrowthMarginAndDebt() {
        val body = """
            {"timeseries":{"result":[
              {"meta":{"type":["annualTotalRevenue"]},"annualTotalRevenue":[
                {"asOfDate":"2025-03-31","reportedValue":{"raw":100}},
                {"asOfDate":"2026-03-31","reportedValue":{"raw":112}}
              ]},
              {"meta":{"type":["annualNetIncome"]},"annualNetIncome":[
                {"asOfDate":"2025-03-31","reportedValue":{"raw":10}},
                {"asOfDate":"2026-03-31","reportedValue":{"raw":16}}
              ]},
              {"meta":{"type":["quarterlyTotalDebt"]},"quarterlyTotalDebt":[
                {"asOfDate":"2026-06-30","reportedValue":{"raw":30}}
              ]},
              {"meta":{"type":["quarterlyStockholdersEquity"]},"quarterlyStockholdersEquity":[
                {"asOfDate":"2026-06-30","reportedValue":{"raw":100}}
              ]}
            ]}}
        """.trimIndent()
        val fundamentals = parseYahooFundamentals(body)
        assertEquals(12.0, fundamentals.revenueGrowthPct!!, 0.01)
        assertEquals(60.0, fundamentals.earningsGrowthPct!!, 0.01)
        assertEquals(14.285, fundamentals.profitMarginPct!!, 0.01)
        assertEquals(0.3, fundamentals.debtToEquity!!, 0.001)
    }

    @Test
    fun weightedSwingScoreBuysWhenTheChecksClearSix() {
        val parts = scoreSwing(
            rsi = 28.0,
            close = 110.0,
            sma5 = 108.0,
            sma20 = 104.0,
            sma50 = 100.0,
            upper = 110.0,
            lower = 98.0,
            roc = 6.0,
            volumeRatio = 1.4,
            pattern = "Flag after a thrust" to 8,
            fundamentals = Fundamentals(
                revenueGrowthPct = 16.0,
                profitMarginPct = 16.0,
                debtToEquity = 0.3,
                earningsGrowthPct = 20.0,
            ),
        )
        assertTrue(parts.overall >= 6.0)
        assertEquals(9, parts.rsi)
        assertEquals(9, parts.movingAverage)
        assertEquals(9, parts.bollinger)
        assertEquals(9, parts.momentum)
        assertEquals(8, parts.earnings)
    }

    @Test
    fun closedMarketStillRanksASwingFromThePreviousClose() {
        val chart = sampleDaily()
        val result = GuardedScreener.analyze(
            daily = listOf(reliance to chart),
            intraday = emptyMap(),
            niftyDaily = chart,
            niftyIntraday = null,
            filters = ScreenFilters(
                fundamentals = mapOf(
                    "RELIANCE" to Fundamentals(revenueGrowthPct = 12.0, profitMarginPct = 12.0, debtToEquity = 0.4, earningsGrowthPct = 16.0),
                ),
                nowEpochSec = sundayEvening,
            ),
        )
        assertTrue(result.pricedFromPreviousClose)
        assertTrue(result.suggestions.isNotEmpty())
        val idea = result.suggestions.single()
        assertTrue(idea.riskPct > 0.0)
        assertTrue(idea.swingScore!! in 1.0..10.0)
        assertTrue(idea.entry > idea.stop || idea.side == Side.SHORT)
        assertTrue(idea.reasons.any { it.contains("Analyst surprise") })
    }

    @Test
    fun lanesSortUpsideRiskAndDarkHorse() {
        val ideas = listOf(
            idea("LOW", returnPct = 1.0, risk = 1.0, score = 7.0, verdict = "Buy"),
            idea("UP", returnPct = 8.0, risk = 2.0, score = 8.0, verdict = "Buy"),
            idea("SPICY", returnPct = 6.0, risk = 5.0, score = 6.5, verdict = "Buy"),
            idea("WATCH", returnPct = 2.0, risk = 2.0, score = 5.1, verdict = "Watch"),
        )
        assertEquals("UP", ideas.forLane(TradeLane.UPSIDE).first().stock.symbol)
        assertEquals("SPICY", ideas.applySort(SortKey.RISK, SortDir.DESC).first().stock.symbol)
        assertEquals("UP", ideas.applySort(SortKey.SCORE, SortDir.DESC).first().stock.symbol)
        assertEquals(
            "SPICY",
            ideas.applySort(SortKey.COMBINED, SortDir.DESC).first().stock.symbol,
        )
        assertEquals("SPICY", ideas.forLane(TradeLane.RISK).first().stock.symbol)
        assertEquals(listOf("WATCH"), ideas.forLane(TradeLane.DARK).map { it.stock.symbol })
    }

    @Test
    fun dayLaneKeepsOnlySameSessionPlans() {
        val quiet = (0 until 30).map { index ->
            val price = 100.0 + index * 0.4
            Bar(index.toLong(), price, price + 1.0, price - 1.0, price, 1_000_000.0)
        }
        val directional = quiet.dropLast(1) + Bar(29, 110.0, 114.0, 109.5, 113.2, 2_200_000.0)
        val stock = Stock("DAYTEST", "Day Test", "Most active", Cap.LARGE, false)
        val ideas = rankIntradayIdeas(listOf(stock to ChartPayload("DAYTEST", directional, 114.0, 99.0)), previousClose = true)
        val day = ideas.single()
        assertEquals(Horizon.INTRADAY, day.horizon)
        assertEquals(Side.LONG, day.side)
        assertEquals("Buy", day.verdict)
        assertEquals(0, day.expectedSessions)
        assertTrue(day.stop < day.entry && day.entry < day.target1)
        assertTrue(day.exitPlan.any { it.startsWith("Entry:") })
        assertTrue(day.exitPlan.any { it.startsWith("Exit:") && it.contains("15:15") })
        val dates = formatTradeDate(day.asOfEpochSec, sundayEvening, day.expectedSessions ?: 0)
        assertEquals(dates.first, dates.second)
        assertTrue(rankIntradayIdeas(listOf(stock to ChartPayload("DAYTEST", quiet, 114.0, 99.0)), true).isEmpty())
        val mixed = ideas + idea("UP", returnPct = 8.0, risk = 2.0, score = 8.0, verdict = "Buy")
        assertEquals(listOf("DAYTEST"), mixed.forLane(TradeLane.DAY).map { it.stock.symbol })
        assertEquals(listOf("UP"), mixed.forLane(TradeLane.UPSIDE).map { it.stock.symbol })
    }

    @Test
    fun closedFridayPriceEntersOnMonday() {
        val friday = ZonedDateTime.of(LocalDate.of(2026, 10, 23), LocalTime.of(15, 30), MarketClock.zone).toEpochSecond()
        val dates = formatTradeDate(friday, sundayEvening, 3)
        assertEquals("26 Oct 2026", dates.first)
        assertEquals("29 Oct 2026", dates.second)
    }

    private fun idea(symbol: String, returnPct: Double, risk: Double, score: Double, verdict: String) = Suggestion(
        stock = Stock(symbol, symbol, "Test", Cap.LARGE, false),
        setup = Setup.TERM_PLAN,
        side = Side.LONG,
        horizon = Horizon.SWING,
        entry = 100.0,
        stop = 100.0 - risk,
        target1 = 100.0 + returnPct,
        target2 = null,
        rewardRisk = returnPct / risk,
        guardScore = 0,
        halfSize = false,
        rsi = 50.0,
        dayChangePct = 0.0,
        volumeRatio = 1.0,
        asOfEpochSec = 0,
        reasons = emptyList(),
        exitPlan = emptyList(),
        expectedReturnPct = returnPct,
        expectedSessions = 3,
        swingScore = score,
        verdict = verdict,
    )

    private fun sampleDaily(): ChartPayload {
        val bars = (0 until 230).map { index ->
            val price = 100.0 + index * 0.2
            Bar(index.toLong(), price, price + 1, price - 1, price, 1_000_000.0)
        }
        return ChartPayload("^NSEI", bars, bars.maxOf { it.high }, bars.minOf { it.low })
    }

    private val sundayEvening: Long =
        ZonedDateTime.of(LocalDate.of(2026, 10, 25), LocalTime.of(19, 30), MarketClock.zone).toEpochSecond()
}
