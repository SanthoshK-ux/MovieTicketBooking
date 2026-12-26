package com.moviebooking.config;

import com.google.zxing.EncodeHintType;
import com.google.zxing.qrcode.QRCodeWriter;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.HashMap;
import java.util.Map;

/**
 * Central ZXing configuration used by {@link com.moviebooking.service.QRService}.
 */
@Configuration
public class QRConfig {

    @Value("${app.qr.size:300}")
    private int qrSize;

    @Value("${app.qr.base-url:http://localhost:8080}")
    private String baseUrl;

    @Bean
    public QRCodeWriter qrCodeWriter() {
        return new QRCodeWriter();
    }

    @Bean
    public Map<EncodeHintType, Object> qrHints() {
        Map<EncodeHintType, Object> hints = new HashMap<>();
        hints.put(EncodeHintType.CHARACTER_SET, "UTF-8");
        hints.put(EncodeHintType.MARGIN, 1);
        return hints;
    }

    public int getQrSize() {
        return qrSize;
    }

    public String getBaseUrl() {
        return baseUrl;
    }
}
