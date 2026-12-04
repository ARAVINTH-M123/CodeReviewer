package com.codeinspector.github;

import java.time.Instant;
import java.util.Map;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

@JsonIgnoreProperties(ignoreUnknown = true)
public record GitHubAccessTokenResponse(
		String token,
		String expires_at,
		Map<String, String> permissions
) {
	public Instant expiresAt() {
		return expires_at == null ? null : Instant.parse(expires_at);
	}
}
