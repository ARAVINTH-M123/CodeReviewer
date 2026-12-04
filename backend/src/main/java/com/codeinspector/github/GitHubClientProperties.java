package com.codeinspector.github;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app.github.api")
public record GitHubClientProperties(
		String baseUrl
) {
}