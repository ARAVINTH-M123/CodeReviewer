package com.codeinspector.github;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

@JsonIgnoreProperties(ignoreUnknown = true)
public record GitHubCommitAuthorResponse(
		String login,
		Long id,
		String html_url
) {
}