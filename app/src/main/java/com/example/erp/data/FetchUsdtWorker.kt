package com.example.erp.data

import android.content.Context
import android.util.Log
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.example.erp.notification.NotificationHelper
import com.example.erp.widget.RateWidgetProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Hourly worker that samples the parallel market.
 *
 * Two things changed here. It fetches ONLY the parallel quote — the official
 * rate publishes once a day, so re-downloading it every hour was a request
 * spent on data that cannot have moved. And it refuses to run outside
 * 08:00–21:59 on the device clock, because nobody is trading at 4 AM and the
 * job would exist only to wake the device.
 */
class FetchUsdtWorker(
    context: Context,
    params: WorkerParameters
) : CoroutineWorker(context, params) {

    private val apiRepository = ApiDolarRepository(
        usdtFilterProvider = { UsdtFilterStore(context).load() }
    )
    private val historyStore: RateHistoryStore = FileHistoryStore(
        dir = FileHistoryStore.defaultDir(context),
        zoneId = java.time.ZoneId.systemDefault()
    )

    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        val zone = java.time.ZoneId.systemDefault()
        // A manual refresh from the widget is an explicit request: it ignores
        // the trading window, which exists to keep the scheduled job quiet at
        // night, not to refuse a tap.
        val manual = inputData.getBoolean(KEY_MANUAL, false)
        if (!manual && !RateSchedulePolicy.shouldFetchParallel(System.currentTimeMillis(), zone)) {
            Log.d("FetchUsdtWorker", "Outside the ${RateSchedulePolicy.PARALLEL_WINDOW_START_HOUR}:00-" +
                "${RateSchedulePolicy.PARALLEL_WINDOW_END_HOUR}:00 window on the device clock; nothing to do")
            return@withContext Result.success()
        }

        return@withContext try {
            Log.d("FetchUsdtWorker", "Sampling Paralelo")
            val parQuote = apiRepository.fetchUsdtQuote()
            Log.d("FetchUsdtWorker", "Paralelo fetched: ${parQuote.promedio}")

            // Sample and persist
            historyStore.append(
                listOf(
                    RateSample(
                        fuente = "usdt",
                        nombre = "Paralelo",
                        precio = parQuote.promedio,
                        timestampEpochMillis = System.currentTimeMillis()
                    )
                )
            )

            // Keep the shared cache fresh so the app, the widget and the overlay
            // all read this sample instead of each hitting the network.
            QuotesCache.upsert(applicationContext, parQuote)

            // Update home screen widget
            RateWidgetProvider.updateAllWidgets(applicationContext)

            // Notify only when the number actually moved.
            if (NotificationState.shouldNotifyParallel(applicationContext, parQuote.promedio)) {
                NotificationHelper.showUsdtNotification(
                    context = applicationContext,
                    usdtRate = parQuote.promedio
                )
            } else {
                Log.d("FetchUsdtWorker", "Paralelo unchanged; skipping notification")
            }

            PriceAlertEvaluator.evaluate(applicationContext, PriceAlert.Fuente.PARALELO, parQuote.promedio)

            val officialUsd = QuotesCache.getCached(applicationContext)
                ?.quotes
                ?.firstOrNull { it.fuente == "usd" }
                ?.promedio
            PriceAlertEvaluator.evaluateSpread(
                context = applicationContext,
                parallel = parQuote.promedio,
                official = officialUsd
            )

            Result.success()
        } catch (e: Exception) {
            Log.e("FetchUsdtWorker", "Paralelo fetch failed: ${e.message}")
            Result.retry()
        }
    }

    companion object {
        private const val KEY_MANUAL = "manual"
        private const val MANUAL_WORK_NAME = "manual_usdt_refresh"

        /**
         * One sample right now, requested from the widget's refresh button.
         *
         * Unique work with KEEP: a second tap while the first sample is still
         * running would only add a duplicate request for the same number.
         */
        fun requestManualRefresh(context: Context) {
            val request = OneTimeWorkRequestBuilder<FetchUsdtWorker>()
                .setConstraints(
                    Constraints.Builder()
                        .setRequiredNetworkType(NetworkType.CONNECTED)
                        .build()
                )
                .setInputData(workDataOf(KEY_MANUAL to true))
                .build()

            WorkManager.getInstance(context).enqueueUniqueWork(
                MANUAL_WORK_NAME,
                ExistingWorkPolicy.KEEP,
                request
            )
        }
    }
}