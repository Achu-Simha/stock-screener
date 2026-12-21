package com.achu.stockscreener.core

import kotlin.math.abs
import kotlin.math.floor

fun sizeTrade(
    suggestion: Suggestion,
    capital: Double,
    riskPercent: Double,
    maxPositionPercent: Double = 20.0,
): SizedTrade {
    val usedRisk = if (suggestion.halfSize) riskPercent / 2.0 else riskPercent
    if (capital <= 0.0 || usedRisk <= 0.0 || suggestion.entry <= 0.0 || suggestion.riskPerShare <= 0.0) {
        return emptySize(usedRisk, "Capital and risk need to be positive numbers.")
    }
    val budget = capital * (usedRisk / 100.0)
    var shares = floor(budget / suggestion.riskPerShare).toInt()
    val maxShares = floor((capital * (maxPositionPercent / 100.0)) / suggestion.entry).toInt()
    if (shares > maxShares) shares = maxShares
    if (shares < 1) {
        return emptySize(
            usedRisk,
            "One share risks more than the loss budget, or more than ${plainPct(maxPositionPercent)} of capital. Skip it.",
        )
    }
    val gain = { target: Double -> abs(target - suggestion.entry) * shares }
    return SizedTrade(
        shares = shares,
        positionValue = shares * suggestion.entry,
        maxLoss = shares * suggestion.riskPerShare,
        gainAtTarget1 = gain(suggestion.target1),
        gainAtTarget2 = suggestion.target2?.let(gain),
        riskPercentUsed = usedRisk,
        blockedReason = null,
    )
}

private fun emptySize(riskPercent: Double, reason: String) = SizedTrade(
    shares = 0,
    positionValue = 0.0,
    maxLoss = 0.0,
    gainAtTarget1 = 0.0,
    gainAtTarget2 = null,
    riskPercentUsed = riskPercent,
    blockedReason = reason,
)
