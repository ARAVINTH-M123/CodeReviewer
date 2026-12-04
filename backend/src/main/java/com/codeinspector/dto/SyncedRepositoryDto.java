package com.codeinspector.dto;

public record SyncedRepositoryDto(
		Long id,
		Long installationId,
		String fullName,
		String owner,
		String name,
		boolean privateRepository,
		String defaultBranch,
		String htmlUrl,
		String language,
		boolean active,
		Long linkedProjectId,
		String linkedProjectName,
		java.time.Instant syncedAt
) {
}
