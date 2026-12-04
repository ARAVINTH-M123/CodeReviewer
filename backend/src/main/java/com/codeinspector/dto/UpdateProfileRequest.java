package com.codeinspector.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record UpdateProfileRequest(
		@NotBlank(message = "Full name is required") @Size(max = 255) String fullName,
		@Pattern(regexp = "^[a-zA-Z0-9-]*$", message = "GitHub login may only contain letters, digits and hyphens")
		@Size(max = 255) String githubLogin
) {
}
