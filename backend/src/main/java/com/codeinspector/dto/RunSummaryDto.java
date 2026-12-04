package com.codeinspector.dto;

import java.time.Instant;

public record RunSummaryDto(
		Long reviewId,
		String status,
		String triggeredSource,
		String triggeredBy,
		Instant triggeredAt,
		Instant completedAt,
		java.math.BigDecimal qualityScore,
		Integer totalIssues,
		Integer criticalIssues,
		Long durationMs
) {
}
