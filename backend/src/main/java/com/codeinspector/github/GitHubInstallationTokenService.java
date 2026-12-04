package com.codeinspector.github;

import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

import com.codeinspector.exception.GitHubConfigurationException;

/**
 * Creates and caches short-lived installation access tokens. Tokens are
 * refreshed five minutes before expiry, so analysis workers never use an
 * expired token and no long-lived credential is ever stored.
 */
@Service
public class GitHubInstallationTokenService {

	private static final Logger logger = LoggerFactory.getLogger(GitHubInstallationTokenService.class);
	private static final long REFRESH_MARGIN_SECONDS = 300;

	private final GitHubAppJwtService appJwtService;
	private final RestClient appRestClient;
	private final Map<Long, CachedToken> cache = new ConcurrentHashMap<>();

	private record CachedToken(String token, Instant expiresAt) {
		boolean needsRefresh() {
			return Instant.now().isAfter(expiresAt.minusSeconds(REFRESH_MARGIN_SECONDS));
		}
	}

	public GitHubInstallationTokenService(GitHubAppJwtService appJwtService, GitHubClientProperties clientProperties) {
		this.appJwtService = appJwtService;
		this.appRestClient = RestClient.builder()
				.baseUrl(clientProperties.baseUrl())
				.defaultHeader("Accept", "application/vnd.github+json")
				.defaultHeader("X-GitHub-Api-Version", "2022-11-28")
				.build();
	}

	public boolean isConfigured() {
		return appJwtService.isConfigured();
	}

	/**
	 * Returns a valid installation access token. Never cached beyond GitHub's
	 * one hour lifetime; always refreshes before expiry.
	 */
	public String getInstallationToken(long installationId) {
		if (!appJwtService.isConfigured()) {
			throw new GitHubConfigurationException(
					"GitHub App is not configured; installation access tokens are unavailable");
		}
		CachedToken cached = cache.get(installationId);
		if (cached == null || cached.needsRefresh()) {
			cached = requestToken(installationId);
			cache.put(installationId, cached);
			logger.debug("Refreshed GitHub installation access token for installation {}", installationId);
		}
		return cached.token();
	}

	public void evict(long installationId) {
		cache.remove(installationId);
	}

	private CachedToken requestToken(long installationId) {
		String appJwt = appJwtService.createAppJwt();
		GitHubAccessTokenResponse response = appRestClient.post()
				.uri("/app/installations/{id}/access_tokens", installationId)
				.headers(headers -> headers.setBearerAuth(appJwt))
				.retrieve()
				.body(GitHubAccessTokenResponse.class);
		if (response == null || response.token() == null) {
			throw new GitHubApiException("GitHub returned no installation access token");
		}
		Instant expiresAt = response.expiresAt() == null ? Instant.now().plusSeconds(3000) : response.expiresAt();
		return new CachedToken(response.token(), expiresAt);
	}
}
