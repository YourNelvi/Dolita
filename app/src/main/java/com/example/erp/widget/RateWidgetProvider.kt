package com.example.erp.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.os.SystemClock
import android.view.View
import android.widget.RemoteViews
import com.example.erp.MainActivity
import com.example.erp.R
import com.example.erp.data.ApiDolarRepository
import com.example.erp.data.CachedDolarRepository
import com.example.erp.data.DolarQuote
import com.example.erp.data.FetchUsdtWorker
import com.example.erp.data.FileHistoryStore
import com.example.erp.data.QuotesCache
import com.example.erp.data.RateSchedulePolicy
import com.example.erp.notification.NotificationHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.text.NumberFormat
import java.util.Locale

/**
 * Paints one rate per widget, with one provider per rate so the launcher's
 * picker is where the choice is made.
 *
 * The base class is the dollar on purpose: it keeps the component name the app
 * already shipped, so widgets placed before the split stay on the home screen
 * instead of disappearing when this version installs.
 */
open class RateWidgetProvider : AppWidgetProvider() {

    /** Rate this receiver paints. [EurRateWidgetProvider] and [UsdtRateWidgetProvider] override it. */
    protected open val rate: WidgetRate = WidgetRate.USD

    /**
     * A receiver returns as soon as onUpdate does, and the launcher is free to
     * take the process away right after. goAsync() keeps it alive until the
     * rate is painted, and finish() hands the result back. Without it the paint
     * lost the race against the system and the widget could show the previous
     * rate, or nothing, right after a refresh.
     */
    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                for (appWidgetId in appWidgetIds) {
                    updateWidget(context, appWidgetManager, appWidgetId, rate)
                }
            } finally {
                pendingResult.finish()
            }
        }
    }

    /**
     * The refresh button: a manual sample of the parallel rate, the same one
     * the in-app card offers. The tap is acknowledged immediately by repainting
     * the footer; the worker repaints again with the fresh number when it ends.
     */
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == ACTION_REFRESH_USDT) {
            FetchUsdtWorker.requestManualRefresh(context)

            val pendingResult = goAsync()
            CoroutineScope(Dispatchers.IO).launch {
                try {
                    val manager = AppWidgetManager.getInstance(context)
                    val ids = manager.getAppWidgetIds(
                        ComponentName(context, UsdtRateWidgetProvider::class.java)
                    )
                    for (id in ids) {
                        updateWidget(
                            context,
                            manager,
                            id,
                            WidgetRate.USDT,
                            footerOverride = "Actualizando…",
                            // Only the acknowledgement: the worker does the
                            // download, so this paint must not start one of
                            // its own inside the receiver's ten-second window.
                            allowNetworkFetch = false
                        )
                    }
                } finally {
                    pendingResult.finish()
                }
            }
            return
        }

        super.onReceive(context, intent)
    }

    companion object {

        /** Broadcast sent by the parallel widget's refresh button. */
        const val ACTION_REFRESH_USDT = "com.example.erp.widget.ACTION_REFRESH_USDT"

        // The refresh PendingIntent must not collide with the tap that opens
        // the app: same widget id plus a fixed offset keeps both stable.
        private const val REFRESH_REQUEST_CODE_OFFSET = 100_000

        private val COLOR_UP = Color.parseColor("#4ADE80")
        private val COLOR_DOWN = Color.parseColor("#F87171")
        private val COLOR_FLAT = Color.parseColor("#9A9AA5")

        /**
         * Repaints every placed widget, of every rate.
         *
         * Suspending on purpose: the workers call it from their own coroutine
         * and the paint has to be done before they return, or WorkManager can
         * stop the process with the update still pending.
         */
        suspend fun updateAllWidgets(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            for ((provider, rate) in PROVIDERS) {
                val ids = manager.getAppWidgetIds(ComponentName(context, provider))
                for (id in ids) {
                    updateWidget(context, manager, id, rate)
                }
            }
        }

        private val PROVIDERS = listOf(
            RateWidgetProvider::class.java to WidgetRate.USD,
            EurRateWidgetProvider::class.java to WidgetRate.EUR,
            UsdtRateWidgetProvider::class.java to WidgetRate.USDT
        )

        private const val SPARKLINE_SAMPLES = 24
        private const val SPARKLINE_WIDTH_PX = 320
        private const val SPARKLINE_HEIGHT_PX = 56

        /**
         * The parallel widget mirrors the in-app countdown card: a clock to the
         * next scheduled sample.
         *
         * A `Chronometer` ticks on its own, so the widget does not need a
         * repaint every second — and it stays correct while the phone sleeps,
         * because it counts elapsed real time. There is deliberately no
         * progress bar: `RemoteViews` cannot animate, so a bar would sit frozen
         * at the value of the last repaint and promise a movement it never
         * makes. The clock alone tells the truth.
         */
        private fun paintCountdown(views: RemoteViews, quote: DolarQuote?) {
            val lastFetchMillis = quote?.let {
                RateSchedulePolicy.parseUsdtFetchMillis(it.fechaActualizacion)
            }
            if (quote == null || lastFetchMillis == null) {
                // Nothing sampled yet: a ticking clock with no anchor would be
                // a lie, so the slot stays empty.
                views.setViewVisibility(R.id.widget_countdown, View.GONE)
                return
            }

            val countdown = RateSchedulePolicy.usdtCountdown(
                nowMillis = System.currentTimeMillis(),
                lastFetchMillis = lastFetchMillis
            )
            views.setViewVisibility(R.id.widget_countdown, View.VISIBLE)
            views.setChronometerCountDown(R.id.widget_countdown, true)
            views.setChronometer(
                R.id.widget_countdown,
                SystemClock.elapsedRealtime() + countdown.remainingMillis,
                "%s",
                true
            )
        }

        private suspend fun updateWidget(
            context: Context,
            manager: AppWidgetManager,
            appWidgetId: Int,
            rate: WidgetRate,
            footerOverride: String? = null,
            allowNetworkFetch: Boolean = true
        ) {
            val views = RemoteViews(context.packageName, R.layout.widget_rate)

            // Tapping the widget opens the app on the same rate it shows.
            val intent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
                putExtra(NotificationHelper.EXTRA_RATE_SOURCE, rate.sourceId)
            }
            // One PendingIntent per widget. The extras differ, and an Intent's
            // filterEquals ignores extras, so a shared request code would give
            // every widget the rate of whichever one was painted last.
            val pendingIntent = PendingIntent.getActivity(
                context, appWidgetId, intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_title, pendingIntent)
            views.setOnClickPendingIntent(R.id.widget_price, pendingIntent)

            views.setTextViewText(R.id.widget_title, rate.title)

            if (rate.manualRefresh) {
                views.setViewVisibility(R.id.widget_refresh, View.VISIBLE)
                val refreshIntent = Intent(context, UsdtRateWidgetProvider::class.java).apply {
                    action = ACTION_REFRESH_USDT
                }
                val refreshPendingIntent = PendingIntent.getBroadcast(
                    context,
                    appWidgetId + REFRESH_REQUEST_CODE_OFFSET,
                    refreshIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                views.setOnClickPendingIntent(R.id.widget_refresh, refreshPendingIntent)
            } else {
                views.setViewVisibility(R.id.widget_refresh, View.GONE)
            }

            // Paint from what is already stored. The widget used to fetch on
            // every update — once per placed instance, so three widgets on a
            // home screen meant three requests every time the launcher decided
            // to refresh, to redraw a rate that publishes once a day. The
            // scheduled workers keep the cache current and push an update when
            // they do; the fetch below is only the cold-start fallback.
            try {
                val cached = QuotesCache.getCached(context.applicationContext)
                val quotes = cached?.quotes?.takeIf { it.isNotEmpty() }
                    ?: if (allowNetworkFetch) {
                        runCatching {
                            CachedDolarRepository(
                                ApiDolarRepository(
                                    usdtFilterProvider = {
                                        com.example.erp.data.UsdtFilterStore(context.applicationContext).load()
                                    }
                                ),
                                context.applicationContext
                            ).getQuotes()
                        }.getOrDefault(emptyList())
                    } else {
                        emptyList()
                    }

                val fmt = NumberFormat.getNumberInstance(Locale("es", "VE")).apply {
                    minimumFractionDigits = 2
                    maximumFractionDigits = 2
                }

                // The trend comes from the stored history, never from another
                // request, and only the samples of this widget's rate.
                val history = runCatching {
                    FileHistoryStore(
                        dir = com.example.erp.data.FileHistoryStore.defaultDir(context),
                        zoneId = java.time.ZoneId.systemDefault()
                    )
                }.getOrNull()?.let { store ->
                    runCatching { store.readCurrentYear() }.getOrDefault(emptyList())
                } ?: emptyList()

                val rateSamples = history.filter { it.fuente == rate.sourceId }
                    .sortedBy { it.timestampEpochMillis }

                val quote = quotes.firstOrNull { it.fuente == rate.sourceId }

                // BCV publishes the value it is compared against; the parallel
                // market does not, so its badge compares the last two stored
                // samples — the same two points the sparkline draws.
                val prices = rateSamples.map { it.precio }
                val previous = quote?.anterior
                val variation = when {
                    quote != null && previous != null -> rateVariation(quote.promedio, previous)
                    prices.size >= 2 -> rateVariation(prices.last(), prices[prices.size - 2])
                    else -> null
                }

                views.setTextViewText(R.id.widget_variation, variation?.label ?: "")
                views.setTextColor(
                    R.id.widget_variation,
                    when (variation?.trend) {
                        RateTrend.UP -> COLOR_UP
                        RateTrend.DOWN -> COLOR_DOWN
                        RateTrend.FLAT, null -> COLOR_FLAT
                    }
                )
                views.setTextViewText(
                    R.id.widget_price,
                    quote?.let { "Bs ${fmt.format(it.promedio)}" } ?: "--"
                )

                if (rate.manualRefresh) {
                    paintCountdown(views, quote)
                }

                val now = java.time.LocalTime.now()
                    .format(java.time.format.DateTimeFormatter.ofPattern("HH:mm"))
                views.setTextViewText(
                    R.id.widget_footer,
                    footerOverride ?: rate.autoUpdateLabel ?: "Act. $now"
                )

                val samples = rateSamples.takeLast(SPARKLINE_SAMPLES).map { it.precio }
                val sparkline = WidgetSparkline.render(
                    samples,
                    SPARKLINE_WIDTH_PX,
                    SPARKLINE_HEIGHT_PX
                )
                views.setImageViewBitmap(R.id.widget_sparkline, sparkline)
                views.setContentDescription(
                    R.id.widget_sparkline,
                    "Gráfico de tendencia de ${rate.sourceId.uppercase()}"
                )
                views.setContentDescription(
                    R.id.widget_price,
                    quote?.let { "${rate.sourceId.uppercase()}: Bs ${fmt.format(it.promedio)}" }
                        ?: "${rate.sourceId.uppercase()}: sin datos"
                )
            } catch (e: Exception) {
                views.setTextViewText(R.id.widget_price, "--")
                views.setTextViewText(R.id.widget_footer, footerOverride ?: "Sin conexión")
            }

            manager.updateAppWidget(appWidgetId, views)
        }
    }
}
