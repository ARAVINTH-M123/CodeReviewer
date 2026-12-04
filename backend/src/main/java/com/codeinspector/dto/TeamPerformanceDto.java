package com.codeinspector.dto;

import java.math.BigDecimal;

public record TeamPerformanceDto(
		Long teamId,
		String teamName,
		long memberCount,
		long projectCount,
		long totalCommits,
		BigDecimal avgQualityScore,
		long openFindings,
		long criticalFindings
) {
}
