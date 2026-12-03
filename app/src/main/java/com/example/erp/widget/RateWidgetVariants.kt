package com.example.erp.widget

/**
 * The euro and the parallel rate each get their own app-widget provider, so
 * they appear as separate entries in the launcher's picker. See [WidgetRate]
 * for why the choice cannot live in a configuration screen.
 */
class EurRateWidgetProvider : RateWidgetProvider() {
    override val rate: WidgetRate = WidgetRate.EUR
}

class UsdtRateWidgetProvider : RateWidgetProvider() {
    override val rate: WidgetRate = WidgetRate.USDT
}
