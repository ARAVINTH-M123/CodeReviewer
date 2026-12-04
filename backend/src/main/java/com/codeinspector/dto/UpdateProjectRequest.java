package com.codeinspector.dto;

import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.util.List;

public record UpdateProjectRequest(
		@Size(min = 1, max = 255) String name,
		@Size(max = 4000) String description,
		@Pattern(regexp = "^[a-zA-Z0-9._/-]*$", message = "Branch name contains invalid characters")
		@Size(max = 255) String defaultBranch,
		Boolean autoAnalysis,
		String status,
		List<Long> teamIds
) {
}
