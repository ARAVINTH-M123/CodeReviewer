package com.codeinspector.controller;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import com.codeinspector.service.GitHubWebhookService;

@RestController
public class GitHubWebhookController {
	private final GitHubWebhookService webhookService;

	public GitHubWebhookController(GitHubWebhookService webhookService) {
		this.webhookService = webhookService;
	}

	/**
	 * GitHub webhook receiver. The payload is verified with the configured
	 * webhook secret (HMAC-SHA256). The event type header selects the
	 * workflow: pushes and pull request events are handled separately.
	 */
	@PostMapping({ "/api/github/webhook", "/api/webhooks/github" })
	public ResponseEntity<Void> receiveGitHubWebhook(
			@RequestBody byte[] payload,
			@RequestHeader("X-Hub-Signature-256") String signature,
			@RequestHeader("X-GitHub-Delivery") String deliveryId,
			@RequestHeader(value = "X-GitHub-Event", required = false) String eventType
	) {
		webhookService.handleWebhook(payload, signature, deliveryId, eventType);
		return ResponseEntity.ok().build();
	}
}
