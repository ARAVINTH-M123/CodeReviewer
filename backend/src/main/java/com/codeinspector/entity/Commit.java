package com.codeinspector.entity;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.ForeignKey;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(
		name = "commits",
		uniqueConstraints = {
			@UniqueConstraint(name = "uk_commits_repository_sha", columnNames = {"repository_id", "commit_sha"})
		},
		indexes = {
			@Index(name = "idx_commits_author_login", columnList = "author_login"),
			@Index(name = "idx_commits_committed_at", columnList = "committed_at"),
			@Index(name = "idx_commits_latest_status", columnList = "latest_status")
		}
)
@Getter
@Setter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Commit {

	public static Commit create(GitRepository repository, String commitSha, String branchName) {
		Commit commit = new Commit();
		commit.repository = repository;
		commit.commitSha = commitSha;
		commit.branchName = branchName;
		commit.firstSeenAt = Instant.now();
		return commit;
	}

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "repository_id", nullable = false, foreignKey = @ForeignKey(name = "fk_commits_repository"))
	private GitRepository repository;

	@Column(name = "commit_sha", nullable = false, length = 64)
	private String commitSha;

	@Column(name = "commit_message", columnDefinition = "text")
	private String commitMessage;

	@Column(name = "author_name", length = 255)
	private String authorName;

	@Column(name = "author_email", length = 255)
	private String authorEmail;

	@Column(name = "author_login", length = 255)
	private String authorLogin;

	@Column(name = "committed_at")
	private Instant committedAt;

	@Column(name = "commit_url", length = 1024)
	private String commitUrl;

	@Column(name = "branch_name", length = 255)
	private String branchName;

	@Column(name = "first_seen_at", nullable = false)
	private Instant firstSeenAt;

	/**
	 * Denormalized summary of the latest analysis run, maintained when a run
	 * completes so that commit listings stay a single-table query.
	 */
	@Column(name = "latest_review_id")
	private Long latestReviewId;

	@Column(name = "latest_status", length = 32)
	private String latestStatus;

	@Column(name = "latest_quality_score", precision = 5, scale = 2)
	private java.math.BigDecimal latestQualityScore;

	@Column(name = "latest_criticality", length = 32)
	private String latestCriticality;

	@Column(name = "latest_total_issues")
	private Integer latestTotalIssues;
}
