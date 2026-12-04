package com.codeinspector.github;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

@JsonIgnoreProperties(ignoreUnknown = true)
public record GitHubRepositoryOwnerResponse(
		Long id,
		String login,
		String html_url,
		String type
) {
}