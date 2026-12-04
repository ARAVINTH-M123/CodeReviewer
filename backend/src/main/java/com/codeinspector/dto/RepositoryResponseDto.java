package com.codeinspector.dto;

import java.time.Instant;

public record RepositoryResponseDto(
		Long id,
		String githubOwner,
		String githubRepositoryName,
		String githubFullName,
		String githubHtmlUrl,
		String githubCloneUrl,
		String defaultBranch,
		boolean privateRepository,
		boolean active,
		long reviewCount,
		Instant lastReviewedAt
) {
}