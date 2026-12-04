package com.codeinspector.dto;

public record ProblemFileDto(
		String filePath,
		long total,
		long critical,
		long high
) {
}
