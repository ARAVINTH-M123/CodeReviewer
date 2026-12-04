package com.codeinspector.github;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * GitHub App credentials. The private key is read from an environment
 * variable (PEM content, optionally with \n escapes) or from a resource/file
 * path. When neither is configured, the GitHub App integration is disabled.
 */
@ConfigurationProperties(prefix = "app.github.app")
public record GitHubAppProperties(
		Long appId,
		String privateKey,
		String privateKeyFile,
		String clientId,
		String slug,
		String installationUrl,
		String setupUrl
) {
	public GitHubAppProperties {
		privateKey = privateKey == null || privateKey.isBlank() ? null : privateKey;
		privateKeyFile = privateKeyFile == null || privateKeyFile.isBlank() ? null : privateKeyFile;
		clientId = clientId == null || clientId.isBlank() ? null : clientId;
		slug = slug == null || slug.isBlank() ? null : slug;
		installationUrl = installationUrl == null || installationUrl.isBlank() ? null : installationUrl;
		setupUrl = setupUrl == null || setupUrl.isBlank() ? null : setupUrl;

		boolean partiallyConfigured = appId != null || privateKey != null || privateKeyFile != null;
		if (partiallyConfigured
				&& (appId == null || appId <= 0 || (privateKey == null && privateKeyFile == null))) {
			throw new IllegalStateException(
					"GitHub App is partially configured: set a positive GITHUB_APP_ID and a private key or GITHUB_APP_PRIVATE_KEY_PATH.");
		}
	}

	public boolean isConfigured() {
		return appId != null && appId > 0 && (privateKey != null || privateKeyFile != null);
	}

	public boolean isInstallationFlowConfigured() {
		return isConfigured() && (installationUrl != null || slug != null);
	}

	public String resolvedInstallationUrl() {
		if (installationUrl != null) {
			return installationUrl;
		}
		return slug == null ? null : "https://github.com/apps/" + slug + "/installations/new";
	}
}
