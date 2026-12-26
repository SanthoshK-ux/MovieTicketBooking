package com.moviebooking.service;

import com.google.zxing.BarcodeFormat;
import com.google.zxing.EncodeHintType;
import com.google.zxing.common.BitMatrix;
import com.google.zxing.qrcode.QRCodeWriter;
import com.moviebooking.config.QRConfig;
import com.moviebooking.model.Booking;
import com.moviebooking.model.Movie;
import com.google.zxing.client.j2se.MatrixToImageWriter;
import org.springframework.stereotype.Service;

import java.io.ByteArrayOutputStream;
import java.util.Map;

/**
 * Generates QR PNG images for movies (deep link to the movie details page) and
 * for booking tickets (unique validation token) using ZXing.
 */
@Service
public class QRService {

    private final QRCodeWriter qrCodeWriter;
    private final Map<EncodeHintType, Object> hints;
    private final QRConfig qrConfig;

    public QRService(QRCodeWriter qrCodeWriter, Map<EncodeHintType, Object> hints, QRConfig qrConfig) {
        this.qrCodeWriter = qrCodeWriter;
        this.hints = hints;
        this.qrConfig = qrConfig;
    }

    /** QR content opens the movie details page when scanned. */
    public byte[] movieQrPng(Movie movie) {
        return generate(qrConfig.getBaseUrl() + "/movies/" + movie.getId());
    }

    /** QR content is the unique ticket token verified by the scanner. */
    public byte[] ticketQrPng(Booking booking, String token) {
        return generate(token);
    }

    private byte[] generate(String content) {
        try {
            BitMatrix matrix = qrCodeWriter.encode(content, BarcodeFormat.QR_CODE,
                    qrConfig.getQrSize(), qrConfig.getQrSize(), hints);
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            MatrixToImageWriter.writeToStream(matrix, "PNG", out);
            return out.toByteArray();
        } catch (Exception e) {
            throw new IllegalStateException("Could not generate QR code. Please try again.");
        }
    }
}
