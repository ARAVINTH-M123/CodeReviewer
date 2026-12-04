package com.codeinspector.dto;

import java.time.Instant;

public record TeamMemberDto(
		Long userId,
		String email,
		String fullName,
		String githubLogin,
		String role,
		Instant joinedAt,
		boolean isLead
) {
}
