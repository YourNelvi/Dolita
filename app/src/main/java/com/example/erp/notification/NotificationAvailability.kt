package com.example.erp.notification

/** How the system lets Dolita deliver its time-sensitive rate alerts. */
enum class NotificationAvailability {
    /** The app may post, and the channel that carries the alerts is audible. */
    AVAILABLE,

    /**
     * The app-level switch is off: either the user blocked notifications for the
     * app or the POST_NOTIFICATIONS permission was never granted.
     */
    APP_DISABLED,

    /** The app may post, but the "Próxima tasa" channel was muted on its own. */
    CHANNEL_DISABLED
}

/**
 * Mapping kept pure so the three states are testable without an Android runtime.
 *
 * The app-level block wins: when the whole app is blocked, the channel switch is
 * not what the reader has to fix first, and reporting the channel as the problem
 * would send them to a screen where nothing looks wrong.
 */
internal fun notificationAvailability(
    appNotificationsEnabled: Boolean,
    criticalChannelEnabled: Boolean
): NotificationAvailability = when {
    !appNotificationsEnabled -> NotificationAvailability.APP_DISABLED
    !criticalChannelEnabled -> NotificationAvailability.CHANNEL_DISABLED
    else -> NotificationAvailability.AVAILABLE
}
