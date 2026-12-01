package com.example.erp.data

/**
 * The two links printed on the shared card.
 *
 * [DOWNLOAD_URL] is a folder, not a file: replacing the APK inside keeps the
 * same address, so one printed QR keeps working across releases. The QR bitmap
 * in `res/drawable-nodpi/qr_dolita.png` is generated from this exact string;
 * changing it means regenerating the asset and updating its hash in the test.
 */
object ShareBranding {
    const val DOWNLOAD_URL = "https://mega.nz/folder/7TgmwYzI#olFwk8SUMI9sfcgwOhxywg"
    const val INSTAGRAM_HANDLE = "@yournelvi"
}
