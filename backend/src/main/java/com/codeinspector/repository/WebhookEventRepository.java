package com.codeinspector.repository;

import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import com.codeinspector.entity.WebhookEvent;
import com.codeinspector.entity.WebhookEventStatus;

public interface WebhookEventRepository extends JpaRepository<WebhookEvent, Long> {

	Optional<WebhookEvent> findByDeliveryId(String deliveryId);

	Page<WebhookEvent> findAllByOrderByReceivedAtDesc(Pageable pageable);

	long countByStatus(WebhookEventStatus status);
}
