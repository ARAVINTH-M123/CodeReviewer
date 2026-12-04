package com.codeinspector.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record CreateUserRequest(
		@NotBlank(message = "Full name is required") @Size(max = 255) String fullName,
		@NotBlank(message = "Email is required") @Email(message = "Email must be valid") @Size(max = 255) String email,
		@NotBlank(message = "Initial password is required")
		@Size(min = 8, max = 128, message = "Password must be between 8 and 128 characters") String password,
		@NotNull(message = "Role is required") String role,
		@Pattern(regexp = "^[a-zA-Z0-9-]*$", message = "GitHub login may only contain letters, digits and hyphens")
		@Size(max = 255) String githubLogin
) {
}
