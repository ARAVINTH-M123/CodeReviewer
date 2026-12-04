package com.codeinspector.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public record GitHubInstallationCompleteRequest(
		@NotNull @Positive Long installationId,
		@NotBlank String state,
		@NotBlank String setupAction
) {
}
