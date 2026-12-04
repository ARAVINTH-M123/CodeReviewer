package com.codeinspector.github;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

@JsonIgnoreProperties(ignoreUnknown = true)
public record GitHubChangedFileResponse(
		String sha,
		String filename,
		String status,
		Integer additions,
		Integer deletions,
		Integer changes,
		String blob_url,
		String raw_url,
		String contents_url,
		String patch
) {
}