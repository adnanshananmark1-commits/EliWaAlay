package com.eliwaalay.app.data

import android.content.Context
import android.os.Handler
import android.os.Looper
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.Executors

/**
 * Fetches live exchange rates on a background thread:
 * - Syrian Pound (SYP) parallel/market rate from https://sp-today.com/currency/us-dollar (Damascus sell price)
 * - EUR and LBP rates from https://open.er-api.com/v6/latest/USD
 *
 * Automatically refreshes at most once every 4 hours when online and autoRatesEnabled is true.
 * Falls back silently when offline without overwriting existing saved rates.
 */
object ExchangeRateFetcher {

    private val executor = Executors.newSingleThreadExecutor()
    private val mainHandler = Handler(Looper.getMainLooper())
    private const val SP_TODAY_URL = "https://sp-today.com/currency/us-dollar"
    private const val OPEN_ER_API_URL = "https://open.er-api.com/v6/latest/USD"
    private const val FOUR_HOURS_MS = 4L * 60L * 60L * 1000L
    private const val USER_AGENT =
        "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Mobile Safari/537.36"

    private val DAMASCUS_REGEX = Regex(
        """damascus\\?":\{[^}]*?buy\\?":(\d+(?:\.\d+)?)[^}]*?sell\\?":(\d+(?:\.\d+)?)"""
    )

    data class FetchedRates(
        val eurToUsd: Double,
        val usdToLbp: Double,
        val usdToSyp: Double,
        val sypFromSpToday: Boolean
    )

    fun refreshIfDue(context: Context) {
        val store = DataStore(context)
        if (!store.autoRatesEnabled) return
        val elapsed = System.currentTimeMillis() - store.lastRatesUpdateTs
        if (elapsed in 0 until FOUR_HOURS_MS) return
        fetchAndSave(context, onDone = null)
    }

    private fun fetchSpTodaySyp(): Double? {
        return try {
            val conn = (URL(SP_TODAY_URL).openConnection() as HttpURLConnection).apply {
                connectTimeout = 9000
                readTimeout = 9000
                requestMethod = "GET"
                setRequestProperty("User-Agent", USER_AGENT)
                setRequestProperty("Accept", "text/html,application/xhtml+xml")
            }
            val code = conn.responseCode
            if (code != 200) {
                conn.disconnect()
                return null
            }
            val html = conn.inputStream.bufferedReader().use { it.readText() }
            conn.disconnect()

            val match = DAMASCUS_REGEX.find(html)
            if (match != null) {
                val buy = match.groupValues[1].toDoubleOrNull()
                val sell = match.groupValues[2].toDoubleOrNull()
                val chosen = sell ?: buy
                if (chosen != null && chosen > 1000.0) {
                    return chosen
                }
            }
            // Fallback: check meta description for new lira value and convert x100 if needed
            val metaMatch = Regex("""مبيع\s+(\d+(?:\.\d+)?)\s+ليرة جديدة""").find(html)
            val newLiraSell = metaMatch?.groupValues?.getOrNull(1)?.toDoubleOrNull()
            if (newLiraSell != null && newLiraSell > 10.0) {
                return newLiraSell * 100.0
            }
            null
        } catch (_: Exception) {
            null
        }
    }

    private fun fetchOpenErRates(): Pair<Double, Double>? {
        return try {
            val conn = (URL(OPEN_ER_API_URL).openConnection() as HttpURLConnection).apply {
                connectTimeout = 7000
                readTimeout = 7000
                requestMethod = "GET"
            }
            val code = conn.responseCode
            if (code != 200) {
                conn.disconnect()
                return null
            }
            val body = conn.inputStream.bufferedReader().use { it.readText() }
            conn.disconnect()

            val rates = JSONObject(body).getJSONObject("rates")
            val usdToEur = rates.optDouble("EUR", 0.0)
            val eurToUsd = if (usdToEur > 0.0) ((1.0 / usdToEur) * 1000.0).toInt() / 1000.0 else 0.0
            val usdToLbp = rates.optDouble("LBP", 0.0)
            Pair(eurToUsd, usdToLbp)
        } catch (_: Exception) {
            null
        }
    }

    fun fetchAndSave(
        context: Context,
        onDone: ((Result<FetchedRates>) -> Unit)?
    ) {
        val appCtx = context.applicationContext
        executor.execute {
            val store = DataStore(appCtx)
            val sypFromSp = fetchSpTodaySyp()
            val erRates = fetchOpenErRates()

            val result = if (sypFromSp != null || erRates != null) {
                val finalEurToUsd = if (erRates != null && erRates.first > 0.01) erRates.first else store.rateEurToUsd
                val finalLbp = if (erRates != null && erRates.second > 1.0) erRates.second else store.rateUsdToLbp
                val finalSyp = sypFromSp ?: store.rateUsdToSyp

                store.rateEurToUsd = finalEurToUsd
                store.rateUsdToLbp = finalLbp
                store.rateUsdToSyp = finalSyp
                store.lastRatesUpdateTs = System.currentTimeMillis()

                Result.success(
                    FetchedRates(
                        eurToUsd = finalEurToUsd,
                        usdToLbp = finalLbp,
                        usdToSyp = finalSyp,
                        sypFromSpToday = sypFromSp != null
                    )
                )
            } else {
                Result.failure(IllegalStateException("Offline or unable to reach rate sources"))
            }

            if (onDone != null) {
                mainHandler.post { onDone(result) }
            }
        }
    }
}
