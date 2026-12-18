package com.reddy.vittify.data.webcompanion

import android.content.Context
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.codescanner.GmsBarcodeScannerOptions
import com.google.mlkit.vision.codescanner.GmsBarcodeScanning
import com.reddy.vittify.webcompanion.contract.WebCompanionQrScanner
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AppWebCompanionQrScanner @Inject constructor() : WebCompanionQrScanner {
    override fun scan(
        context: Context,
        onSuccess: (String) -> Unit,
        onFailure: (Throwable) -> Unit,
        onCancel: () -> Unit,
    ) {
        val options = GmsBarcodeScannerOptions.Builder()
            .setBarcodeFormats(Barcode.FORMAT_QR_CODE)
            .enableAutoZoom()
            .build()

        GmsBarcodeScanning.getClient(context, options)
            .startScan()
            .addOnSuccessListener { barcode ->
                val raw = barcode.rawValue
                if (raw.isNullOrBlank()) {
                    onCancel()
                } else {
                    onSuccess(raw)
                }
            }
            .addOnCanceledListener(onCancel)
            .addOnFailureListener(onFailure)
    }
}
