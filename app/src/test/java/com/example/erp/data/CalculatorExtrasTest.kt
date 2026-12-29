package com.example.erp.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.math.BigDecimal

class CalculatorExtrasTest {

    @Test
    fun convertAll_convertsFromUsdAcrossAllCurrencies() {
        val rates = mapOf(
            "usd" to BigDecimal("100"),
            "eur" to BigDecimal("120"),
            "usdt" to BigDecimal("125")
        )
        val out = CalculatorExtras.convertAll(BigDecimal("10"), "usd", rates)
        assertEquals(BigDecimal("1000.00"), out["ves"])
        assertEquals(BigDecimal("10.00"), out["usd"])
        assertEquals(BigDecimal("8.33"), out["eur"])
        assertEquals(BigDecimal("8.00"), out["usdt"])
    }

    @Test
    fun applyIvaAndCommission_roundHalfUp() {
        assertEquals(BigDecimal("116.00"), CalculatorExtras.applyIva(BigDecimal("100")))
        assertEquals(BigDecimal("105.40"), CalculatorExtras.applyCommission(BigDecimal("100"), BigDecimal("5.4")))
        assertEquals(BigDecimal("100.00"), CalculatorExtras.applyCommission(BigDecimal("100"), BigDecimal("-2")))
    }

    @Test
    fun calculateChange_andMixedPayment() {
        assertEquals(BigDecimal("15.50"), CalculatorExtras.calculateChange(BigDecimal("84.50"), BigDecimal("100")))
        assertEquals(BigDecimal("-4.50"), CalculatorExtras.calculateChange(BigDecimal("84.50"), BigDecimal("80")))

        val mixed = CalculatorExtras.calculateMixedPayment(
            totalInForeign = BigDecimal("50"),
            paidInForeign = BigDecimal("20"),
            rate = BigDecimal("100")
        )
        assertEquals(BigDecimal("30.00"), mixed.remainingForeign)
        assertEquals(BigDecimal("3000.00"), mixed.remainingVes)
    }

    @Test
    fun buildAmountWithPaymentShareText_combinesAmountAndProfile() {
        val profile = PaymentProfile(
            id = "p1",
            type = PaymentProfileType.PAGO_MOVIL,
            telefono = "04141234567",
            documentoTipo = "V",
            documentoNumero = "12345678",
            banco = "Banesco"
        )
        val text = CalculatorExtras.buildAmountWithPaymentShareText(
            vesAmount = BigDecimal("1500.5"),
            foreignLabel = "USD",
            foreignAmount = BigDecimal("15"),
            rateLabel = "100,03 Bs/USD",
            profile = profile
        )
        assertTrue(text.contains("Bs. 1.500,50"))
        assertTrue(text.contains("USD 15,00"))
        assertTrue(text.contains("04141234567"))
        assertTrue(text.contains("Banesco"))
    }
}
