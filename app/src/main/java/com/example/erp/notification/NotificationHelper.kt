package com.example.erp.notification

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.example.erp.MainActivity
import com.example.erp.R
import java.text.NumberFormat
import java.util.Locale

object NotificationHelper {

    /**
     * Extra that tells [MainActivity] which rate to open the app on.
     *
     * Public because the activity reads it; the values are the same source ids
     * the quotes carry ("usd", "eur", "usdt"), so there is no second vocabulary
     * to keep in sync.
     */
    const val EXTRA_RATE_SOURCE = "com.example.erp.extra.RATE_SOURCE"

    // A channel's sound is frozen by the system once the channel exists, so a
    // plain code change never reaches an installed app. The `_v3` suffix makes
    // Android treat these as new channels: silent, high-importance ones that
    // peek like a message instead of ringing like an alarm. The older ids are
    // deleted below so the settings screen keeps one entry per topic.
    private const val CHANNEL_ID_DAILY = "dolar_daily_rate_v3"
    private const val CHANNEL_ID_NEXT = "dolar_next_rate_v3"
    private const val CHANNEL_ID_USDT = "dolar_usdt_hourly_v3"

    private const val NOTIFICATION_ID_DAILY = 1001
    private const val NOTIFICATION_ID_NEXT = 1002
    private const val NOTIFICATION_ID_USDT = 1003
    private const val CHANNEL_ID_ALERT = "dolar_price_alert_v3"
    private const val NOTIFICATION_ID_ALERT = 1004
    private const val NOTIFICATION_ID_EURO = 1005

    // Distinct from every real alert on purpose: proving the path works must
    // never replace a notice the reader has not read yet.
    private const val NOTIFICATION_ID_TEST = 1006

    private val LEGACY_CHANNEL_IDS = listOf(
        "dolar_daily_rate",
        "dolar_next_rate",
        "dolar_usdt_hourly",
        "dolar_price_alert",
        "dolar_daily_rate_v2",
        "dolar_next_rate_v2",
        "dolar_usdt_hourly_v2",
        "dolar_price_alert_v2",
    )

    /**
     * How long a notice stays on the shade before removing itself.
     *
     * The banner the system draws lasts a few seconds on its own; this timeout
     * is what keeps the notice from piling up in the shade afterwards. Long
     * enough to read a rate, short enough that nobody finds yesterday's number
     * waiting.
     */
    private const val PEEK_MILLIS = 8_000L

    /**
     * The channel every notice uses: high enough to ask for the heads-up
     * banner, with no sound and no vibration of its own. Badges are off because
     * the notice is meant to appear and leave, not to leave a mark.
     */
    private fun silentPeekChannel(
        id: String,
        name: String,
        description: String
    ): NotificationChannel =
        NotificationChannel(id, name, NotificationManager.IMPORTANCE_HIGH).apply {
            this.description = description
            setSound(null, null)
            enableVibration(false)
            setShowBadge(false)
        }

    /**
     * A notice that peeks like a message and never rings.
     *
     * HIGH importance is what asks the system for the heads-up banner; a null
     * sound on the channel keeps it quiet, because on Android 8+ the channel
     * owns the sound. The timeout removes it from the shade afterwards.
     *
     * Do NOT call `setSilent(true)` here. Newer Android versions read
     * `Notification.isSilent()` and refuse to peek an explicitly silent
     * notification (SystemUI: `logNoAlertingSilentNotification`). The channel
     * already provides the silence; the flag only blocks the banner.
     */
    private fun NotificationCompat.Builder.silentPeek(): NotificationCompat.Builder =
        setTimeoutAfter(PEEK_MILLIS)

    /**
     * Opens the app on the rate the notification is talking about.
     *
     * The request code is per source on purpose: a PendingIntent's identity
     * ignores extras, so one shared code would make every notification open the
     * same tab — whichever extras were written last.
     */
    private fun openRate(context: Context, source: String, requestCode: Int): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
            putExtra(EXTRA_RATE_SOURCE, source)
        }
        return PendingIntent.getActivity(
            context, requestCode, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    fun createChannels(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(NotificationManager::class.java)

            val dailyChannel = silentPeekChannel(
                CHANNEL_ID_DAILY,
                "Tasa diaria del dólar",
                "Notificación diaria con la tasa del dólar BCV"
            )

            val nextChannel = silentPeekChannel(
                CHANNEL_ID_NEXT,
                "Próxima tasa",
                "Aviso cuando se publica la próxima tasa del dólar"
            )

            val usdtChannel = silentPeekChannel(
                CHANNEL_ID_USDT,
                "USDT cada hora",
                "Notificación horaria con el precio del USDT"
            )

            val alertChannel = silentPeekChannel(
                CHANNEL_ID_ALERT,
                "Alerta de precio",
                "Aviso cuando una tasa cruza el valor que elegiste"
            )

            // Delete the older ids first: their sound is immutable and leaving
            // them behind would show duplicate entries in the settings.
            LEGACY_CHANNEL_IDS.forEach(manager::deleteNotificationChannel)

            manager.createNotificationChannel(dailyChannel)
            manager.createNotificationChannel(nextChannel)
            manager.createNotificationChannel(usdtChannel)
            manager.createNotificationChannel(alertChannel)
        }
    }

    /**
     * Whether the alerts the app promises can actually reach the reader.
     *
     * Two independent switches can silence them: the app-level permission and
     * the importance of the channel that carries the time-critical alerts.
     * Checking only one would tell a reader with a muted channel that everything
     * is fine while the next rate stays silent.
     */
    fun availability(context: Context): NotificationAvailability {
        val appEnabled = NotificationManagerCompat.from(context).areNotificationsEnabled()
        val channel = context.getSystemService(NotificationManager::class.java)
            ?.getNotificationChannel(CHANNEL_ID_NEXT)
        // A missing channel is not a blocked one: createChannels() runs on every
        // launch, so null here only means the system has not created it yet.
        val channelEnabled = channel == null ||
            channel.importance != NotificationManager.IMPORTANCE_NONE
        return notificationAvailability(appEnabled, channelEnabled)
    }

    /**
     * Opens the system notification settings for this app.
     *
     * The app asks for POST_NOTIFICATIONS only once; after a permanent denial the
     * system stops showing the dialog, so this screen is the one path that works
     * in every state. The app-details fallback covers OEMs that do not answer
     * ACTION_APP_NOTIFICATION_SETTINGS.
     */
    fun openNotificationSettings(context: Context) {
        val notificationSettings = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
            putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        if (runCatching { context.startActivity(notificationSettings) }.isSuccess) return

        val appDetails = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.fromParts("package", context.packageName, null)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(appDetails) }
    }

    /**
     * Posts one notification through the same channel as the next-rate alert, so
     * a reader can prove the whole path works on a phone that manages background
     * work itself. The caller checks [availability] first: posting while blocked
     * would fail silently and look like a broken button.
     */
    fun showTestNotification(context: Context) {
        createChannels(context)

        val pendingIntent = openRate(context, "usd", 4)
        val body = "Si ves esto, los avisos de Dolita te van a llegar. " +
            "Podés cerrar la app: el aviso de la próxima tasa sale solo."

        val notification = NotificationCompat.Builder(context, CHANNEL_ID_NEXT)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle("Aviso de prueba")
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .silentPeek()
            .build()

        val manager = context.getSystemService(NotificationManager::class.java)
        manager.notify(NOTIFICATION_ID_TEST, notification)
    }

    fun showDailyRateNotification(context: Context, usdRate: Double, eurRate: Double?) {
        createChannels(context)

        val fmt = NumberFormat.getNumberInstance(Locale("es", "VE")).apply {
            minimumFractionDigits = 2
            maximumFractionDigits = 2
        }

        val title = "Dólar BCV hoy"
        val body = buildString {
            append("USD: ${fmt.format(usdRate)} Bs")
            eurRate?.let { append(" | EUR: ${fmt.format(it)} Bs") }
        }

        val pendingIntent = openRate(context, "usd", 0)

        val notification = NotificationCompat.Builder(context, CHANNEL_ID_DAILY)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .silentPeek()
            .build()

        val manager = context.getSystemService(NotificationManager::class.java)
        manager.notify(NOTIFICATION_ID_DAILY, notification)
    }

    /**
     * The euro moves on its own: the daily notice is gated on the dollar, so a
     * euro that changed while the dollar did not would go unannounced. This one
     * has its own gate and its own notification id.
     */
    fun showEuroRateNotification(context: Context, eurRate: Double, date: String) {
        createChannels(context)

        val fmt = NumberFormat.getNumberInstance(Locale("es", "VE")).apply {
            minimumFractionDigits = 2
            maximumFractionDigits = 2
        }

        val title = "Euro BCV hoy"
        val body = "EUR: ${fmt.format(eurRate)} Bs ($date)"

        val pendingIntent = openRate(context, "eur", 1)

        val notification = NotificationCompat.Builder(context, CHANNEL_ID_DAILY)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .silentPeek()
            .build()

        val manager = context.getSystemService(NotificationManager::class.java)
        manager.notify(NOTIFICATION_ID_EURO, notification)
    }

    fun showNextRateNotification(context: Context, nextUsdRate: Double, nextDate: String) {
        createChannels(context)

        val fmt = NumberFormat.getNumberInstance(Locale("es", "VE")).apply {
            minimumFractionDigits = 2
            maximumFractionDigits = 2
        }

        val title = "Próxima tasa publicada"
        val body = "Dólar $nextDate: ${fmt.format(nextUsdRate)} Bs"

        val pendingIntent = openRate(context, "usd", 3)

        val notification = NotificationCompat.Builder(context, CHANNEL_ID_NEXT)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .silentPeek()
            .build()

        val manager = context.getSystemService(NotificationManager::class.java)
        manager.notify(NOTIFICATION_ID_NEXT, notification)
    }

    fun showUsdtNotification(context: Context, usdtRate: Double) {
        createChannels(context)

        val fmt = NumberFormat.getNumberInstance(Locale("es", "VE")).apply {
            minimumFractionDigits = 2
            maximumFractionDigits = 2
        }

        val title = "USDT (P2P)"
        val body = "Promedio: $${fmt.format(usdtRate)} Bs"

        val pendingIntent = openRate(context, "usdt", 2)

        val notification = NotificationCompat.Builder(context, CHANNEL_ID_USDT)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(title)
            .setContentText(body)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .silentPeek()
            .build()

        val manager = context.getSystemService(NotificationManager::class.java)
        manager.notify(NOTIFICATION_ID_USDT, notification)
    }

    /**
     * The user chose this threshold, so the wording states the fact and the
     * direction rather than selling anything: "pasó 900" or "bajó de 900".
     */
    fun showPriceAlertNotification(
        context: Context,
        sourceName: String,
        rateSource: String,
        rate: Double,
        direction: com.example.erp.data.PriceAlert.Direccion
    ) {
        createChannels(context)

        val fmt = NumberFormat.getNumberInstance(Locale("es", "VE")).apply {
            minimumFractionDigits = 2
            maximumFractionDigits = 2
        }

        val body = if (direction == com.example.erp.data.PriceAlert.Direccion.ARRIBA) {
            "$sourceName pasó $${fmt.format(rate)} Bs"
        } else {
            "$sourceName bajó de $${fmt.format(rate)} Bs"
        }

        val pendingIntent = openRate(context, rateSource, 4)

        val notification = NotificationCompat.Builder(context, CHANNEL_ID_ALERT)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle("Alerta de precio")
            .setContentText(body)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .silentPeek()
            .build()

        val manager = context.getSystemService(NotificationManager::class.java)
        manager.notify(NOTIFICATION_ID_ALERT, notification)
    }
}
