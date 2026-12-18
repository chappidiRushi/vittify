package com.reddy.vittify.webcompanion.contract

import android.content.Context

/**
 * Port interface implemented by `:app` so `:web-companion` can launch the QR code scanner
 * without depending directly on ML Kit barcode scanning dependencies.
 */
interface WebCompanionQrScanner {
    fun scan(
        context: Context,
        onSuccess: (String) -> Unit,
        onFailure: (Throwable) -> Unit,
        onCancel: () -> Unit = {},
    )
}
