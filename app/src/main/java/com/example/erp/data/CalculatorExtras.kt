package com.example.erp.data

import java.math.BigDecimal
import java.math.RoundingMode
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale

/**
 * Pure commerce & multi-currency helpers built on `BigDecimal` so rounding is
 * exact and every calculation is unit-testable on the JVM.
 */
object CalculatorExtras {

    val DEFAULT_IVA_PERCENT: BigDecimal = BigDecimal("16")

    private val MONEY_SCALE = 2
    private val RATE_SCALE = 6

    /**
     * Simultaneous conversion of [amount] expressed in [sourceId] ("ves", "usd",
     * "eur", "usdt") into every currency present in [ratesBySource].
     */
    fun convertAll(
        amount: BigDecimal,
        sourceId: String,
        ratesBySource: Map<String, BigDecimal>
    ): Map<String, BigDecimal> {
        if (amount <= BigDecimal.ZERO) return emptyMap()
        val amountInVes: BigDecimal = if (sourceId == "ves") {
            amount
        } else {
            val sourceRate = ratesBySource[sourceId] ?: return emptyMap()
            if (sourceRate <= BigDecimal.ZERO) return emptyMap()
            amount.multiply(sourceRate)
        }

        return buildMap {
            put("ves", amountInVes.setScale(MONEY_SCALE, RoundingMode.HALF_UP))
            for ((fuente, rate) in ratesBySource) {
                if (rate <= BigDecimal.ZERO) continue
                put(
                    fuente,
                    amountInVes.divide(rate, RATE_SCALE, RoundingMode.HALF_UP)
                        .setScale(MONEY_SCALE, RoundingMode.HALF_UP)
                )
            }
        }
    }

    /** Adds [ivaPercent] (defaults to 16% Venezuela IVA) to [subtotal]. */
    fun applyIva(
        subtotal: BigDecimal,
        ivaPercent: BigDecimal = DEFAULT_IVA_PERCENT
    ): BigDecimal {
        if (subtotal <= BigDecimal.ZERO) return BigDecimal.ZERO.setScale(MONEY_SCALE)
        val factor = BigDecimal.ONE.add(
            ivaPercent.divide(BigDecimal("100"), RATE_SCALE, RoundingMode.HALF_UP)
        )
        return subtotal.multiply(factor).setScale(MONEY_SCALE, RoundingMode.HALF_UP)
    }

    /** Adds a percentage [commissionPercent] fee to [amount]. */
    fun applyCommission(
        amount: BigDecimal,
        commissionPercent: BigDecimal
    ): BigDecimal {
        if (amount <= BigDecimal.ZERO) return BigDecimal.ZERO.setScale(MONEY_SCALE)
        val clamped = commissionPercent.max(BigDecimal.ZERO)
        val factor = BigDecimal.ONE.add(
            clamped.divide(BigDecimal("100"), RATE_SCALE, RoundingMode.HALF_UP)
        )
        return amount.multiply(factor).setScale(MONEY_SCALE, RoundingMode.HALF_UP)
    }

    /**
     * Change (vuelto) when a customer pays [paid] for a [total].
     * Positive means change due back; negative means amount still owed.
     */
    fun calculateChange(total: BigDecimal, paid: BigDecimal): BigDecimal =
        paid.subtract(total).setScale(MONEY_SCALE, RoundingMode.HALF_UP)

    /**
     * Mixed payment breakdown: customer owes [totalInForeign] (e.g. USD) and
     * pays [paidInForeign] in foreign cash; returns the remainder due in both
     * foreign currency and bolívares at [rate].
     */
    data class MixedPaymentResult(
        val remainingForeign: BigDecimal,
        val remainingVes: BigDecimal
    )

    fun calculateMixedPayment(
        totalInForeign: BigDecimal,
        paidInForeign: BigDecimal,
        rate: BigDecimal
    ): MixedPaymentResult {
        val remaining = totalInForeign.subtract(paidInForeign)
            .max(BigDecimal.ZERO)
            .setScale(MONEY_SCALE, RoundingMode.HALF_UP)
        val remainingVes = if (rate > BigDecimal.ZERO) {
            remaining.multiply(rate).setScale(MONEY_SCALE, RoundingMode.HALF_UP)
        } else {
            BigDecimal.ZERO.setScale(MONEY_SCALE)
        }
        return MixedPaymentResult(
            remainingForeign = remaining,
            remainingVes = remainingVes
        )
    }

    /**
     * Formats a one-tap share message combining the calculated amount in Bs
     * (and optionally foreign currency) with a saved [PaymentProfile].
     */
    fun buildAmountWithPaymentShareText(
        vesAmount: BigDecimal,
        foreignLabel: String? = null,
        foreignAmount: BigDecimal? = null,
        rateLabel: String? = null,
        profile: PaymentProfile
    ): String {
        val bsFormatted = formatEsVe(vesAmount)
        return buildString {
            append("Monto a pagar: Bs. ").append(bsFormatted)
            if (foreignAmount != null && !foreignLabel.isNullOrBlank()) {
                append(" (").append(foreignLabel).append(' ').append(formatEsVe(foreignAmount)).append(')')
            }
            if (!rateLabel.isNullOrBlank()) {
                appendLine()
                append("Tasa: ").append(rateLabel)
            }
            appendLine()
            appendLine()
            append(profile.shareLines().joinToString("\n"))
        }.trim()
    }

    private fun formatEsVe(value: BigDecimal): String {
        val symbols = DecimalFormatSymbols(Locale.forLanguageTag("es-VE")).apply {
            decimalSeparator = ','
            groupingSeparator = '.'
        }
        return DecimalFormat("#,##0.00", symbols).format(value.setScale(MONEY_SCALE, RoundingMode.HALF_UP))
    }
}
