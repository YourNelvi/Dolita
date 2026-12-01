package com.example.erp.ui

import com.example.erp.data.DolarQuote
import com.example.erp.data.PaymentProfile
import com.example.erp.data.PaymentProfileType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneId
import java.util.Locale

/**
 * The share payload has an optional payment block: the caption is the figure
 * and, when the user keeps a profile, the account to pay it into. The payment
 * block travels in the caption only — the picture is the part that gets
 * forwarded past the chat the sender chose. Both payloads are pinned here byte
 * for byte, because the reader of a shared message has no way to ask what the
 * app meant.
 */
class ShareContentTest {

    private val usLocale: Locale = Locale.US
    private val caracas: ZoneId = ZoneId.of("America/Caracas")

    /** 2026-08-18T14:32:00-04:00. */
    private val nowMillis = 1_787_077_920_000L

    private val quote = DolarQuote(
        fuente = "usd",
        nombre = "Dólar (BCV)",
        promedio = 773.3112,
        anterior = 772.54,
        variacion = 0.099,
        fechaActualizacion = "2026-08-18"
    )

    private val pagoMovil = PaymentProfile(
        id = "pm-1",
        type = PaymentProfileType.PAGO_MOVIL,
        nombre = "Ana Pérez",
        telefono = "04141234567",
        documentoTipo = "V",
        documentoNumero = "12345678",
        banco = "Banesco"
    )

    private fun rate(payment: PaymentProfile? = null): ShareContent? =
        RateShareText.content(
            quote = quote,
            highPrecision = false,
            zoneId = caracas,
            locale = usLocale,
            nowMillis = nowMillis,
            payment = payment
        )

    private fun calculation(payment: PaymentProfile? = null): ShareContent? =
        CalculatorShareText.content(
            quote = quote,
            bolivaresDigits = "123456",
            divisaDigits = "158",
            highPrecision = false,
            zoneId = caracas,
            locale = usLocale,
            nowMillis = nowMillis,
            payment = payment
        )

    @Test
    fun `a rate without payment keeps the current payload`() {
        val expected = """
            Dólar (BCV)
            Bs 773.31
        """.trimIndent()

        assertEquals(expected, rate()!!.toText())
        assertEquals(
            expected,
            RateShareText.build(
                quote = quote,
                highPrecision = false,
                zoneId = caracas,
                locale = usLocale,
                nowMillis = nowMillis
            )
        )
    }

    @Test
    fun `a calculation without payment keeps the current payload`() {
        val expected = """
            Dólar (BCV)
            USD 1,58 = Bs 1.234,56
            Tasa: Bs 773.31
        """.trimIndent()

        assertEquals(expected, calculation()!!.toText())
        assertEquals(
            expected,
            CalculatorShareText.build(
                quote = quote,
                bolivaresDigits = "123456",
                divisaDigits = "158",
                highPrecision = false,
                zoneId = caracas,
                locale = usLocale,
                nowMillis = nowMillis
            )
        )
    }

    @Test
    fun `a payment profile adds its block after the rate`() {
        val text = rate(pagoMovil)!!.toText()

        val expected = """
            Dólar (BCV)
            Bs 773.31

            Datos de pago:
            Pago móvil · Banesco
            CI: V-12345678
            Teléfono: 04141234567
        """.trimIndent()

        assertEquals(expected, text)
        assertEquals("Teléfono: 04141234567", text.lines().last())
    }

    @Test
    fun `the caption carries no date and no hour`() {
        // The day and the hour live on the card; the caption closes with the
        // conversion instead of a timestamp.
        val text = rate(pagoMovil)!!.toText()

        assertFalse("expected no date in: $text", text.contains("18/08/2026"))
        assertFalse("expected no hour in: $text", text.contains("14:32"))
    }

    @Test
    fun `a calculation carries the payment block too`() {
        val text = calculation(pagoMovil)!!.toText()

        assertTrue("expected the payment header in: $text", text.contains("Datos de pago:"))
        assertTrue("expected the bank in: $text", text.contains("Pago móvil · Banesco"))
        assertTrue("expected the document in: $text", text.contains("CI: V-12345678"))
        assertTrue("expected the phone in: $text", text.contains("Teléfono: 04141234567"))
        assertFalse("expected no holder name in: $text", text.contains("Ana Pérez"))
        assertEquals("Teléfono: 04141234567", text.lines().last())
    }

    @Test
    fun `the card never carries the payment block`() {
        val content = calculation(pagoMovil)!!
        val card = content.toCard()!!

        assertEquals("Dólar (BCV)", card.title)
        assertEquals(listOf("USD 1,58 = Bs 1.234,56", "Tasa: Bs 773.31"), card.body)
        assertEquals("Tasa del 18/08/2026 · 14:32", card.footnote)

        // The account travels in the message only: a picture is forwarded past
        // the chat the sender chose, and an account number does not come back.
        val drawn = (listOf(card.title) + card.body + card.footnote).joinToString("\n")
        assertFalse("expected no payment header on the card: $drawn", drawn.contains("Datos de pago"))
        assertFalse("expected no phone on the card: $drawn", drawn.contains("04141234567"))
        assertFalse("expected no document on the card: $drawn", drawn.contains("12345678"))
        assertTrue(
            "expected the caption to keep the payment block",
            content.toText().contains("Datos de pago:")
        )
    }

    @Test
    fun `a content without a figure is not a card`() {
        val empty = ShareContent(
            title = "Dólar (BCV)",
            body = emptyList(),
            footnote = "Tasa del 18/08/2026 · 14:32"
        )

        assertNull(empty.toCard())
    }

    @Test
    fun `an unavailable quote yields no content`() {
        assertNull(
            RateShareText.content(
                quote = null,
                highPrecision = false,
                zoneId = caracas,
                locale = usLocale,
                nowMillis = nowMillis
            )
        )
        assertNull(
            CalculatorShareText.content(
                quote = null,
                bolivaresDigits = "123456",
                divisaDigits = "158",
                highPrecision = false,
                zoneId = caracas,
                locale = usLocale,
                nowMillis = nowMillis
            )
        )
    }
}
