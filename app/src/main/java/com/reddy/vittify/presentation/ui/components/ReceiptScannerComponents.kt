package com.reddy.vittify.presentation.ui.components

import android.app.Activity
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import com.google.mlkit.vision.documentscanner.GmsDocumentScannerOptions
import com.google.mlkit.vision.documentscanner.GmsDocumentScanning
import com.google.mlkit.vision.documentscanner.GmsDocumentScanningResult
import com.reddy.vittify.R
import com.reddy.vittify.presentation.ui.theme.rememberAppHapticFeedback
import com.reddy.vittify.utils.ReceiptImageUtils

/**
 * Remembers a launcher function for ML Kit Document Scanner configured for receipts.
 */
@Composable
fun rememberReceiptScannerLauncher(
    onImageScanned: (Uri) -> Unit
): () -> Unit {
    val context = LocalContext.current
    val haptic = rememberAppHapticFeedback()

    val scannerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val data = result.data
            if (data != null) {
                try {
                    val scanResult = GmsDocumentScanningResult.fromActivityResultIntent(data)
                    val firstPage = scanResult?.pages?.firstOrNull()?.imageUri
                        ?: scanResult?.pdf?.uri
                    if (firstPage != null) {
                        haptic.click()
                        onImageScanned(firstPage)
                    } else {
                        android.util.Log.e("ReceiptScanner", "No image or PDF URI found in GmsDocumentScanningResult: $scanResult")
                        Toast.makeText(context, R.string.receipt_scan_failed_title, Toast.LENGTH_SHORT).show()
                    }
                } catch (e: Exception) {
                    android.util.Log.e("ReceiptScanner", "Error extracting scan result", e)
                    Toast.makeText(context, R.string.receipt_scan_failed_title, Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    return {
        val activity = ReceiptImageUtils.findActivity(context)
        if (activity != null) {
            try {
                val options = GmsDocumentScannerOptions.Builder()
                    .setGalleryImportAllowed(false)
                    .setPageLimit(1)
                    .setResultFormats(
                        GmsDocumentScannerOptions.RESULT_FORMAT_JPEG,
                        GmsDocumentScannerOptions.RESULT_FORMAT_PDF
                    )
                    .setScannerMode(GmsDocumentScannerOptions.SCANNER_MODE_FULL)
                    .build()

                val scanner = GmsDocumentScanning.getClient(options)
                scanner.getStartScanIntent(activity)
                    .addOnSuccessListener { intentSender ->
                        scannerLauncher.launch(
                            IntentSenderRequest.Builder(intentSender).build()
                        )
                    }
                    .addOnFailureListener { e ->
                        android.util.Log.e("ReceiptScanner", "Failed to start document scan intent", e)
                        Toast.makeText(context, R.string.camera_unavailable, Toast.LENGTH_SHORT).show()
                    }
            } catch (e: Exception) {
                android.util.Log.e("ReceiptScanner", "Client initialization failed", e)
                Toast.makeText(context, R.string.camera_unavailable, Toast.LENGTH_SHORT).show()
            }
        } else {
            Toast.makeText(context, R.string.camera_unavailable, Toast.LENGTH_SHORT).show()
        }
    }
}
