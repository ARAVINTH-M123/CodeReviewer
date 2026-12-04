package com.codeinspector.github;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

@JsonIgnoreProperties(ignoreUnknown = true)
public record GitHubCommitPersonResponse(
		String name,
		String email,
		String date
) {
}