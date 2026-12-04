package com.codeinspector.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.List;

import org.springframework.stereotype.Service;

import com.codeinspector.analysis.NormalizedFinding;
import com.codeinspector.analysis.ScoringProperties;
import com.codeinspector.analysis.StaticAnalysisService;
import com.codeinspector.dto.ReviewRequest;
import com.codeinspector.dto.ReviewResult;
import com.codeinspector.dto.SourceFile;
import com.codeinspector.entity.IssueSeverity;

/**
 * Deterministic aggregation of analysis findings into the documented
 * quality score and technical-debt estimate.
 *
 * <p>Quality score = max(0, 100 - (criticalWeight*C + highWeight*H +
 * mediumWeight*M + lowWeight*L)). The default weights (25 / 12.5 / 6 / 2)
 * preserve the formula of the original implementation and are configurable
 * through the scoring properties.</p>
 *
 * <p>Technical debt = the sum of the remediation-effort estimates (minutes)
 * of every finding of the run, resolved per rule by the rule catalog.</p>
 */
@Service
public class ReviewAggregationService {

	private final ScoringProperties scoringProperties;

	public ReviewAggregationService(ScoringProperties scoringProperties) {
		this.scoringProperties = scoringProperties;
	}

	public ReviewResult aggregate(
			ReviewRequest reviewRequest,
			List<SourceFile> sourceFiles,
			List<NormalizedFinding> findings,
			List<StaticAnalysisService.AnalyzerStatus> analyzerStatuses
	) {
		int criticalIssues = countSeverity(findings, IssueSeverity.CRITICAL);
		int highIssues = countSeverity(findings, IssueSeverity.HIGH);
		int mediumIssues = countSeverity(findings, IssueSeverity.MEDIUM);
		int lowIssues = countSeverity(findings, IssueSeverity.LOW);
		int totalIssues = findings.size();
		int totalFilesScanned = sourceFiles.size();
		long totalLinesScanned = sourceFiles.stream()
				.mapToLong(file -> countLines(file.content()))
				.sum();
		long technicalDebtMinutes = findings.stream()
				.mapToLong(finding -> finding.remediationMinutes() == null ? 0L : finding.remediationMinutes())
				.sum();

		BigDecimal qualityScore = calculateQualityScore(criticalIssues, highIssues, mediumIssues, lowIssues);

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
				Instant.now(),
				null,
				null);
	}

	private int countSeverity(List<NormalizedFinding> findings, IssueSeverity severity) {
		return (int) findings.stream().filter(finding -> finding.severity() == severity).count();
	}

	private long countLines(String content) {
		if (content == null || content.isBlank()) {
			return 0;
		}
		return content.lines().count();
	}

	private BigDecimal calculateQualityScore(int criticalIssues, int highIssues, int mediumIssues, int lowIssues) {
		ScoringProperties.Weights weights = scoringProperties.weights();
		double penalty = criticalIssues * weights.critical()
				+ highIssues * weights.high()
				+ mediumIssues * weights.medium()
				+ lowIssues * weights.low();
		double score = Math.max(0.0, 100.0 - penalty);
		return BigDecimal.valueOf(score).setScale(2, RoundingMode.HALF_UP);
	}
}
