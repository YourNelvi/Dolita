package com.example.erp.widget

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class WidgetVariationTest {

    @Test
    fun `a rise is reported with an up arrow and a comma decimal`() {
        val variation = rateVariation(current = 36.50, previous = 36.30)!!

        assertEquals(RateTrend.UP, variation.trend)
        assertEquals("▲ 0,55%", variation.label)
    }

    @Test
    fun `a fall is reported with a down arrow`() {
        val variation = rateVariation(current = 39.80, previous = 40.00)!!

        assertEquals(RateTrend.DOWN, variation.trend)
        assertEquals("▼ 0,50%", variation.label)
    }

    @Test
    fun `a move too small to matter is flat`() {
        val variation = rateVariation(current = 36.50, previous = 36.501)!!

        assertEquals(RateTrend.FLAT, variation.trend)
        assertEquals("• 0,00%", variation.label)
    }

    @Test
    fun `no previous value means no badge`() {
        assertNull(rateVariation(current = 41.20, previous = null))
    }

    @Test
    fun `a previous value of zero cannot be divided by`() {
        assertNull(rateVariation(current = 41.20, previous = 0.0))
    }
}
