package com.codeinspector.dto;

import java.time.Instant;

public record TeamDto(
		Long id,
		String name,
		String description,
		String status,
		Long leadUserId,
		String leadName,
		long memberCount,
		long projectCount,
		java.math.BigDecimal avgQualityScore,
		Instant createdAt
) {
}
