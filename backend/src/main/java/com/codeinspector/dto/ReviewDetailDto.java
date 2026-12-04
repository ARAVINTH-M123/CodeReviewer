package com.codeinspector.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public record ReviewDetailDto(
		Long id,
		RepositoryResponseDto repository,
		String branchName,
		String commitSha,
		String pusherName,
		String status,
		Instant triggeredAt,
		Instant completedAt,
		BigDecimal qualityScore,
		Integer totalFilesScanned,
		Integer totalLinesScanned,
		Integer totalIssues,
		Integer criticalIssues,
		Integer highIssues,
		Integer mediumIssues,
		Integer lowIssues,
		List<ReviewIssueDto> issues
) {
}