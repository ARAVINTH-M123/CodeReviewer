package com.codeinspector.dto;

public record AnalyzerStatusDto(
		Long reviewId,
		String analyzer,
		String status,
		Long durationMs,
		String message
) {
}
