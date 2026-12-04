package com.codeinspector.dto;

import jakarta.validation.constraints.Size;

public record UpdateUserRequest(
		@Size(max = 255) String fullName,
		@Size(max = 255) String githubLogin,
		String role,
		Boolean enabled
) {
}
