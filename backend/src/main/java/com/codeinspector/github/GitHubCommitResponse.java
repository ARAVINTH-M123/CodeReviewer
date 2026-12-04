package com.codeinspector.github;

import java.util.List;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

@JsonIgnoreProperties(ignoreUnknown = true)
public record GitHubCommitResponse(
		String sha,
		String html_url,
		GitHubCommitDetailResponse commit,
		GitHubCommitAuthorResponse author,
		GitHubCommitAuthorResponse committer,
		List<GitHubChangedFileResponse> files
) {
}