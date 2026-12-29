package com.example.erp.data

import kotlinx.serialization.Serializable
import org.json.JSONArray
import org.json.JSONObject

/**
 * Optional Binance P2P filters for fetching USDT/VES offers.
 *
 * Empty [payTypes] and null/blank [transAmount] preserve the original
 * unfiltered request body.
 */
@Serializable
data class UsdtFilter(
    val payTypes: List<String> = emptyList(),
    val transAmount: String? = null
) {
    /** True when no payment method or transaction amount constraint is active. */
    val isDefault: Boolean
        get() = payTypes.isEmpty() && transAmount.isNullOrBlank()
}

/** Well-known Binance P2P payment identifiers for Venezuela. */
object UsdtPayMethods {
    const val PAGO_MOVIL = "PagoMovil"
    const val BANESCO = "Banesco"
    const val MERCANTIL = "Mercantil"
    const val PROVINCIAL = "Provincial"
    const val BDV = "Bank"
    const val ZELLE = "Zelle"

    /** Ordered list of selectable chips in Settings. */
    val ALL: List<Pair<String, String>> = listOf(
        PAGO_MOVIL to "Pago Móvil",
        BANESCO to "Banesco",
        MERCANTIL to "Mercantil",
        PROVINCIAL to "Provincial",
        BDV to "BDV",
        ZELLE to "Zelle"
    )
}

/**
 * Builds the JSON POST body for Binance P2P `adv/search`.
 *
 * Pure so the exact payload sent to Binance can be verified in JVM tests
 * without network calls.
 */
fun buildUsdtRequestBody(
    tradeType: String,
    filter: UsdtFilter = UsdtFilter()
): String {
    val payTypesArray = JSONArray()
    filter.payTypes
        .map { it.trim() }
        .filter { it.isNotEmpty() }
        .distinct()
        .forEach { payTypesArray.put(it) }

    val json = JSONObject()
        .put("asset", "USDT")
        .put("fiat", "VES")
        .put("merchantCheck", false)
        .put("page", 1)
        .put("rows", 20)
        .put("payTypes", payTypesArray)
        .put("publisherType", JSONObject.NULL)
        .put("tradeType", tradeType)

    val amount = filter.transAmount?.trim()?.takeIf { it.isNotEmpty() }
    if (amount != null) {
        val parsed = amount.replace(",", ".").toDoubleOrNull()
        if (parsed != null && parsed > 0.0) {
            json.put("transAmount", amount.replace(",", "."))
        }
    }
    return json.toString()
}
