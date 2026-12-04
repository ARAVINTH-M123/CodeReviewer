package com.codeinspector.dto;

import java.math.BigDecimal;
import java.time.Instant;

public record ProjectStatsDto(
		long commitCount,
		long analyzedCommits,
		long totalFindings,
		long openFindings,
		long criticalFindings,
		long securityFindings,
		BigDecimal avgQualityScore,
		long technicalDebtMinutes,
		Instant lastAnalyzedAt
) {
}
