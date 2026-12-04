package com.codeinspector.dto;

import java.math.BigDecimal;
import java.time.Instant;

public record ReviewListItemDto(
		Long id,
		String repositoryName,
		String repositoryFullName,
		String branchName,
		String commitSha,
		String pusherName,
		String status,
		Instant triggeredAt,
		Instant completedAt,
		BigDecimal qualityScore,
		int issueCount
) {
}