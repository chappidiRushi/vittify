package com.reddy.vittify.data.sync.qr

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import java.util.EnumMap
import kotlin.math.hypot

object QrCodeGenerator {

    /**
     * Generates a modern expressive QR code with connected pill data runs,
     * squircle finder rings with circular pupils, and a clean center emblem.
     */
    fun generateQrBitmap(
        content: String,
        size: Int = 720,
        context: Context? = null,
        centerLogoResId: Int? = null,
        primaryColor: Int = Color.parseColor("#8A6A1C"),
        dataColor: Int = Color.parseColor("#1B1A17")
    ): Bitmap? {
        return try {
            val hints = EnumMap<EncodeHintType, Any>(EncodeHintType::class.java).apply {
                put(EncodeHintType.ERROR_CORRECTION, ErrorCorrectionLevel.H)
                put(EncodeHintType.CHARACTER_SET, "UTF-8")
                put(EncodeHintType.MARGIN, 0)
            }

            val writer = QRCodeWriter()
            val bitMatrix = writer.encode(content, BarcodeFormat.QR_CODE, 0, 0, hints)
            val matrixSize = bitMatrix.width

            val quietZoneModules = 2
            val totalModules = matrixSize + (quietZoneModules * 2)
            val moduleSize = size.toFloat() / totalModules
            val offset = quietZoneModules * moduleSize

            val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)
            canvas.drawColor(Color.WHITE)

            val dataPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = dataColor
                style = Paint.Style.FILL
            }
            val eyeOuterPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = dataColor
                style = Paint.Style.FILL
            }
            val eyePupilPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = primaryColor
                style = Paint.Style.FILL
            }
            val whitePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                style = Paint.Style.FILL
            }

            val centerCoord = matrixSize / 2f
            val centerExclusionRadius = (matrixSize * 0.135f).coerceIn(3.2f, 4.4f)

            fun isInCenter(x: Int, y: Int): Boolean {
                val dx = (x + 0.5f) - centerCoord
                val dy = (y + 0.5f) - centerCoord
                return hypot(dx, dy) <= centerExclusionRadius
            }

            fun isInFinderPattern(x: Int, y: Int): Boolean {
                val inTopLeft = x in 0..6 && y in 0..6
                val inTopRight = x in (matrixSize - 7) until matrixSize && y in 0..6
                val inBottomLeft = x in 0..6 && y in (matrixSize - 7) until matrixSize
                return inTopLeft || inTopRight || inBottomLeft
            }

            fun isActiveDataModule(x: Int, y: Int): Boolean {
                if (x !in 0 until matrixSize || y !in 0 until matrixSize) return false
                return bitMatrix[x, y] && !isInFinderPattern(x, y) && !isInCenter(x, y)
            }

            // Draw contiguous horizontal runs as smooth capsules for cleaner visual rhythm
            val pillInset = moduleSize * 0.11f
            val pillRadius = (moduleSize - pillInset * 2f) * 0.5f
            for (y in 0 until matrixSize) {
                var x = 0
                while (x < matrixSize) {
                    if (!isActiveDataModule(x, y)) {
                        x++
                        continue
                    }
                    val runStart = x
                    while (x + 1 < matrixSize && isActiveDataModule(x + 1, y)) {
                        x++
                    }
                    val runEnd = x
                    val left = offset + runStart * moduleSize + pillInset
                    val top = offset + y * moduleSize + pillInset
                    val right = offset + (runEnd + 1) * moduleSize - pillInset
                    val bottom = offset + (y + 1) * moduleSize - pillInset
                    canvas.drawRoundRect(
                        RectF(left, top, right, bottom),
                        pillRadius,
                        pillRadius,
                        dataPaint
                    )
                    x++
                }
            }

            // Draw Expressive Finder Patterns (Squircle Ring + Circular Pupil)
            val eyePositions = listOf(
                Pair(0, 0),
                Pair(matrixSize - 7, 0),
                Pair(0, matrixSize - 7)
            )
            for ((ex, ey) in eyePositions) {
                val eyeLeft = offset + ex * moduleSize
                val eyeTop = offset + ey * moduleSize
                val eyeRight = eyeLeft + 7f * moduleSize
                val eyeBottom = eyeTop + 7f * moduleSize

                // 1. Outer squircle ring (7x7)
                canvas.drawRoundRect(
                    RectF(eyeLeft, eyeTop, eyeRight, eyeBottom),
                    moduleSize * 2.15f,
                    moduleSize * 2.15f,
                    eyeOuterPaint
                )

                // 2. Inner white cutout (5x5)
                canvas.drawRoundRect(
                    RectF(
                        eyeLeft + moduleSize,
                        eyeTop + moduleSize,
                        eyeRight - moduleSize,
                        eyeBottom - moduleSize
                    ),
                    moduleSize * 1.45f,
                    moduleSize * 1.45f,
                    whitePaint
                )

                // 3. Circular pupil (3x3 diameter)
                val pupilCx = (eyeLeft + eyeRight) / 2f
                val pupilCy = (eyeTop + eyeBottom) / 2f
                canvas.drawCircle(pupilCx, pupilCy, moduleSize * 1.45f, eyePupilPaint)
            }

            // Clean circular clearing + subtle double-ring heart emblem in the center
            val badgeCenterX = offset + centerCoord * moduleSize
            val badgeCenterY = offset + centerCoord * moduleSize
            val badgeRadius = (centerExclusionRadius - 0.15f) * moduleSize
            canvas.drawCircle(badgeCenterX, badgeCenterY, badgeRadius, whitePaint)

            val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = primaryColor
                alpha = 36
                style = Paint.Style.FILL
            }
            canvas.drawCircle(badgeCenterX, badgeCenterY, badgeRadius * 0.86f, ringPaint)

            drawHeartWatermark(
                canvas = canvas,
                centerX = badgeCenterX,
                centerY = badgeCenterY,
                size = badgeRadius * 1.05f,
                color = primaryColor
            )

            bitmap
        } catch (_: Exception) {
            null
        }
    }

    private fun drawHeartWatermark(
        canvas: Canvas,
        centerX: Float,
        centerY: Float,
        size: Float,
        color: Int
    ) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = color
            style = Paint.Style.FILL
        }

        val halfSize = size / 2f
        val path = Path().apply {
            moveTo(centerX, centerY + halfSize * 0.72f)
            cubicTo(
                centerX - halfSize * 1.15f, centerY - halfSize * 0.12f,
                centerX - halfSize * 0.95f, centerY - halfSize * 0.92f,
                centerX, centerY - halfSize * 0.28f
            )
            cubicTo(
                centerX + halfSize * 0.95f, centerY - halfSize * 0.92f,
                centerX + halfSize * 1.15f, centerY - halfSize * 0.12f,
                centerX, centerY + halfSize * 0.72f
            )
            close()
        }
        canvas.drawPath(path, paint)
    }
}
