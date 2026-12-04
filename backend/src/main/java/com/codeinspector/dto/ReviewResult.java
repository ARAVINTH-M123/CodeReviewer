package com.codeinspector.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import com.codeinspector.analysis.NormalizedFinding;
import com.codeinspector.analysis.StaticAnalysisService;

/**
 * Internal result of one analysis run, consumed by persistence and the
 * notification email. All analysis is deterministic static analysis; the
 * result contains no AI-generated content.
 */
public record ReviewResult(
		ReviewRequest reviewRequest,
		List<NormalizedFinding> findings,
		List<StaticAnalysisService.AnalyzerStatus> analyzerStatuses,
		BigDecimal qualityScore,
		int totalFilesScanned,
		long totalLinesScanned,
		int totalIssues,
		int criticalIssues,
		int highIssues,
		int mediumIssues,
		int lowIssues,
		long technicalDebtMinutes,
		Instant completedAt,
		Long reviewId,
		Long repositoryId
) {

	public ReviewResult withIds(Long reviewId, Long repositoryId) {
		return new ReviewResult(
				reviewRequest,
				findings,
				analyzerStatuses,
				qualityScore,
				totalFilesScanned,
				totalLinesScanned,
				totalIssues,
				criticalIssues,
				highIssues,
				mediumIssues,
				lowIssues,
				technicalDebtMinutes,
				completedAt,
				reviewId,
				repositoryId);
	}
}
