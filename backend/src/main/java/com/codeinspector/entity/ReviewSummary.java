package com.codeinspector.entity;

import java.math.BigDecimal;
import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.ForeignKey;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.MapsId;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "review_summaries")
@Getter
@Setter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ReviewSummary {

	public static ReviewSummary create(
			Review review,
			BigDecimal qualityScore,
			Integer totalFilesScanned,
			Integer totalLinesScanned,
			Integer totalIssues,
			Integer criticalIssues,
			Integer highIssues,
			Integer mediumIssues,
			Integer lowIssues,
			Long technicalDebtMinutes,
			Instant generatedAt
	) {
		ReviewSummary summary = new ReviewSummary();
		summary.setReview(review);
		summary.setQualityScore(qualityScore);
		summary.setTotalFilesScanned(totalFilesScanned);
		summary.setTotalLinesScanned(totalLinesScanned);
		summary.setTotalIssues(totalIssues);
		summary.setCriticalIssues(criticalIssues);
		summary.setHighIssues(highIssues);
		summary.setMediumIssues(mediumIssues);
		summary.setLowIssues(lowIssues);
		summary.setTechnicalDebtMinutes(technicalDebtMinutes == null ? 0L : technicalDebtMinutes);
		summary.setGeneratedAt(generatedAt);
		return summary;
	}

	@Id
	@Column(name = "review_id")
	private Long reviewId;

	@OneToOne(fetch = FetchType.LAZY, optional = false)
	@MapsId
	@JoinColumn(name = "review_id", nullable = false, foreignKey = @ForeignKey(name = "fk_review_summaries_review"))
	private Review review;

	@Column(name = "quality_score", nullable = false, precision = 5, scale = 2)
	private BigDecimal qualityScore;

	@Column(name = "total_files_scanned", nullable = false)
	private Integer totalFilesScanned;

	@Column(name = "total_lines_scanned", nullable = false)
	private Integer totalLinesScanned;

	@Column(name = "total_issues", nullable = false)
	private Integer totalIssues;

	@Column(name = "critical_issues", nullable = false)
	private Integer criticalIssues;

	@Column(name = "high_issues", nullable = false)
	private Integer highIssues;

	@Column(name = "medium_issues", nullable = false)
	private Integer mediumIssues;

	@Column(name = "low_issues", nullable = false)
	private Integer lowIssues;

	@Column(name = "technical_debt_minutes", nullable = false)
	private Long technicalDebtMinutes = 0L;

	@Column(name = "generated_at", nullable = false)
	private Instant generatedAt;
}
