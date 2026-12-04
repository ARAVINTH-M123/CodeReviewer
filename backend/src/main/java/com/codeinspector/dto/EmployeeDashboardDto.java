package com.codeinspector.dto;

import java.math.BigDecimal;
import java.util.List;

public record EmployeeDashboardDto(
		long assignedProjectCount,
		long myCommits,
		long analyzedCommits,
		long openIssues,
		long criticalIssues,
		long resolvedIssues,
		BigDecimal avgQualityScore,
		List<CommitListItemDto> recentCommits,
		List<FindingListItemDto> recentFindings,
		List<FindingListItemDto> issuesRequiringAttention,
		long unreadNotifications
) {
}
