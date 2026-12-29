package com.example.erp.data

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UsdtFilterTest {

    @Test
    fun defaultFilter_producesUnfilteredBody() {
        val body = buildUsdtRequestBody("BUY", UsdtFilter())
        val json = JSONObject(body)
        assertEquals("USDT", json.getString("asset"))
        assertEquals("VES", json.getString("fiat"))
        assertEquals("BUY", json.getString("tradeType"))
        assertEquals(0, json.getJSONArray("payTypes").length())
        assertFalse(json.has("transAmount"))
    }

    @Test
    fun customFilter_includesDeduplicatedPayTypesAndAmount() {
        val filter = UsdtFilter(
            payTypes = listOf("PagoMovil", "Banesco", "PagoMovil", "  "),
            transAmount = "5000,50"
        )
        assertFalse(filter.isDefault)
        val json = JSONObject(buildUsdtRequestBody("SELL", filter))
        val payTypes = json.getJSONArray("payTypes")
        assertEquals(2, payTypes.length())
        assertEquals("PagoMovil", payTypes.getString(0))
        assertEquals("Banesco", payTypes.getString(1))
        assertEquals("5000.50", json.getString("transAmount"))
    }

    @Test
    fun blankOrZeroAmount_isOmitted() {
        assertFalse(JSONObject(buildUsdtRequestBody("BUY", UsdtFilter(transAmount = "0"))).has("transAmount"))
        assertFalse(JSONObject(buildUsdtRequestBody("BUY", UsdtFilter(transAmount = "   "))).has("transAmount"))
        assertTrue(UsdtFilter().isDefault)
    }
}
