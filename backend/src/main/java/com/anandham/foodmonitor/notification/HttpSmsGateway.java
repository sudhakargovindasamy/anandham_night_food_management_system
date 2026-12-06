package com.anandham.foodmonitor.notification;

import com.anandham.foodmonitor.entity.NotificationDeliveryStatus;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

@Component
@ConditionalOnProperty(name = "app.sms.provider", havingValue = "HTTP_GATEWAY")
public class HttpSmsGateway implements SmsGateway {

    private static final Logger log = LoggerFactory.getLogger(HttpSmsGateway.class);

    private final RestClient restClient;
    private final String apiUrl;
    private final String apiKey;
    private final String senderId;

    public HttpSmsGateway(
            @Value("${app.sms.api-url:}") String apiUrl,
            @Value("${app.sms.api-key:}") String apiKey,
            @Value("${app.sms.sender-id:ANANDHAM}") String senderId) {
        this.restClient = RestClient.create();
        this.apiUrl = apiUrl;
        this.apiKey = apiKey;
        this.senderId = senderId;
    }

    @Override
    public String getProviderName() {
        return "HTTP_GATEWAY";
    }

    @Override
    public SmsDeliveryResult sendSms(String phoneNumber, String message) {
        if (apiUrl == null || apiUrl.isBlank() || apiKey == null || apiKey.isBlank()) {
            return new SmsDeliveryResult(
                    NotificationDeliveryStatus.PROVIDER_NOT_CONFIGURED,
                    getProviderName(),
                    null,
                    "SMS_API_URL or SMS_API_KEY is missing");
        }

        try {
            ResponseEntity<Map> response = restClient.post()
                    .uri(apiUrl)
                    .contentType(MediaType.APPLICATION_JSON)
                    .header("Authorization", "Bearer " + apiKey)
                    .body(Map.of("to", phoneNumber, "from", senderId, "message", message))
                    .retrieve()
                    .toEntity(Map.class);

            if (response.getStatusCode().is2xxSuccessful()) {
                Object id = response.getBody() != null ? response.getBody().get("messageId") : null;
                return new SmsDeliveryResult(
                        NotificationDeliveryStatus.SENT,
                        getProviderName(),
                        id != null ? String.valueOf(id) : null,
                        null);
            }
            return new SmsDeliveryResult(
                    NotificationDeliveryStatus.FAILED,
                    getProviderName(),
                    null,
                    "Gateway returned HTTP " + response.getStatusCode().value());
        } catch (Exception ex) {
            log.warn("SMS dispatch failed for destination {}: {}", phoneNumber, ex.getMessage());
            return new SmsDeliveryResult(
                    NotificationDeliveryStatus.FAILED,
                    getProviderName(),
                    null,
                    ex.getMessage());
        }
    }
}
