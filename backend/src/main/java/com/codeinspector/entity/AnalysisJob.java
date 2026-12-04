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

@Entity
@Table(
		name = "analysis_jobs",
		indexes = {
			@Index(name = "idx_analysis_jobs_status", columnList = "status"),
			@Index(name = "idx_analysis_jobs_review", columnList = "review_id")
		}
)
@Getter
@Setter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class AnalysisJob {

	public static AnalysisJob create(Review review, AnalysisTrigger triggeredBy, int maxAttempts) {
		AnalysisJob job = new AnalysisJob();
		job.review = review;
		job.status = AnalysisJobStatus.QUEUED;
		job.attempts = 0;
		job.maxAttempts = maxAttempts;
		job.triggeredBy = triggeredBy;
		job.queuedAt = Instant.now();
		return job;
	}

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "review_id", nullable = false, foreignKey = @ForeignKey(name = "fk_analysis_jobs_review"))
	private Review review;

	@Enumerated(EnumType.STRING)
	@Column(name = "status", nullable = false, length = 32)
	private AnalysisJobStatus status;

	@Column(name = "attempts", nullable = false)
	private int attempts;

	@Column(name = "max_attempts", nullable = false)
	private int maxAttempts;

	@Column(name = "queued_at", nullable = false)
	private Instant queuedAt;

	@Column(name = "started_at")
	private Instant startedAt;

	@Column(name = "finished_at")
	private Instant finishedAt;

	@Column(name = "error_message", columnDefinition = "text")
	private String errorMessage;

	@Enumerated(EnumType.STRING)
	@Column(name = "triggered_by", nullable = false, length = 32)
	private AnalysisTrigger triggeredBy;
}
