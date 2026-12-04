package com.codeinspector.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record AddCommentRequest(
		@NotBlank(message = "Comment text is required") @Size(max = 4000) String comment
) {
}
