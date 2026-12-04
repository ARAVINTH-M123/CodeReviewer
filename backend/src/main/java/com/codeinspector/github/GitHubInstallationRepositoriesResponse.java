package com.codeinspector.github;

import java.util.List;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

@JsonIgnoreProperties(ignoreUnknown = true)
public record GitHubInstallationRepositoriesResponse(
		Integer total_count,
		List<GitHubRepositoryResponse> repositories
) {
}
