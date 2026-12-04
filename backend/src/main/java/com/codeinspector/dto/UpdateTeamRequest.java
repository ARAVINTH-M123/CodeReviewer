package com.codeinspector.dto;

import jakarta.validation.constraints.Size;

public record UpdateTeamRequest(
		@Size(min = 1, max = 255) String name,
		@Size(max = 4000) String description,
		String status
) {
}
