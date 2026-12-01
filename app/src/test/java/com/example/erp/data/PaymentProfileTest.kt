package com.example.erp.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

/**
 * What a payment profile says out loud.
 *
 * The share block is the only place these values ever leave the device, so the
 * shape of each line matters: the type and bank first, then the document and
 * the number to pay, each on its own labelled line.
 */
class PaymentProfileTest {

    private val pagoMovil = PaymentProfile(
        id = "pm-1",
        type = PaymentProfileType.PAGO_MOVIL,
        nombre = "Ana Pérez",
        telefono = "04141234567",
        documentoTipo = "V",
        documentoNumero = "12345678",
        banco = "Banesco"
    )

    private val cuentaBanco = PaymentProfile(
        id = "cb-1",
        type = PaymentProfileType.CUENTA_BANCO,
        nombre = "Luis Gómez",
        documentoTipo = "E",
        documentoNumero = "87654321",
        banco = "Mercantil",
        numeroCuenta = "01050000000000000000"
    )

    @Test
    fun `pago movil shares type bank document and phone`() {
        assertEquals(
            listOf("Pago móvil · Banesco", "CI: V-12345678", "Teléfono: 04141234567"),
            pagoMovil.shareLines()
        )
    }

    @Test
    fun `the holder name never leaves the device`() {
        // The client needs where to pay and what identifies the account, not the
        // person whose phone it is.
        assertFalse(pagoMovil.shareLines().any { it.contains("Ana Pérez") })
        assertFalse(cuentaBanco.shareLines().any { it.contains("Luis Gómez") })
    }

    @Test
    fun `pago movil without a bank still names the type`() {
        assertEquals(
            listOf("Pago móvil", "CI: V-12345678", "Teléfono: 04141234567"),
            pagoMovil.copy(banco = "").shareLines()
        )
    }

    @Test
    fun `pago movil without a document drops that line`() {
        assertEquals(
            listOf("Pago móvil · Banesco", "Teléfono: 04141234567"),
            pagoMovil.copy(documentoNumero = "").shareLines()
        )
    }

    @Test
    fun `blank fields are dropped from every shared block`() {
        assertEquals(
            listOf("Pago móvil · Banesco", "CI: V-12345678"),
            pagoMovil.copy(telefono = "").shareLines()
        )
        assertEquals(
            listOf("Cuenta de banco · Mercantil", "Cuenta: 01050000000000000000"),
            cuentaBanco.copy(documentoNumero = "").shareLines()
        )
    }

    @Test
    fun `bank account shares type bank document and account number`() {
        assertEquals(
            listOf(
                "Cuenta de banco · Mercantil",
                "Documento: E-87654321",
                "Cuenta: 01050000000000000000"
            ),
            cuentaBanco.shareLines()
        )
    }

    @Test
    fun `a juridical document shares the J prefix under a generic label`() {
        // "J" is not an identity card, so the block does not call it "CI".
        assertEquals(
            listOf("Pago móvil · Banesco", "Documento: J-12345678", "Teléfono: 04141234567"),
            pagoMovil.copy(documentoTipo = "J").shareLines()
        )
    }

    @Test
    fun `summary line lists the identifying fields and skips blanks`() {
        assertEquals("04141234567 · Banesco", pagoMovil.summaryLine)
        assertEquals("01050000000000000000 · Mercantil", cuentaBanco.summaryLine)
        assertEquals("", pagoMovil.copy(telefono = "", banco = "").summaryLine)
        assertEquals("Banesco", pagoMovil.copy(telefono = "").summaryLine)
    }

    @Test
    fun `type labels name each profile type`() {
        assertEquals("Pago móvil", pagoMovil.typeLabel)
        assertEquals("Cuenta de banco", cuentaBanco.typeLabel)
    }
}
