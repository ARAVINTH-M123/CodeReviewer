package com.codeinspector.service;

import java.security.MessageDigest;
import java.time.Instant;
import java.util.HexFormat;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import jakarta.annotation.PostConstruct;

import com.codeinspector.entity.WebhookEvent;
import com.codeinspector.entity.WebhookEventStatus;
import com.codeinspector.exception.GitHubConfigurationException;
import com.codeinspector.exception.WebhookPayloadException;
import com.codeinspector.exception.WebhookSignatureException;
import com.codeinspector.repository.WebhookEventRepository;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/**
 * Receives GitHub webhook deliveries. Every delivery is verified, logged
 * and deduplicated by delivery id before any processing starts.
 *
 * The handler never blocks on analysis: the actual work happens in
 * {@link WebhookEventProcessor} inside one short transaction, and the
 * analysis itself runs asynchronously through the job queue.
 */
@Service
public class GitHubWebhookService {

	private static final Logger logger = LoggerFactory.getLogger(GitHubWebhookService.class);
	private static final String SIGNATURE_PREFIX = "sha256=";
	private static final int MAX_PAYLOAD_LOG_LENGTH = 65536;

	private final String webhookSecret;
	private final WebhookEventRepository webhookEventRepository;
	private final WebhookEventProcessor eventProcessor;
	private final com.codeinspector.github.GitHubAppJwtService appJwtService;
	private final ObjectMapper objectMapper = new tools.jackson.databind.json.JsonMapper();

	public GitHubWebhookService(
			@Value("${app.github.webhook.secret}") String webhookSecret,
			WebhookEventRepository webhookEventRepository,
			WebhookEventProcessor eventProcessor,
			com.codeinspector.github.GitHubAppJwtService appJwtService
	) {
		this.webhookSecret = webhookSecret;
		this.webhookEventRepository = webhookEventRepository;
		this.eventProcessor = eventProcessor;
		this.appJwtService = appJwtService;
	}

	@PostConstruct
	public void validateConfiguredWebhookSecret() {
		if (appJwtService.isConfigured() && (webhookSecret == null || webhookSecret.isBlank())) {
			throw new GitHubConfigurationException(
					"GitHub App is configured but GITHUB_WEBHOOK_SECRET is missing.");
		}
	}

	public void handleWebhook(byte[] rawPayload, String signatureHeader, String deliveryId, String eventType) {
		validateSignature(rawPayload, signatureHeader);
		String payload = new String(rawPayload, java.nio.charset.StandardCharsets.UTF_8);

		if (eventType == null || eventType.isBlank()) {
			throw new WebhookPayloadException("Missing X-GitHub-Event header");
		}

		JsonNode root = parsePayload(payload);
		String repositoryFullName = root.path("repository").path("full_name").asText(null);
		Long installationId = root.hasNonNull("installation") && root.path("installation").hasNonNull("id")
				? root.path("installation").path("id").asLong()
				: null;

		WebhookEvent event = recordEvent(deliveryId, eventType, root, repositoryFullName, installationId);
		if (event == null) {
			// GitHub redelivery: already processed.
			return;
		}

		try {
			WebhookEventStatus status = eventProcessor.process(event, root, eventType);
			event.setStatus(status);
			if ("push".equals(eventType) || "pull_request".equals(eventType)) {
				logger.info("GitHub webhook delivery {} for {} completed with status {}",
						deliveryId, repositoryFullName, status);
			}
		} catch (DataIntegrityViolationException exception) {
			// A review for this delivery already exists (crash between event
			// persistence and review persistence). Treat as processed.
			event.setStatus(WebhookEventStatus.PROCESSED);
		} catch (RuntimeException exception) {
			logger.error("Webhook delivery {} ({}) for {} failed", deliveryId, eventType, repositoryFullName,
					exception);
			event.setStatus(WebhookEventStatus.ERROR);
			event.setErrorMessage(truncate(exception.getMessage()));
		} finally {
			event.setProcessedAt(Instant.now());
			saveEvent(event);
		}
	}

	private WebhookEvent recordEvent(String deliveryId, String eventType, JsonNode root, String repositoryFullName,
			Long installationId) {
		if (deliveryId == null || deliveryId.isBlank()) {
			throw new WebhookPayloadException("Missing X-GitHub-Delivery header");
		}
		if (webhookEventRepository.findByDeliveryId(deliveryId).isPresent()) {
			logger.info("Duplicate webhook delivery {} ignored", deliveryId);
			return null;
		}
		String payload = truncate(root.toString());
		WebhookEvent event = WebhookEvent.create(
				deliveryId,
				eventType,
				root.path("action").asText(null),
				repositoryFullName,
				installationId,
				WebhookEventStatus.RECEIVED,
				payload);
		try {
			return webhookEventRepository.saveAndFlush(event);
		} catch (DataIntegrityViolationException exception) {
			logger.info("Duplicate webhook delivery {} ignored (unique constraint)", deliveryId);
			return null;
		}
	}

	private void saveEvent(WebhookEvent event) {
		try {
			webhookEventRepository.save(event);
		} catch (DataIntegrityViolationException ignored) {
			// already recorded
		}
	}

	private JsonNode parsePayload(String payload) {
		try {
			return objectMapper.readTree(payload);
		} catch (Exception exception) {
			throw new WebhookPayloadException("Unable to parse GitHub webhook payload");
		}
	}

	private void validateSignature(String payload, String signatureHeader) {
		validateSignature(payload.getBytes(java.nio.charset.StandardCharsets.UTF_8), signatureHeader);
	}

	private void validateSignature(byte[] rawPayload, String signatureHeader) {
		if (webhookSecret == null || webhookSecret.isBlank()) {
			throw new GitHubConfigurationException("GitHub webhook secret is not configured");
		}
		if (signatureHeader == null || signatureHeader.isBlank()) {
			throw new WebhookSignatureException("Missing GitHub webhook signature");
		}

		String expectedSignature = SIGNATURE_PREFIX + hmacSha256Hex(webhookSecret, rawPayload);
		if (!MessageDigest.isEqual(expectedSignature.getBytes(java.nio.charset.StandardCharsets.UTF_8),
				signatureHeader.getBytes(java.nio.charset.StandardCharsets.UTF_8))) {
			throw new WebhookSignatureException("Invalid GitHub webhook signature");
		}
	}

	private String hmacSha256Hex(String secret, String payload) {
		return hmacSha256Hex(secret, payload.getBytes(java.nio.charset.StandardCharsets.UTF_8));
	}

	private String hmacSha256Hex(String secret, byte[] rawPayload) {
		try {
			javax.crypto.Mac mac = javax.crypto.Mac.getInstance("HmacSHA256");
			javax.crypto.spec.SecretKeySpec keySpec = new javax.crypto.spec.SecretKeySpec(
					secret.getBytes(java.nio.charset.StandardCharsets.UTF_8), "HmacSHA256");
			mac.init(keySpec);
			byte[] hash = mac.doFinal(rawPayload);
			return HexFormat.of().formatHex(hash);
		} catch (java.security.GeneralSecurityException exception) {
			throw new IllegalStateException("Unable to validate GitHub webhook signature", exception);
		}
	}

	private String truncate(String value) {
		if (value == null) {
			return null;
		}
		return value.length() <= MAX_PAYLOAD_LOG_LENGTH ? value : value.substring(0, MAX_PAYLOAD_LOG_LENGTH);
	}
}
