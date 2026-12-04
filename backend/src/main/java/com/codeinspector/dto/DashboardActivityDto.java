package com.codeinspector.dto;

import java.time.Instant;

public record DashboardActivityDto(
		Instant timestamp,
		String title,
		String description,
		String status
) {
}