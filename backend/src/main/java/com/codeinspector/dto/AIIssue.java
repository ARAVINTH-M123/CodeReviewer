package com.codeinspector.dto;

public record AIIssue(
		String provider,
		String relativePath,
		String fileName,
		Integer lineNumber,
		String severity,
		String issue,
		String description,
		String suggestion
) {
}