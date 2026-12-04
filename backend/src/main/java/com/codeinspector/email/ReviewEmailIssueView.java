package com.codeinspector.email;

public record ReviewEmailIssueView(
		String fileName,
		Integer lineNumber,
		String severity,
		String issue,
		String description,
		String suggestion
) {
}