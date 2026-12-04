package com.codeinspector.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

public record TrendPointDto(
		LocalDate date,
		BigDecimal avgQualityScore,
		long commits,
		long findings
) {
}
