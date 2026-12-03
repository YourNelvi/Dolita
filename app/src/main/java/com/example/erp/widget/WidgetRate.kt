package com.example.erp.widget

import com.example.erp.data.RateSchedulePolicy

/**
 * The single rate a widget is pinned to.
 *
 * Each variant is its own app-widget provider, so the launcher's widget picker
 * offers "Dólar BCV", "Euro BCV" and "Paralelo USDT" as separate entries. The
 * alternative —one provider with a configuration screen— is not reliable:
 * several launchers (MIUI among them) add the widget without ever opening the
 * configure activity, so the reader would get a widget with no way to choose.
 *
 * The source ids are the same ones the quotes and the history already carry
 * ("usd", "eur", "usdt"), so a widget never introduces a second vocabulary
 * that could drift from the rest of the app.
 */
enum class WidgetRate(
    val sourceId: String,
    val title: String,
    /**
     * When the app refreshes this rate on its own, mirroring what the in-app
     * card says. Null when the rate has no scheduled refresh to announce.
     */
    val autoUpdateLabel: String? = null,
    /** True when the widget also offers the manual refresh the app has. */
    val manualRefresh: Boolean = false
) {
    USD("usd", "Dólar BCV"),
    EUR("eur", "Euro BCV"),
    USDT(
        sourceId = "usdt",
        title = "Paralelo USDT",
        // Same sentence the in-app countdown card shows, so the widget and the
        // app never describe the schedule two different ways.
        autoUpdateLabel = "Cada hora, de ${RateSchedulePolicy.PARALLEL_WINDOW_START_HOUR}:00 a " +
            "${RateSchedulePolicy.PARALLEL_WINDOW_END_HOUR}:00",
        manualRefresh = true
    )
}
