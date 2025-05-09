package com.palm.aura.utils

import android.graphics.Bitmap
import android.graphics.Color
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import com.journeyapps.barcodescanner.BarcodeEncoder
import androidx.core.graphics.toColorInt
import androidx.core.graphics.set
import androidx.core.graphics.get
import androidx.core.graphics.scale
import androidx.core.graphics.createBitmap

object QRCodeHelper {
    private const val QR_CODE_SIZE = 400

    @Throws(Exception::class)
    fun generateQRCodeWithLogo(
        data: String,
        logo: Bitmap,
        foregroundColorHex: String,
        backgroundColorHex: String
    ): Bitmap {
        val qrCodeBitmap = generateQRCodeBitmap(data)
        val coloredBitmap = recolorQRCode(
            qrCodeBitmap,
            foregroundColorHex.toColorInt(),
            backgroundColorHex.toColorInt()
        )
        return overlayLogo(coloredBitmap, logo)
    }

    private fun generateQRCodeBitmap(data: String): Bitmap {
        val hints = mapOf(
            EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.H
        )

        return try {
            BarcodeEncoder().encodeBitmap(data, BarcodeFormat.QR_CODE, QR_CODE_SIZE, QR_CODE_SIZE, hints)
        } catch (e: Exception) {
            throw Exception("Failed to generate QR Code", e)
        }
    }

    private fun recolorQRCode(original: Bitmap, foreground: Int, background: Int): Bitmap {
        val width = original.width
        val height = original.height
        val config = original.config ?: Bitmap.Config.ARGB_8888
        val recolored = createBitmap(width, height, config)

        for (x in 0 until width) {
            for (y in 0 until height) {
                val pixel = original[x, y]
                recolored[x, y] = if (pixel == Color.BLACK) foreground else background
            }
        }

        return recolored
    }

    private fun overlayLogo(qrCode: Bitmap, logo: Bitmap): Bitmap {
        val logoSize = qrCode.width / 5
        val resizedLogo = logo.scale(
            logoSize,
            (logo.height * logoSize.toFloat() / logo.width).toInt()
        )

        val combined = qrCode.copy(Bitmap.Config.ARGB_8888, true)
        val centerX = (qrCode.width - resizedLogo.width) / 2
        val centerY = (qrCode.height - resizedLogo.height) / 2

        for (x in 0 until resizedLogo.width) {
            for (y in 0 until resizedLogo.height) {
                val pixel = resizedLogo[x, y]
                if (Color.alpha(pixel) > 0) {
                    combined[centerX + x, centerY + y] = pixel
                }
            }
        }

        return combined
    }
}
