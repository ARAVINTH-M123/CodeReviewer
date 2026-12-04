package com.codeinspector.dto;

public record SourceFile(
		String relativePath,
		String fileName,
		String content
) {
}