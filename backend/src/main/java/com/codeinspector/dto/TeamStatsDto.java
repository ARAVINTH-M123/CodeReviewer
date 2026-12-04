package com.codeinspector.dto;

import java.math.BigDecimal;

public record TeamStatsDto(
		long memberCount,
		long projectCount,
		long totalCommits,
		BigDecimal avgQualityScore,
		long openFindings,
		long criticalFindings
) {
}
