package com.splitsmart.data.repository

import com.splitsmart.data.model.CurrencyRate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.URL

class CurrencyRepository {

    // Fallback static rates (INR base)
    private val fallbackRates = mapOf(
        "USD" to 0.012, "EUR" to 0.011, "GBP" to 0.0094,
        "AED" to 0.044, "JPY" to 1.78,  "AUD" to 0.018,
        "CAD" to 0.016, "SGD" to 0.016, "CHF" to 0.011,
        "CNY" to 0.086, "THB" to 0.42,  "MYR" to 0.056,
        "SAR" to 0.045, "INR" to 1.0
    )

    private var cachedRates: Map<String, Double> = fallbackRates

    suspend fun fetchRates(): Map<String, Double> = withContext(Dispatchers.IO) {
        try {
            val url    = URL("https://open.er-api.com/v6/latest/INR")
            val conn   = url.openConnection()
            conn.connectTimeout = 5000
            conn.readTimeout    = 5000
            val json   = conn.getInputStream().bufferedReader().readText()
            val obj    = JSONObject(json)
            val ratesObj = obj.getJSONObject("rates")
            val map = mutableMapOf<String, Double>()
            ratesObj.keys().forEach { key ->
                map[key] = ratesObj.getDouble(key)
            }
            cachedRates = map
            map
        } catch (e: Exception) {
            fallbackRates
        }
    }

    fun getCachedRates(): Map<String, Double> = cachedRates

    fun convert(amount: Double, from: String, to: String): Double {
        val fromRate = cachedRates[from] ?: return 0.0
        val toRate   = cachedRates[to]   ?: return 0.0
        return (amount * toRate) / fromRate
    }

    fun getRate(from: String, to: String): Double {
        val fromRate = cachedRates[from] ?: return 0.0
        val toRate   = cachedRates[to]   ?: return 0.0
        return toRate / fromRate
    }

    fun getQuickRates(): List<CurrencyRate> {
        val quickCodes = listOf("USD", "EUR", "GBP", "AED", "JPY", "SGD")
        return quickCodes.mapNotNull { code ->
            cachedRates[code]?.let { rate -> CurrencyRate(code, rate) }
        }
    }

    fun getAllCurrencies(): List<String> = cachedRates.keys.sorted()
}
