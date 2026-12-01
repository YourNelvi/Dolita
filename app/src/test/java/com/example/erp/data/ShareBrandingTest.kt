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
    fun `download url is the stable mega folder link`() {
        assertEquals(
            "https://mega.nz/folder/7TgmwYzI#olFwk8SUMI9sfcgwOhxywg",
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
            "ac0774776842b969065601c194e44074bef828576b263b0ec637718dad88ee83",
            digest
        )
    }
}
