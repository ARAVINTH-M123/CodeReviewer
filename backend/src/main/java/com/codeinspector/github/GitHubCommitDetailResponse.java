package com.codeinspector.github;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

@JsonIgnoreProperties(ignoreUnknown = true)
public record GitHubCommitDetailResponse(
		String message,
		GitHubCommitPersonResponse author,
		GitHubCommitPersonResponse committer
) {
}