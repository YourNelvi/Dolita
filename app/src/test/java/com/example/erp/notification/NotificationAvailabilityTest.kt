package com.example.erp.notification

import org.junit.Assert.assertEquals
import org.junit.Test

class NotificationAvailabilityTest {

    @Test
    fun `both enabled means available`() {
        assertEquals(
            NotificationAvailability.AVAILABLE,
            notificationAvailability(appNotificationsEnabled = true, criticalChannelEnabled = true)
        )
    }

    @Test
    fun `app-level block wins even when the channel is enabled`() {
        assertEquals(
            NotificationAvailability.APP_DISABLED,
            notificationAvailability(appNotificationsEnabled = false, criticalChannelEnabled = true)
        )
    }

    @Test
    fun `app-level block wins when both are disabled`() {
        assertEquals(
            NotificationAvailability.APP_DISABLED,
            notificationAvailability(appNotificationsEnabled = false, criticalChannelEnabled = false)
        )
    }

    @Test
    fun `a disabled channel is reported when the app allows notifications`() {
        assertEquals(
            NotificationAvailability.CHANNEL_DISABLED,
            notificationAvailability(appNotificationsEnabled = true, criticalChannelEnabled = false)
        )
    }
}
