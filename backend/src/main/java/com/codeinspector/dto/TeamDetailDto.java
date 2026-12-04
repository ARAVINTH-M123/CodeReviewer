package com.codeinspector.dto;

import java.time.Instant;
import java.util.List;

public record TeamDetailDto(
		Long id,
		String name,
		String description,
		String status,
		UserDto lead,
		List<TeamMemberDto> members,
		List<TeamProjectDto> projects,
		TeamStatsDto stats,
		List<ActivityDto> recentActivities,
		Instant createdAt,
		Instant updatedAt
) {
}
