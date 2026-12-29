package com.example.erp.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PriceAlertSpreadTest {

    @Test
    fun spreadPercent_computesGapOrReturnsNull() {
        val gap = PriceAlert.spreadPercent(parallel = 120.0, official = 100.0)!!
        assertEquals(20.0, gap, 0.001)
        assertNull(PriceAlert.spreadPercent(parallel = null, official = 100.0))
        assertNull(PriceAlert.spreadPercent(parallel = 120.0, official = 0.0))
    }

    @Test
    fun shouldFireSpread_isEdgeTriggered() {
        assertTrue(PriceAlert.shouldFireSpread(true, 14.9, 15.0, 15.0))
        assertFalse(PriceAlert.shouldFireSpread(true, 15.0, 16.0, 15.0))
        assertFalse(PriceAlert.shouldFireSpread(true, null, 16.0, 15.0))
        assertFalse(PriceAlert.shouldFireSpread(false, 10.0, 20.0, 15.0))
        assertTrue(PriceAlert.shouldRearmSpread(14.0, 15.0))
        assertFalse(PriceAlert.shouldRearmSpread(15.0, 15.0))
    }
}
