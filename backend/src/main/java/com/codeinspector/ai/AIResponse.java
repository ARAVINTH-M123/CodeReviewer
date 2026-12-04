package com.codeinspector.ai;

public record AIResponse(
		AIProvider provider,
		String content,
		boolean dummy
) {
}