package com.codeinspector.dto;

import java.time.Instant;

public record UserDto(
		Long id,
		String email,
		String fullName,
		String role,
		String githubLogin,
		boolean mustChangePassword,
		boolean enabled,
		Instant createdAt
) {
}
