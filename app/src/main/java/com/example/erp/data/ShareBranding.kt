package com.example.erp.data

/**
 * The two links printed on the shared card.
 *
 * [DOWNLOAD_URL] is GitHub's `releases/latest` redirect, not a snapshot: it
 * always lands on the newest published release, so one printed QR never goes
 * stale. Pre-releases are skipped, matching the in-app updater. The QR bitmap
 * in `res/drawable-nodpi/qr_dolita.png` is generated from this exact string;
 * changing it means regenerating the asset and updating its hash in the test.
 */
object ShareBranding {
    const val DOWNLOAD_URL = "https://github.com/YourNelvi/Dolita/releases/latest"
    const val INSTAGRAM_HANDLE = "@yournelvi"
}
