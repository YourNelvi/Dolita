package com.example.erp.widget

import org.junit.Assert.assertEquals
import org.junit.Test

class WidgetRateTest {

    @Test
    fun `every rate keeps the source id the quotes and the history already use`() {
        assertEquals("usd", WidgetRate.USD.sourceId)
        assertEquals("eur", WidgetRate.EUR.sourceId)
        assertEquals("usdt", WidgetRate.USDT.sourceId)
    }

    @Test
    fun `the three rates stay distinct`() {
        val ids = WidgetRate.entries.map { it.sourceId }
        val titles = WidgetRate.entries.map { it.title }

        assertEquals(WidgetRate.entries.size, ids.toSet().size)
        assertEquals(WidgetRate.entries.size, titles.toSet().size)
    }

    @Test
    fun `every widget title names the source it shows`() {
        assertEquals("Dólar BCV", WidgetRate.USD.title)
        assertEquals("Euro BCV", WidgetRate.EUR.title)
        assertEquals("Paralelo USDT", WidgetRate.USDT.title)
    }
}
