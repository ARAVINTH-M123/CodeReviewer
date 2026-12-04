package com.codeinspector.entity;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.ForeignKey;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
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
		name = "pull_requests",
		uniqueConstraints = {
			@UniqueConstraint(name = "uk_pull_requests_repo_number", columnNames = {"repository_id", "pr_number"})
		}
)
@Getter
@Setter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class PullRequest {

	public static PullRequest create(GitRepository repository, int prNumber, String title, String state) {
		PullRequest pullRequest = new PullRequest();
		pullRequest.repository = repository;
		pullRequest.prNumber = prNumber;
		pullRequest.title = title;
		pullRequest.state = state;
		return pullRequest;
	}

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "repository_id", nullable = false, foreignKey = @ForeignKey(name = "fk_pull_requests_repository"))
	private GitRepository repository;

	@Column(name = "pr_number", nullable = false)
	private Integer prNumber;

	@Column(name = "title", length = 512)
	private String title;

	@Column(name = "state", nullable = false, length = 32)
	private String state;

	@Column(name = "head_sha", length = 64)
	private String headSha;

	@Column(name = "head_branch", length = 255)
	private String headBranch;

	@Column(name = "base_branch", length = 255)
	private String baseBranch;

	@Column(name = "author_login", length = 255)
	private String authorLogin;

	@Column(name = "pr_url", length = 1024)
	private String prUrl;

	@Column(name = "opened_at")
	private Instant openedAt;

	@Column(name = "updated_at")
	private Instant updatedAt;
}
