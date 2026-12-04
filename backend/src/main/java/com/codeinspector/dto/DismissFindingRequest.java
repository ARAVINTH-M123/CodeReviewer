package com.codeinspector.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record DismissFindingRequest(
		@NotBlank(message = "A dismissal reason is required") @Size(max = 4000) String reason
) {
}
