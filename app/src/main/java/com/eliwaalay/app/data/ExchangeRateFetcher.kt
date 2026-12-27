package com.eliwaalay.app.data

import android.content.Context
import android.os.Handler
import android.os.Looper
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.Executors

/**
 * Fetches live exchange rates from open.er-api.com (no API key required)
 * on a background thread. Falls back silently when offline.
 */
object ExchangeRateFetcher {

    private val executor = Executors.newSingleThreadExecutor()
    private val mainHandler = Handler(Looper.getMainLooper())
    private const val ENDPOINT = "https://open.er-api.com/v6/latest/USD"
    private const val SIX_HOURS_MS = 6L * 60L * 60L * 1000L

    data class FetchedRates(
        val eurToUsd: Double,
        val usdToLbp: Double,
        val usdToSyp: Double
    )

    fun refreshIfDue(context: Context) {
        val store = DataStore(context)
        if (!store.autoRatesEnabled) return
        val elapsed = System.currentTimeMillis() - store.lastRatesUpdateTs
        if (elapsed in 0 until SIX_HOURS_MS) return
        fetchAndSave(context, onDone = null)
    }

    fun fetchAndSave(
        context: Context,
        onDone: ((Result<FetchedRates>) -> Unit)?
    ) {
        val appCtx = context.applicationContext
        executor.execute {
            val result = try {
                val conn = (URL(ENDPOINT).openConnection() as HttpURLConnection).apply {
                    connectTimeout = 7000
                    readTimeout = 7000
                    requestMethod = "GET"
                }
                val code = conn.responseCode
                if (code != 200) throw IllegalStateException("HTTP $code")
                val body = conn.inputStream.bufferedReader().use { it.readText() }
                conn.disconnect()

                val json = JSONObject(body)
                val rates = json.getJSONObject("rates")
                val usdToEur = rates.optDouble("EUR", 0.0)
                val eurToUsd = if (usdToEur > 0.0) 1.0 / usdToEur else 1.08
                val usdToLbp = rates.optDouble("LBP", 0.0)
                val usdToSyp = rates.optDouble("SYP", 0.0)

                val store = DataStore(appCtx)
                val finalEurToUsd = ((eurToUsd * 1000.0).toInt() / 1000.0).coerceAtLeast(0.01)
                val finalLbp = if (usdToLbp > 1.0) usdToLbp else store.rateUsdToLbp
                val finalSyp = if (usdToSyp > 1.0) usdToSyp else store.rateUsdToSyp

                store.rateEurToUsd = finalEurToUsd
                store.rateUsdToLbp = finalLbp
                store.rateUsdToSyp = finalSyp
                store.lastRatesUpdateTs = System.currentTimeMillis()

                Result.success(FetchedRates(finalEurToUsd, finalLbp, finalSyp))
            } catch (e: Exception) {
                Result.failure(e)
            }

            if (onDone != null) {
                mainHandler.post { onDone(result) }
            }
        }
    }
}
