package com.codeinspector.dto;

import java.math.BigDecimal;

public record ProjectComparisonDto(
		Long projectId,
		String projectName,
		long commitCount,
		long analyzedCommits,
		BigDecimal avgQualityScore,
		long totalFindings,
		long criticalFindings,
		long technicalDebtMinutes
) {
}
