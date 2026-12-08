package com.example.domain

import com.example.model.DigitalListing
import com.example.model.SwapValueComparison
import com.example.model.formatCents
import kotlin.math.abs

data class SwapEvaluation(
    val comparison: SwapValueComparison,
    val deltaCents: Long,
    val suggestedCashBalanceCents: Long,
    val fairnessSummary: String
)

/**
 * Pure P2P barter/swap valuation engine supporting equal, greater, or lesser value item trades
 * with optional cash top-up or cash-back balancing.
 */
object SwapLogicEngine {
    fun evaluateSwap(
        offered: DigitalListing,
        target: DigitalListing
    ): SwapEvaluation {
        val offeredVal = offered.priceCents.coerceAtLeast(0L)
        val targetVal = target.priceCents.coerceAtLeast(0L)
        val delta = offeredVal - targetVal
        val tolerance = (targetVal * 0.05).toLong().coerceAtLeast(50L)

        val comparison = when {
            abs(delta) <= tolerance -> SwapValueComparison.EQUAL
            delta > 0L -> SwapValueComparison.GREATER
            else -> SwapValueComparison.LESSER
        }

        // Positive cashDifferenceCents = proposer pays extra; Negative = recipient pays extra
        val suggestedBalance = targetVal - offeredVal

        val summary = when (comparison) {
            SwapValueComparison.EQUAL ->
                "Matched valuation (${formatCents(offeredVal)} vs ${formatCents(targetVal)}). Straight swap recommended."
            SwapValueComparison.GREATER ->
                "Your item is valued ${formatCents(abs(delta))} higher. You may request ${formatCents(abs(delta))} cash back or offer a straight trade."
            SwapValueComparison.LESSER ->
                "Your item is valued ${formatCents(abs(delta))} lower. You may add ${formatCents(abs(delta))} cash top-up or propose an uneven trade."
        }

        return SwapEvaluation(
            comparison = comparison,
            deltaCents = delta,
            suggestedCashBalanceCents = suggestedBalance,
            fairnessSummary = summary
        )
    }
}
