package com.codeinspector.dto;

import java.time.Instant;

public record ProjectDto(
		Long id,
		String name,
		String description,
		String status,
		RepositoryResponseDto repository,
		String defaultBranch,
		boolean autoAnalysis,
		int teamCount,
		java.util.List<TeamBriefDto> teams,
		UserDto createdBy,
		Instant createdAt,
		Instant updatedAt,
		ProjectStatsDto stats
) {
}
