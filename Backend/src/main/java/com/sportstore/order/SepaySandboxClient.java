package com.sportstore.order;

import java.net.URI;
import java.net.http.HttpClient;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.time.Duration;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.stream.Collectors;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.util.UriComponentsBuilder;

@Component
class SepaySandboxClient {
    private static final String CHECKOUT_URL = "https://pay-sandbox.sepay.vn/v1/checkout/init";
    private static final String API_URL = "https://pgapi-sandbox.sepay.vn";
    private static final String HMAC_ALGORITHM = "HmacSHA256";

    private final String merchant;
    private final String secret;
    private final String ipnSecret;
    private final String returnUrl;
    private final String shopOrdersUrl;
    private final String shopCartUrl;
    private final String shopSellerOrdersUrl;
    private final RestClient http;

    SepaySandboxClient(@Value("${sportstore.payment.sepay.merchant-id}") String merchant,
                       @Value("${sportstore.payment.sepay.secret-key}") String secret,
                       @Value("${sportstore.payment.sepay.ipn-secret}") String ipnSecret,
                       @Value("${sportstore.payment.sepay.return-url}") String returnUrl,
                       @Value("${sportstore.payment.sepay.shop-orders-url}") String shopOrdersUrl,
                       @Value("${sportstore.payment.sepay.shop-cart-url}") String shopCartUrl,
                       @Value("${sportstore.payment.sepay.shop-seller-orders-url}") String shopSellerOrdersUrl) {
        this.merchant = merchant;
        this.secret = secret;
        this.ipnSecret = ipnSecret;
        this.returnUrl = returnUrl;
        this.shopOrdersUrl = shopOrdersUrl;
        this.shopCartUrl = shopCartUrl;
        this.shopSellerOrdersUrl = shopSellerOrdersUrl;
        var factory = new JdkClientHttpRequestFactory(HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(8)).build());
        factory.setReadTimeout(Duration.ofSeconds(15));
        http = RestClient.builder().baseUrl(API_URL).requestFactory(factory).build();
    }

    Checkout checkout(String invoice, String orderCode, long amount, QrPaymentMethod paymentMethod) {
        requireCredentials();
        if (returnUrl.isBlank()) {
            throw unavailable("Cần cấu hình URL HTTPS trả về của SePay (SEPAY_RETURN_URL).");
        }

        // SePay requires these fields to be signed and submitted in this order.
        Map<String, String> fields = new LinkedHashMap<>();
        fields.put("order_amount", Long.toString(amount));
        fields.put("merchant", merchant);
        fields.put("currency", "VND");
        fields.put("operation", "PURCHASE");
        fields.put("order_description", "Thanh toán đơn hàng " + orderCode);
        fields.put("order_invoice_number", invoice);
        fields.put("payment_method", paymentMethod.name());
        fields.put("success_url", callback(invoice, "success"));
        fields.put("error_url", callback(invoice, "error"));
        fields.put("cancel_url", callback(invoice, "cancel"));
        String payload = fields.entrySet().stream()
                .map(entry -> entry.getKey() + "=" + entry.getValue()).collect(Collectors.joining(","));
        fields.put("signature", signature(payload));
        return new Checkout(CHECKOUT_URL, fields);
    }

    JsonNode query(String invoice) {
        requireCredentials();
        try {
            JsonNode response = http.get().uri("/v1/order/detail/{invoice}", invoice)
                    .headers(headers -> headers.setBasicAuth(merchant, secret, StandardCharsets.UTF_8))
                    .retrieve().body(JsonNode.class);
            if (response == null || !response.path("data").isObject()) {
                throw unavailable("SePay trả về dữ liệu thanh toán không hợp lệ.");
            }
            return response.path("data");
        } catch (HttpClientErrorException.NotFound exception) {
            return null;
        } catch (HttpClientErrorException.Unauthorized | HttpClientErrorException.Forbidden exception) {
            throw unavailable("SePay từ chối mã tích hợp. Hãy kiểm tra Merchant ID và Secret Key Sandbox.");
        } catch (RestClientException exception) {
            throw unavailable("Không thể kiểm tra giao dịch SePay. Vui lòng thử lại.");
        }
    }

    void authenticateIpn(String provided) {
        if (ipnSecret.isBlank()) throw unavailable("Chưa cấu hình Secret Key IPN của SePay.");
        if (provided == null || !MessageDigest.isEqual(bytes(ipnSecret), bytes(provided))) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Secret Key IPN của SePay không hợp lệ.");
        }
    }

    URI shopOrders(Long orderId, String result) {
        var url = UriComponentsBuilder.fromUriString(shopOrdersUrl);
        if (orderId != null) {
            url.queryParam("sepayOrder", orderId).queryParam("sepayResult", result);
        }
        return url.build().encode().toUri();
    }

    URI shopCart(String invoice, String result) {
        return UriComponentsBuilder.fromUriString(shopCartUrl)
                .queryParam("sepayCheckout", invoice).queryParam("sepayResult", result).build().encode().toUri();
    }

    URI shopSellerOrders(Long orderId, String result) {
        return UriComponentsBuilder.fromUriString(shopSellerOrdersUrl)
                .queryParam("sepayOrder", orderId).queryParam("sepayResult", result).build().encode().toUri();
    }

    private String callback(String invoice, String result) {
        try {
            URI base = URI.create(returnUrl);
            if (!"https".equalsIgnoreCase(base.getScheme()) || base.getHost() == null) {
                throw new IllegalArgumentException();
            }
            return UriComponentsBuilder.fromUri(base).queryParam("invoice", invoice)
                    .queryParam("result", result).build().toUriString();
        } catch (IllegalArgumentException exception) {
            throw unavailable("SEPAY_RETURN_URL phải là URL HTTPS trả về của ứng dụng.");
        }
    }

    private String signature(String payload) {
        try {
            Mac mac = Mac.getInstance(HMAC_ALGORITHM);
            mac.init(new SecretKeySpec(bytes(secret), HMAC_ALGORITHM));
            return Base64.getEncoder().encodeToString(mac.doFinal(bytes(payload)));
        } catch (GeneralSecurityException exception) {
            throw new IllegalStateException("Could not sign SePay checkout", exception);
        }
    }

    private static byte[] bytes(String value) {
        return value.getBytes(StandardCharsets.UTF_8);
    }

    private void requireCredentials() {
        if (merchant.isBlank() || secret.isBlank()) {
            throw unavailable("Chưa cấu hình Merchant ID và Secret Key SePay Sandbox.");
        }
    }

    private static ResponseStatusException unavailable(String message) {
        return new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, message);
    }

    record Checkout(String url, Map<String, String> fields) {}
    enum QrPaymentMethod { BANK_TRANSFER, NAPAS_BANK_TRANSFER }
}
