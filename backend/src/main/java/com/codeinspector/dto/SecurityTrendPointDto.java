package com.codeinspector.dto;

import java.time.LocalDate;

public record SecurityTrendPointDto(
		LocalDate date,
		long securityFindings
) {
}
