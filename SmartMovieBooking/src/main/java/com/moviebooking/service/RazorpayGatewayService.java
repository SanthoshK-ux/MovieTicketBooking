package com.moviebooking.service;

import com.fasterxml.jackson.databind.JsonNode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.Map;
import java.util.Objects;
import java.util.function.Supplier;

@Service
public class RazorpayGatewayService {

    private static final Logger logger = LoggerFactory.getLogger(RazorpayGatewayService.class);
    private static final String API_BASE_URL = "https://api.razorpay.com";

    private final RestClient restClient;
    private final String keyId;
    private final String keySecret;
    private final String webhookSecret;

    public RazorpayGatewayService(RestClient.Builder restClientBuilder,
                                  @Value("${app.payment.razorpay.key-id:}") String keyId,
                                  @Value("${app.payment.razorpay.key-secret:}") String keySecret,
                                  @Value("${app.payment.razorpay.webhook-secret:}") String webhookSecret) {
        this.restClient = restClientBuilder.baseUrl(API_BASE_URL).build();
        this.keyId = keyId;
        this.keySecret = keySecret;
        this.webhookSecret = webhookSecret;
    }

    public CheckoutOrder createOrder(Long bookingId, BigDecimal amount) {
        requireTestCredentials();
        long amountMinor = toMinorUnits(amount);
        JsonNode response = execute(() -> restClient.post()
                .uri("/v1/orders")
                .headers(this::applyBasicAuth)
                .body(Objects.requireNonNull(Map.of(
                        "amount", amountMinor,
                        "currency", "INR",
                        "receipt", "booking-" + bookingId,
                        "notes", Map.of("booking_id", bookingId.toString()))))
                .retrieve()
                .body(JsonNode.class));
        String orderId = requiredText(response, "id");
        return new CheckoutOrder(keyId, orderId, amountMinor, "INR");
    }

    public CheckoutOrder checkoutOrder(String orderId, BigDecimal amount) {
        requireTestCredentials();
        return new CheckoutOrder(keyId, orderId, toMinorUnits(amount), "INR");
    }

    public CapturedPayment verifyPayment(String orderId, String paymentId, String signature) {
        requireTestCredentials();
        String message = orderId + "|" + paymentId;
        if (!verifySignature(keySecret, message, signature)) {
            throw new RazorpayGatewayException("Payment verification failed. Please retry checkout.");
        }

        JsonNode response = execute(() -> restClient.get()
                .uri("/v1/payments/{paymentId}", paymentId)
                .headers(this::applyBasicAuth)
                .retrieve()
                .body(JsonNode.class));
        return new CapturedPayment(
                requiredText(response, "id"),
                requiredText(response, "order_id"),
                response.path("amount").asLong(-1),
                requiredText(response, "currency"),
                requiredText(response, "status"),
                response.path("method").asText("Razorpay"));
    }

    public Refund refund(String paymentId, BigDecimal amount, Long bookingId, int attempt) {
        requireTestCredentials();
        if (webhookSecret == null || webhookSecret.isBlank()) {
            throw new RazorpayGatewayException(
                    "Configure RAZORPAY_WEBHOOK_SECRET before requesting refunds.");
        }
        JsonNode response = execute(() -> restClient.post()
                .uri("/v1/payments/{paymentId}/refund", paymentId)
                .headers(this::applyBasicAuth)
                .header("X-Refund-Idempotency", "booking-" + bookingId + "-refund-" + attempt)
                .body(Objects.requireNonNull(Map.of(
                        "amount", toMinorUnits(amount),
                        "notes", Map.of("booking_id", bookingId.toString()))))
                .retrieve()
                .body(JsonNode.class));
        return new Refund(requiredText(response, "id"), requiredText(response, "status"));
    }

    public boolean verifyWebhook(String rawBody, String signature) {
        return verifySignature(webhookSecret, rawBody, signature);
    }

    static boolean verifySignature(String secret, String message, String signature) {
        if (secret == null || secret.isBlank() || message == null
                || signature == null || signature.isBlank()) {
            return false;
        }
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            byte[] expected = HexFormat.of().formatHex(
                    mac.doFinal(message.getBytes(StandardCharsets.UTF_8))).getBytes(StandardCharsets.US_ASCII);
            byte[] supplied = signature.toLowerCase(java.util.Locale.ROOT)
                    .getBytes(StandardCharsets.US_ASCII);
            return MessageDigest.isEqual(expected, supplied);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("Could not validate payment signature.", e);
        }
    }

    private void applyBasicAuth(HttpHeaders headers) {
        headers.setBasicAuth(Objects.requireNonNull(keyId), Objects.requireNonNull(keySecret));
    }

    private void requireTestCredentials() {
        if (keyId == null || keyId.isBlank() || keySecret == null || keySecret.isBlank()) {
            throw new RazorpayGatewayException(
                    "Configure RAZORPAY_KEY_ID and RAZORPAY_KEY_SECRET with Razorpay test keys before checkout.");
        }
        if (!keyId.startsWith("rzp_test_")) {
            throw new RazorpayGatewayException(
                    "Only Razorpay test keys are enabled. Live payments are not configured.");
        }
    }

    private JsonNode execute(Supplier<JsonNode> request) {
        try {
            return Objects.requireNonNull(request.get(), "Razorpay returned an empty response.");
        } catch (RestClientResponseException e) {
            logger.error("Razorpay API request failed with HTTP status {}.", e.getStatusCode());
            throw new RazorpayGatewayException("Payment provider request failed. Please try again.");
        } catch (RestClientException e) {
            logger.error("Could not connect to Razorpay.", e);
            throw new RazorpayGatewayException("Could not connect to the payment provider. Please try again.");
        } catch (NullPointerException e) {
            logger.error("Razorpay returned an empty response.", e);
            throw new RazorpayGatewayException("Payment provider returned an invalid response.");
        }
    }

    private String requiredText(JsonNode response, String field) {
        String value = response.path(field).asText("");
        if (value.isBlank()) {
            throw new RazorpayGatewayException("Payment provider returned an invalid response.");
        }
        return value;
    }

    private long toMinorUnits(BigDecimal amount) {
        try {
            return amount.movePointRight(2).longValueExact();
        } catch (ArithmeticException e) {
            throw new IllegalArgumentException("Payment amount must be a valid INR amount.", e);
        }
    }

    public record CheckoutOrder(String keyId, String orderId, long amount, String currency) {}

    public record CapturedPayment(String paymentId, String orderId, long amount,
                                  String currency, String status, String method) {}

    public record Refund(String refundId, String status) {}
}
