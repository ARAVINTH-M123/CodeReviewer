package com.codeinspector.entity;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import jakarta.persistence.CascadeType;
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
import jakarta.persistence.OneToMany;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(
		name = "reviews",
		uniqueConstraints = {
			@UniqueConstraint(name = "uk_reviews_github_delivery_id", columnNames = "github_delivery_id")
		},
		indexes = {
			@Index(name = "idx_reviews_repository_id", columnList = "repository_id"),
			@Index(name = "idx_reviews_commit_sha", columnList = "commit_sha")
		}
)
@Getter
@Setter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Review {

	/**
	 * Legacy factory retained for backward compatibility with the original
	 * webhook flow. New code should use the extended factory below.
	 */
	public static Review create(
			GitRepository repository,
			String githubDeliveryId,
			String commitSha,
			String branchName,
			String pusherLogin,
			Instant triggeredAt,
			ReviewStatus status
	) {
		Review review = new Review();
		review.setRepository(repository);
		review.setGithubDeliveryId(githubDeliveryId);
		review.setCommitSha(commitSha);
		review.setBranchName(branchName);
		review.setPusherLogin(pusherLogin);
		review.setTriggeredAt(triggeredAt);
		review.setStatus(status);
		review.setTriggeredSource(AnalysisTrigger.WEBHOOK);
		return review;
	}

	public static Review create(
			GitRepository repository,
			Project project,
			Commit commit,
			PullRequest pullRequest,
			String githubDeliveryId,
			String commitSha,
			String branchName,
			String pusherLogin,
			Instant triggeredAt,
			ReviewStatus status,
			AnalysisTrigger triggeredSource
	) {
		Review review = new Review();
		review.setRepository(repository);
		review.setProject(project);
		review.setCommit(commit);
		review.setPullRequest(pullRequest);
		review.setGithubDeliveryId(githubDeliveryId);
		review.setCommitSha(commitSha);
		review.setBranchName(branchName);
		review.setPusherLogin(pusherLogin);
		review.setTriggeredAt(triggeredAt);
		review.setStatus(status);
		review.setTriggeredSource(triggeredSource);
		return review;
	}

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "repository_id", nullable = false, foreignKey = @ForeignKey(name = "fk_reviews_repository"))
	private GitRepository repository;

	@Column(name = "github_delivery_id", nullable = false, length = 255)
	private String githubDeliveryId;

	@Column(name = "commit_sha", nullable = false, length = 64)
	private String commitSha;

	@Column(name = "branch_name", nullable = false, length = 255)
	private String branchName;

	@Column(name = "pusher_login", nullable = false, length = 255)
	private String pusherLogin;

	@Column(name = "triggered_at", nullable = false)
	private Instant triggeredAt;

	@Column(name = "completed_at")
	private Instant completedAt;

	@Enumerated(EnumType.STRING)
	@Column(name = "status", nullable = false, length = 32)
	private ReviewStatus status;

	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "commit_id", foreignKey = @ForeignKey(name = "fk_reviews_commit"))
	private Commit commit;

	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "project_id", foreignKey = @ForeignKey(name = "fk_reviews_project"))
	private Project project;

	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "pull_request_id", foreignKey = @ForeignKey(name = "fk_reviews_pull_request"))
	private PullRequest pullRequest;

	@Enumerated(EnumType.STRING)
	@Column(name = "triggered_source", nullable = false, length = 32)
	private AnalysisTrigger triggeredSource;

	@Column(name = "analysis_duration_ms")
	private Long analysisDurationMs;

	@OneToMany(mappedBy = "review", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.LAZY)
	private List<Issue> issues = new ArrayList<>();

	@OneToOne(mappedBy = "review", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.LAZY)
	private ReviewSummary summary;
}
