package com.codeinspector.ai;

public record AIRequest(
		String prompt,
		String context,
		String repositoryFullName,
		String commitSha
) {
}