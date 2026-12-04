package com.codeinspector.dto;

import java.math.BigDecimal;
import java.util.List;

/**
 * Manager overview. The first fields preserve the original dashboard
 * response; the additional fields feed the extended overview cards.
 */
public record DashboardResponseDto(
		List<ReviewListItemDto> recentReviews,
		BigDecimal averageQualityScore,
		long connectedRepositoryCount,
		List<RepositoryResponseDto> connectedRepositories,
		long pendingReviewCount,
		List<DashboardActivityDto> recentActivity,
		long totalTeams,
		long totalEmployees,
		long activeProjects,
		long totalCommits,
		long openCriticalFindings,
		long technicalDebtMinutes,
		long queuedJobs,
		long runningJobs,
		long failedJobs,
		List<CommitListItemDto> recentCommits,
		List<TeamQualityDto> teamQuality,
		List<DashboardProjectDto> projectsWithMostCriticalIssues
) {
	public record TeamQualityDto(
			Long teamId,
			String teamName,
			BigDecimal avgQualityScore,
			long openFindings,
			long criticalFindings
	) {
	}

	public record DashboardProjectDto(
			Long projectId,
			String projectName,
			long criticalIssues,
			long openIssues,
			BigDecimal avgQualityScore
	) {
	}
}
