package com.codeinspector.entity;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.ForeignKey;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Execution status of a single analyzer within an analysis run, including the
 * reason why an analyzer was skipped (for example when Docker is not
 * available for container-based analyzers).
 */
@Entity
@Table(
		name = "review_analyzer_status",
		indexes = {
			@Index(name = "idx_review_analyzer_status_review", columnList = "review_id")
		}
)
@Getter
@Setter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ReviewAnalyzerStatus {

	public static ReviewAnalyzerStatus create(Review review, String analyzer, AnalyzerExecStatus status,
			Long durationMs, String errorMessage) {
		ReviewAnalyzerStatus analyzerStatus = new ReviewAnalyzerStatus();
		analyzerStatus.review = review;
		analyzerStatus.analyzer = analyzer;
		analyzerStatus.status = status;
		analyzerStatus.durationMs = durationMs;
		analyzerStatus.errorMessage = errorMessage;
		return analyzerStatus;
	}

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "review_id", nullable = false, foreignKey = @ForeignKey(name = "fk_ras_review"))
	private Review review;

	@Column(name = "analyzer", nullable = false, length = 64)
	private String analyzer;

	@Enumerated(EnumType.STRING)
	@Column(name = "status", nullable = false, length = 64)
	private AnalyzerExecStatus status;

	@Column(name = "duration_ms")
	private Long durationMs;

	@Column(name = "error_message", columnDefinition = "text")
	private String errorMessage;
}
