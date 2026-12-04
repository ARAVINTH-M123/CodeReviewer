package com.codeinspector.dto;

import java.time.Instant;

public record ActivityDto(
		Instant timestamp,
		String title,
		String description,
		String type
) {
}
