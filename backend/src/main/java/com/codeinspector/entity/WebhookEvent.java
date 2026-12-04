package com.codeinspector.entity;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Every received GitHub webhook delivery is logged here. The unique index on
 * delivery_id provides idempotent event processing: GitHub redeliveries are
 * detected and skipped.
 */
@Entity
@Table(
                name = "webhook_events",
                uniqueConstraints = {
                        @UniqueConstraint(name = "uk_webhook_events_delivery", columnNames = "delivery_id")
                },
                indexes = {
                        @Index(name = "idx_webhook_events_type", columnList = "event_type"),
                        @Index(name = "idx_webhook_events_status", columnList = "status")
                }
)
@Getter
@Setter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class WebhookEvent {

        public static WebhookEvent create(String deliveryId, String eventType, String action, String repositoryFullName,
                        Long installationId, WebhookEventStatus status, String payload) {
                WebhookEvent event = new WebhookEvent();
                event.deliveryId = deliveryId;
                event.eventType = eventType;
                event.action = action;
                event.repositoryFullName = repositoryFullName;
                event.installationId = installationId;
                event.status = status;
                event.payload = payload;
                event.receivedAt = Instant.now();
                return event;
        }

        @Id
        @GeneratedValue(strategy = GenerationType.IDENTITY)
        private Long id;

        @Column(name = "delivery_id", nullable = false, length = 255)
        private String deliveryId;

        @Column(name = "event_type", nullable = false, length = 64)
        private String eventType;

        @Column(name = "action", length = 64)
        private String action;

        @Column(name = "repository_full_name", length = 511)
        private String repositoryFullName;

        @Column(name = "installation_id")
        private Long installationId;

        @Enumerated(EnumType.STRING)
        @Column(name = "status", nullable = false, length = 64)
        private WebhookEventStatus status;

        @Column(name = "error_message", columnDefinition = "text")
        private String errorMessage;

        @Column(name = "payload", columnDefinition = "text")
        private String payload;

        @Column(name = "received_at", nullable = false)
        private Instant receivedAt;

        @Column(name = "processed_at")
        private Instant processedAt;
}
