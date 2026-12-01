package com.example.erp.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * The threshold field used to fight the user on every keystroke.
 *
 * It was remembered keyed on the stored number, so typing "9" persisted 9.0 and
 * the state was rebuilt as "9.0" — the next digit landed after the decimal
 * point. It also dropped the comma, so "930,50" was stored as 93050, a
 * threshold nobody typed. These cases pin the typing rule the field applies.
 */
class AlertThresholdTextTest {

    @Test
    fun `a comma survives a keystroke`() {
        assertEquals("930,50", AlertThresholdText.sanitize("930,50"))
    }

    @Test
    fun `a dot is read as the decimal separator and shown as a comma`() {
        assertEquals("930,50", AlertThresholdText.sanitize("930.50"))
    }

    @Test
    fun `letters never reach the field`() {
        assertEquals("930", AlertThresholdText.sanitize("9a3b0"))
    }

    @Test
    fun `only the first separator counts`() {
        // The second comma cannot start a second decimal part; the digit that
        // follows it still belongs to the fraction the user is typing.
        assertEquals("9,30", AlertThresholdText.sanitize("9,3,0"))
    }

    @Test
    fun `a fully typed threshold parses with its decimals`() {
        assertEquals(930.5, AlertThresholdText.parse("930,50")!!, 0.0)
    }

    @Test
    fun `a trailing separator already parses as the whole number`() {
        assertEquals(930.0, AlertThresholdText.parse("930,")!!, 0.0)
    }

    @Test
    fun `an empty field is not a number`() {
        assertNull(AlertThresholdText.parse(""))
    }

    @Test
    fun `a lone separator is not a number`() {
        assertNull(AlertThresholdText.parse(","))
    }

    @Test
    fun `a whole stored value reads back without a phantom decimal`() {
        assertEquals("930", AlertThresholdText.format(930.0))
    }

    @Test
    fun `a stored value reads back with the separator the keyboard shows`() {
        assertEquals("930,5", AlertThresholdText.format(930.5))
    }

    @Test
    fun `every stored decimal is kept, not rounded`() {
        assertEquals("1012,51", AlertThresholdText.format(1012.51))
    }

    @Test
    fun `no threshold reads as an empty field`() {
        assertEquals("", AlertThresholdText.format(0.0))
    }

    @Test
    fun `what the user types is what the field shows again`() {
        val typed = "930,50"
        assertEquals("930,5", AlertThresholdText.format(AlertThresholdText.parse(typed)!!))
    }
}
