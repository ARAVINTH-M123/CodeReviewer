package com.codeinspector.dto;

import java.time.Instant;
import java.util.List;

public record CommitDetailDto(
		Long id,
		String commitSha,
		String commitMessage,
		String authorName,
		String authorLogin,
		String authorEmail,
		Instant committedAt,
		Instant firstSeenAt,
		String branchName,
		String commitUrl,
		Long projectId,
		String projectName,
		String repositoryFullName,
		String repositoryUrl,
		Long latestReviewId,
		String reviewStatus,
		String triggeredSource,
		java.math.BigDecimal qualityScore,
		String criticality,
		Integer totalIssues,
		Integer criticalIssues,
		Integer highIssues,
		Integer mediumIssues,
		Integer lowIssues,
		Integer filesScanned,
		Long technicalDebtMinutes,
		Long analysisDurationMs,
		List<AnalyzerStatusDto> analyzerStatuses,
		List<RunSummaryDto> runs,
		List<FindingListItemDto> findings
) {
}
