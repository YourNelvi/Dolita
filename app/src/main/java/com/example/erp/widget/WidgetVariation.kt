package com.example.erp.widget

import java.util.Locale

internal enum class RateTrend { UP, DOWN, FLAT }

internal data class RateVariation(val trend: RateTrend, val label: String)

/**
 * Percentage change against the previous published rate, ready to paint.
 *
 * Pure so the badge is testable without an Android runtime. Returns null when
 * there is nothing honest to compare against: the parallel rate has no
 * previous value, and dividing by a zero predecessor would produce an
 * infinite number nobody can read.
 */
internal fun rateVariation(current: Double, previous: Double?): RateVariation? {
    if (previous == null || previous <= 0.0) return null

    val change = (current - previous) / previous * 100.0
    // Under half a hundredth of a percent rounds to 0,00%: showing an arrow
    // there would claim a move the numbers do not support.
    val trend = when {
        change > 0.005 -> RateTrend.UP
        change < -0.005 -> RateTrend.DOWN
        else -> RateTrend.FLAT
    }

    val amount = String.format(Locale("es", "VE"), "%.2f", kotlin.math.abs(change))
    val arrow = when (trend) {
        RateTrend.UP -> "▲"
        RateTrend.DOWN -> "▼"
        RateTrend.FLAT -> "•"
    }

    return RateVariation(trend, "$arrow $amount%")
}
