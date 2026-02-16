package com.ipam.service;

import com.ipam.model.IpAddress;
import com.ipam.model.WebhookConfig;
import com.ipam.repository.WebhookConfigRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;

@Service
public class WebhookService {

    private static final Logger log = LoggerFactory.getLogger(WebhookService.class);
    private final WebhookConfigRepository webhookConfigRepository;
    private final HttpClient httpClient;

    public WebhookService(WebhookConfigRepository webhookConfigRepository) {
        this.webhookConfigRepository = webhookConfigRepository;
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(5))
                .build();
    }

    /**
     * Fire webhook notifications asynchronously for the given event.
     */
    @Async
    public void fireWebhookAsync(String eventType, IpAddress ipAddress) {
        try {
            List<WebhookConfig> configs = webhookConfigRepository
                    .findByEventTypeInAndActiveTrue(Arrays.asList(eventType, "ALL"));

            for (WebhookConfig config : configs) {
                sendWebhook(config, eventType, ipAddress);
            }
        } catch (Exception e) {
            log.error("Error firing webhooks for event {}: {}", eventType, e.getMessage());
        }
    }

    private void sendWebhook(WebhookConfig config, String eventType, IpAddress ipAddress) {
        try {
            String payload = String.format(
                    "{\"event\":\"%s\",\"ip_address\":\"%s\",\"subnet_id\":%d,\"hostname\":\"%s\",\"timestamp\":\"%s\"}",
                    eventType,
                    ipAddress.getIpAddress(),
                    ipAddress.getSubnet().getId(),
                    ipAddress.getHostname() != null ? ipAddress.getHostname() : "",
                    LocalDateTime.now().toString());

            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(config.getUrl()))
                    .header("Content-Type", "application/json")
                    .header("X-Webhook-Event", eventType)
                    .POST(HttpRequest.BodyPublishers.ofString(payload))
                    .timeout(Duration.ofSeconds(10))
                    .build();

            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            log.info("Webhook sent to {} for event {}: status {}", config.getUrl(), eventType, response.statusCode());
        } catch (Exception e) {
            log.warn("Failed to send webhook to {}: {}", config.getUrl(), e.getMessage());
        }
    }

    public WebhookConfig createWebhook(WebhookConfig config) {
        return webhookConfigRepository.save(config);
    }

    public List<WebhookConfig> getAllWebhooks() {
        return webhookConfigRepository.findAll();
    }

    public void deleteWebhook(Long id) {
        webhookConfigRepository.deleteById(id);
    }
}
