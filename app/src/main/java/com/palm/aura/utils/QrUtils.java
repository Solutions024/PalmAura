package com.palm.aura.utils;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;

import com.google.zxing.BarcodeFormat;
import com.google.zxing.EncodeHintType;
import com.google.zxing.WriterException;
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel;
import com.journeyapps.barcodescanner.BarcodeEncoder;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

/**
 * Utility class for generating customized QR codes.
 */
public final class QrUtils {

    // Define the QR Code size
    private static final int QR_CODE_WIDTH = 400;
    private static final int QR_CODE_HEIGHT = 400;
    private static final float LOGO_SCALE_FACTOR = 5.0f; // Logo will be 1/5th of QR code width

    // Private constructor to prevent instantiation
    private QrUtils() {
        // Utility class should not be instantiated
    }

    /**
     * Generate a QR code with a logo.
     *
     * @param data               The data or URL to encode into the QR code (cannot be null)
     * @param logo               A Bitmap image to overlay on the QR code (can be null)
     * @param foregroundColorHex The hex string of the QR code (text) color (e.g., "#FF0000")
     * @param backgroundColorHex The hex string of the background color of the QR code (e.g., "#FFFFFF")
     * @return                  A Bitmap containing the generated QR code with the logo
     * @throws WriterException   If there is an error during QR code generation
     * @throws IllegalArgumentException If required parameters are invalid
     */
    public static Bitmap generateQRCodeWithLogo(String data, Bitmap logo, String foregroundColorHex, String backgroundColorHex)
            throws WriterException {
        // Validate input parameters
        Objects.requireNonNull(data, "Data cannot be null");
        if (data.isEmpty()) {
            throw new IllegalArgumentException("Data cannot be empty");
        }
        Objects.requireNonNull(foregroundColorHex, "Foreground color cannot be null");
        Objects.requireNonNull(backgroundColorHex, "Background color cannot be null");

        // Create error correction hints
        Map<EncodeHintType, Object> hints = new HashMap<>();
        hints.put(EncodeHintType.ERROR_CORRECTION, ErrorCorrectionLevel.H); // High error correction to accommodate the logo
        hints.put(EncodeHintType.MARGIN, 1); // Narrow margin for better appearance

        // Generate QR code bitmap
        Bitmap qrCodeBitmap;
        try {
            BarcodeEncoder barcodeEncoder = new BarcodeEncoder();
            qrCodeBitmap = barcodeEncoder.encodeBitmap(data, BarcodeFormat.QR_CODE, QR_CODE_WIDTH, QR_CODE_HEIGHT, hints);
        } catch (WriterException e) {
            throw new WriterException("Could not generate QR Code: " + e.getMessage());
        }

        // Convert hex strings to color integers
        int foregroundColor;
        int backgroundColor;
        try {
            foregroundColor = Color.parseColor(foregroundColorHex);
            backgroundColor = Color.parseColor(backgroundColorHex);
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("Invalid color format: " + e.getMessage());
        }

        // Change the QR code bitmap colors
        Bitmap coloredQrCode = recolorQRCode(qrCodeBitmap, foregroundColor, backgroundColor);

        // If no logo is provided, return the colored QR code
        if (logo == null) {
            return coloredQrCode;
        }

        // Add logo to the center of the QR code
        return overlayLogo(coloredQrCode, logo);
    }

    /**
     * Change the colors of the QR code bitmap.
     *
     * @param qrCodeBitmap      The original QR code bitmap
     * @param foregroundColor   The desired foreground color
     * @param backgroundColor   The desired background color
     * @return                 A bitmap with the specified colors
     */
    private static Bitmap recolorQRCode(Bitmap qrCodeBitmap, int foregroundColor, int backgroundColor) {
        int width = qrCodeBitmap.getWidth();
        int height = qrCodeBitmap.getHeight();

        int[] pixels = new int[width * height];
        qrCodeBitmap.getPixels(pixels, 0, width, 0, 0, width, height);

        for (int i = 0; i < pixels.length; i++) {
            pixels[i] = (pixels[i] == Color.BLACK) ? foregroundColor : backgroundColor;
        }

        Bitmap coloredBitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
        coloredBitmap.setPixels(pixels, 0, width, 0, 0, width, height);

        return coloredBitmap;
    }

    /**
     * Overlay a logo on top of the QR code.
     *
     * @param qrCode The generated QR code Bitmap
     * @param logo   The logo Bitmap to overlay at the center of the QR code
     * @return       A Bitmap with the logo overlaid on the QR code
     */
    private static Bitmap overlayLogo(Bitmap qrCode, Bitmap logo) {
        // Create a mutable copy of the QR code
        Bitmap combined = qrCode.copy(Objects.requireNonNull(qrCode.getConfig()), true);
        Canvas canvas = new Canvas(combined);

        // Calculate logo size and position
        int logoWidth = qrCode.getWidth() / (int)LOGO_SCALE_FACTOR;
        int logoHeight = (int) ((float) logo.getHeight() * logoWidth / logo.getWidth());

        // Scale the logo to the appropriate size
        Bitmap resizedLogo = Bitmap.createScaledBitmap(logo, logoWidth, logoHeight, true);

        // Calculate center position
        int centerX = (qrCode.getWidth() - logoWidth) / 2;
        int centerY = (qrCode.getHeight() - logoHeight) / 2;

        // Draw the logo on the canvas
        canvas.drawBitmap(resizedLogo, centerX, centerY, null);

        // Clean up the resized logo bitmap to prevent memory leaks
        if (resizedLogo != logo) {
            resizedLogo.recycle();
        }

        return combined;
    }

    /**
     * Alternative method that uses Canvas for drawing the logo, which may provide better
     * quality results with logo transparency handling.
     *
     * @param data      The data to encode in the QR code
     * @param logo      The logo to place in the center of the QR code
     * @param qrColor   The color for the QR code elements
     * @param bgColor   The background color
     * @return A Bitmap containing the QR code with logo
     * @throws WriterException If QR code generation fails
     */
    public static Bitmap generateQRCodeWithLogoCanvas(String data, Bitmap logo, int qrColor, int bgColor)
            throws WriterException {
        // Validate input
        Objects.requireNonNull(data, "Data cannot be null");

        // Create the QR code bitmap
        Bitmap qrCode = generateQRCode(data, qrColor, bgColor);

        // If no logo, return the QR code
        if (logo == null) {
            return qrCode;
        }

        // Create a canvas to draw on
        Bitmap result = Bitmap.createBitmap(qrCode.getWidth(), qrCode.getHeight(), Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(result);

        // Draw the QR code
        canvas.drawBitmap(qrCode, 0, 0, null);

        // Prepare the logo
        int logoSize = qrCode.getWidth() / (int)LOGO_SCALE_FACTOR;
        float logoX = (qrCode.getWidth() - logoSize) / 2f;
        float logoY = (qrCode.getHeight() - logoSize) / 2f;

        // Scale the logo
        Bitmap scaledLogo = Bitmap.createScaledBitmap(logo, logoSize, logoSize, true);

        // Draw the logo
        canvas.drawBitmap(scaledLogo, logoX, logoY, new Paint());

        // Clean up
        qrCode.recycle();
        if (scaledLogo != logo) {
            scaledLogo.recycle();
        }

        return result;
    }

    /**
     * Generate a QR code without a logo
     *
     * @param data    The data to encode in the QR code
     * @param qrColor The color for the QR code elements
     * @param bgColor The background color
     * @return A bitmap containing the QR code
     * @throws WriterException If QR code generation fails
     */
    private static Bitmap generateQRCode(String data, int qrColor, int bgColor) throws WriterException {
        Map<EncodeHintType, Object> hints = new HashMap<>();
        hints.put(EncodeHintType.ERROR_CORRECTION, ErrorCorrectionLevel.H);
        hints.put(EncodeHintType.MARGIN, 1);

        BarcodeEncoder encoder = new BarcodeEncoder();
        Bitmap qrCode = encoder.encodeBitmap(data, BarcodeFormat.QR_CODE, QR_CODE_WIDTH, QR_CODE_HEIGHT, hints);

        return recolorQRCode(qrCode, qrColor, bgColor);
    }
}