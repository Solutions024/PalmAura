package com.palm.aura.utils

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import androidx.core.graphics.createBitmap
import androidx.core.graphics.scale
import androidx.core.graphics.toColorInt
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.WriterException
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import com.journeyapps.barcodescanner.BarcodeEncoder

object QrUtils {
    private const val QR_CODE_WIDTH = 400
    private const val QR_CODE_HEIGHT = 400
    private const val LOGO_SCALE_FACTOR = 5f

    @Throws(WriterException::class, IllegalArgumentException::class)
    fun generateQRCodeWithLogo(
        data: String,
        logo: Bitmap?,
        foregroundColorHex: String,
        backgroundColorHex: String
    ): Bitmap {
        require(data.isNotEmpty()) { "Data cannot be empty" }

        val foregroundColor = foregroundColorHex.toColorInt()
        val backgroundColor = backgroundColorHex.toColorInt()

        val hints = mapOf(
            EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.H,
            EncodeHintType.MARGIN to 1
        )

        val qrCodeBitmap = try {
            BarcodeEncoder().encodeBitmap(data, BarcodeFormat.QR_CODE, QR_CODE_WIDTH, QR_CODE_HEIGHT, hints)
        } catch (e: WriterException) {
            throw WriterException("Could not generate QR Code: ${e.message}")
        }

        val coloredQRCode = recolorQRCode(qrCodeBitmap, foregroundColor, backgroundColor)

        return logo?.let { overlayLogo(coloredQRCode, it) } ?: coloredQRCode
    }

    private fun recolorQRCode(qrCodeBitmap: Bitmap, foregroundColor: Int, backgroundColor: Int): Bitmap {
        val width = qrCodeBitmap.width
        val height = qrCodeBitmap.height

        val pixels = IntArray(width * height)
        qrCodeBitmap.getPixels(pixels, 0, width, 0, 0, width, height)

        for (i in pixels.indices) {
            pixels[i] = if (pixels[i] == Color.BLACK) foregroundColor else backgroundColor
        }

        return Bitmap.createBitmap(pixels, width, height, Bitmap.Config.ARGB_8888)
    }

    private fun overlayLogo(qrCode: Bitmap, logo: Bitmap): Bitmap {
        val combined = qrCode.copy(qrCode.config ?: Bitmap.Config.ARGB_8888, true)
        val canvas = Canvas(combined)

        val logoWidth = (qrCode.width / LOGO_SCALE_FACTOR).toInt()
        val logoHeight = (logo.height * logoWidth) / logo.width

        val resizedLogo = logo.scale(logoWidth, logoHeight)

        val centerX = (qrCode.width - logoWidth) / 2
        val centerY = (qrCode.height - logoHeight) / 2

        canvas.drawBitmap(resizedLogo, centerX.toFloat(), centerY.toFloat(), null)

        if (resizedLogo != logo) {
            resizedLogo.recycle()
        }

        return combined
    }

    @Throws(WriterException::class)
    fun generateQRCodeWithLogoCanvas(data: String, logo: Bitmap?, qrColor: Int, bgColor: Int): Bitmap {
        require(data.isNotEmpty()) { "Data cannot be empty" }

        val qrCode = generateQRCode(data, qrColor, bgColor)

        if (logo == null) return qrCode

        val result = createBitmap(qrCode.width, qrCode.height)
        val canvas = Canvas(result)
        canvas.drawBitmap(qrCode, 0f, 0f, null)

        val logoSize = (qrCode.width / LOGO_SCALE_FACTOR).toInt()
        val logoX = ((qrCode.width - logoSize) / 2).toFloat()
        val logoY = ((qrCode.height - logoSize) / 2).toFloat()

        val scaledLogo = logo.scale(logoSize, logoSize)
        canvas.drawBitmap(scaledLogo, logoX, logoY, Paint())

        qrCode.recycle()
        if (scaledLogo != logo) {
            scaledLogo.recycle()
        }

        return result
    }

    @Throws(WriterException::class)
    private fun generateQRCode(data: String, qrColor: Int, bgColor: Int): Bitmap {
        val hints = mapOf(
            EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.H,
            EncodeHintType.MARGIN to 1
        )

        val encoder = BarcodeEncoder()
        val qrCode = encoder.encodeBitmap(data, BarcodeFormat.QR_CODE, QR_CODE_WIDTH, QR_CODE_HEIGHT, hints)

        return recolorQRCode(qrCode, qrColor, bgColor)
    }
}
