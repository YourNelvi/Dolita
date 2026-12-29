package com.example.erp.data

import android.content.Context

/**
 * Local-only persistence for the user's Binance P2P filters.
 */
class UsdtFilterStore(context: Context) {

    private val prefs = context.applicationContext
        .getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun load(): UsdtFilter {
        val rawPayTypes = prefs.getString(KEY_PAY_TYPES, "").orEmpty()
        val payTypes = rawPayTypes
            .split(',')
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
        val amount = prefs.getString(KEY_TRANS_AMOUNT, null)?.takeIf { it.isNotBlank() }
        return UsdtFilter(payTypes = payTypes, transAmount = amount)
    }

    fun save(filter: UsdtFilter) {
        val normalizedPayTypes = filter.payTypes
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
            .joinToString(",")
        prefs.edit()
            .putString(KEY_PAY_TYPES, normalizedPayTypes)
            .putString(KEY_TRANS_AMOUNT, filter.transAmount?.trim().orEmpty())
            .apply()
    }

    private companion object {
        const val PREFS = "usdt_filter"
        const val KEY_PAY_TYPES = "pay_types"
        const val KEY_TRANS_AMOUNT = "trans_amount"
    }
}
