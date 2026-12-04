package com.codeinspector.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import jakarta.validation.constraints.Pattern;

import java.util.List;

public record CreateProjectRequest(
		@NotBlank(message = "Project name is required") @Size(max = 255) String name,
		@Size(max = 4000) String description,
		@NotNull(message = "A GitHub repository must be selected") Long repositoryId,
		@Pattern(regexp = "^[a-zA-Z0-9._/-]*$", message = "Branch name contains invalid characters")
		@Size(max = 255) String defaultBranch,
		Boolean autoAnalysis,
		List<Long> teamIds
) {
}
