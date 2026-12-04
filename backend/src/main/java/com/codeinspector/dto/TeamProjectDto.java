package com.codeinspector.dto;

import java.math.BigDecimal;

public record TeamProjectDto(
		Long projectId,
		String name,
		String status,
		String repositoryFullName,
		BigDecimal avgQualityScore
) {
}
