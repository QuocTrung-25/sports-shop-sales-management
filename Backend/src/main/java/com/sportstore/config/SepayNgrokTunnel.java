package com.sportstore.config;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;

import com.fasterxml.jackson.databind.JsonNode;
import jakarta.annotation.PreDestroy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.boot.web.servlet.context.ServletWebServerApplicationContext;
import org.springframework.context.event.EventListener;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

@Component
@ConditionalOnProperty(name = "sportstore.payment.sepay.ngrok.enabled", havingValue = "true")
class SepayNgrokTunnel {
    private static final Logger log = LoggerFactory.getLogger(SepayNgrokTunnel.class);
    private static final Path POLICY = Path.of("config", "ngrok-sepay.yml");
    private static final String AGENT_TUNNELS = "http://127.0.0.1:4040/api/tunnels";

    private final String returnUrl;
    private Process process;

    SepayNgrokTunnel(@Value("${sportstore.payment.sepay.return-url}") String returnUrl) {
        this.returnUrl = returnUrl;
    }

    @EventListener
    public void start(ApplicationReadyEvent event) {
        URI callback;
        try {
            callback = URI.create(returnUrl);
        } catch (IllegalArgumentException exception) {
            log.warn("SEPAY_RETURN_URL không hợp lệ. Không thể mở tunnel SePay.");
            return;
        }
        if (!"https".equalsIgnoreCase(callback.getScheme()) || callback.getHost() == null
                || !"/api/payments/sepay/return".equals(callback.getPath())) {
            log.warn("Cần cấu hình SEPAY_RETURN_URL với HTTPS và đường dẫn /api/payments/sepay/return.");
            return;
        }
        if (!Files.isRegularFile(POLICY)) {
            log.warn("Không tìm thấy chính sách ngrok {}. Hãy chạy backend từ thư mục Backend.", POLICY);
            return;
        }

        var context = (ServletWebServerApplicationContext) event.getApplicationContext();
        String localUrl = "http://127.0.0.1:" + context.getWebServer().getPort();
        String publicUrl = "https://" + callback.getHost();
        if (isAlreadyRunning(publicUrl, localUrl)) {
            log.info("Tunnel SePay đang hoạt động tại {}.", publicUrl);
            return;
        }
        try {
            process = new ProcessBuilder("ngrok", "http", localUrl, "--url=" + publicUrl,
                    "--traffic-policy-file", POLICY.toAbsolutePath().toString(), "--inspect=false", "--log=stdout")
                    .inheritIO().start();
            log.info("Đang mở tunnel SePay tại {}.", publicUrl);
        } catch (IOException exception) {
            log.warn("Không khởi động được ngrok. Hãy kiểm tra ngrok đã được cài và có trong PATH.", exception);
        }
    }

    private static boolean isAlreadyRunning(String publicUrl, String localUrl) {
        var factory = new JdkClientHttpRequestFactory(HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(1)).build());
        factory.setReadTimeout(Duration.ofSeconds(1));
        try {
            JsonNode response = RestClient.builder().requestFactory(factory).build()
                    .get().uri(AGENT_TUNNELS).retrieve().body(JsonNode.class);
            if (response == null) return false;
            for (JsonNode tunnel : response.path("tunnels")) {
                JsonNode config = tunnel.path("config");
                if (publicUrl.equals(tunnel.path("public_url").asText())
                        && localUrl.equals(config.path("addr").asText()) && !config.path("inspect").asBoolean(true)) {
                    return true;
                }
            }
        } catch (RestClientException exception) {
            // The local agent is normally absent before the first startup.
        }
        return false;
    }

    @PreDestroy
    public void stop() {
        if (process != null) process.destroy();
    }
}
