package com.codeinspector.dto;

public record ReviewIssueDto(
		Long id,
		String fileName,
		Integer lineNumber,
		String severity,
		String issue,
		String description,
		String suggestion
) {
}