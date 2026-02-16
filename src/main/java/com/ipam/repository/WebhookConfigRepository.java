package com.ipam.repository;

import com.ipam.model.WebhookConfig;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface WebhookConfigRepository extends JpaRepository<WebhookConfig, Long> {

    List<WebhookConfig> findByActiveTrue();

    List<WebhookConfig> findByEventTypeAndActiveTrue(String eventType);

    List<WebhookConfig> findByEventTypeInAndActiveTrue(List<String> eventTypes);
}
