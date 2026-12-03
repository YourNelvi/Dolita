package com.example.erp.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.security.MessageDigest

/**
 * The promotional band on the shared card is static artwork: the QR is generated
 * once from the exact URL in [ShareBranding]. Changing either side alone would
 * quietly send a reader to a different install, so both sides are pinned here.
 */
class ShareBrandingTest {

    @Test
    fun `download url always resolves to the newest release`() {
        // GitHub's /releases/latest is a stable redirect to the newest published
        // release, so one printed QR never goes stale. Pre-releases are skipped,
        // which is the same rule the in-app updater follows.
        assertEquals(
            "https://github.com/YourNelvi/Dolita/releases/latest",
            ShareBranding.DOWNLOAD_URL
        )
    }

    @Test
    fun `instagram handle matches the creator profile`() {
        assertEquals("@yournelvi", ShareBranding.INSTAGRAM_HANDLE)
    }

    @Test
    fun `the bundled qr encodes the exact download url`() {
        // Gradle runs a module's tests from the module directory; the fallback
        // keeps the check useful if the task is ever run from the repository root.
        val asset = listOf(
            File("src/main/res/drawable-nodpi/qr_dolita.png"),
            File("app/src/main/res/drawable-nodpi/qr_dolita.png")
        ).firstOrNull { it.isFile }
        assertTrue("expected the bundled QR asset", asset != null)

        val digest = MessageDigest.getInstance("SHA-256")
            .digest(asset!!.readBytes())
            .joinToString("") { "%02x".format(it) }
        assertEquals(
            "regenerate the QR whenever DOWNLOAD_URL changes",
            "cdb993b94f74c2615ac1458a9c8bb5985edcccc091786efdb5e1659f1b7c51f1",
            digest
        )
    }
}
