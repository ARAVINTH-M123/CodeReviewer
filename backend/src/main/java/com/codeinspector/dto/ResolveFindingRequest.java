package com.codeinspector.dto;

import jakarta.validation.constraints.Size;

public record ResolveFindingRequest(
		@Size(max = 4000) String note,
		@jakarta.validation.constraints.Pattern(regexp = "^[a-fA-F0-9]{6,40}$",
				message = "Fix commit must be a commit sha")
		String fixCommitSha
) {
}
