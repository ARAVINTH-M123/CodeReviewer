package com.codeinspector.dto;

public record EmployeeContributionDto(
		Long userId,
		String fullName,
		String githubLogin,
		long commitCount,
		long findingsInOwnCommits,
		long findingsMarkedFixed
) {
}
