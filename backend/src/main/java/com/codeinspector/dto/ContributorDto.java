package com.codeinspector.dto;

public record ContributorDto(
		String login,
		String name,
		String email,
		long commitCount
) {
}
