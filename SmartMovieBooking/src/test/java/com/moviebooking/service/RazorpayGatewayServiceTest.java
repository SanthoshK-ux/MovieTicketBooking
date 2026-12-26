package com.moviebooking.service;

import org.junit.jupiter.api.Test;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.util.HexFormat;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RazorpayGatewayServiceTest {

    @Test
    void verifiesValidPaymentAndWebhookSignatures() throws Exception {
        String secret = "test-secret";
        String message = "order_test|payment_test";
        String signature = sign(secret, message);

        assertTrue(RazorpayGatewayService.verifySignature(secret, message, signature));
    }

    @Test
    void rejectsInvalidOrMissingSignatures() {
        assertFalse(RazorpayGatewayService.verifySignature("test-secret", "message", "wrong"));
        assertFalse(RazorpayGatewayService.verifySignature("", "message", "signature"));
        assertFalse(RazorpayGatewayService.verifySignature("test-secret", "message", ""));
    }

    private String sign(String secret, String message) throws Exception {
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
        return HexFormat.of().formatHex(mac.doFinal(message.getBytes(StandardCharsets.UTF_8)));
    }
}
