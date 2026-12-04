package com.codeinspector.dto;

import java.time.Instant;
import java.util.List;

public record InstallationDto(
		Long id,
		Long accountGithubId,
		String accountLogin,
		String accountName,
		String accountType,
		String status,
		Instant installedAt,
		Instant lastSyncedAt,
		int repositoryCount
) {
}
