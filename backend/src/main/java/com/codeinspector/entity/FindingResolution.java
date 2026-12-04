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
 * History of resolution actions taken on a finding. Every state transition is
 * recorded here, including automatic verification and re-opening decisions
 * taken by the analysis engine when a newer analysis run covers the same file.
 */
@Entity
@Table(
		name = "finding_resolutions",
		indexes = {
			@Index(name = "idx_finding_resolutions_issue", columnList = "issue_id")
		}
)
@Getter
@Setter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class FindingResolution {

	public static FindingResolution create(Issue issue, ResolutionAction action, AppUser actor, String note,
			String fixCommitSha) {
		FindingResolution resolution = new FindingResolution();
		resolution.issue = issue;
		resolution.action = action;
		resolution.actor = actor;
		resolution.note = note;
		resolution.fixCommitSha = fixCommitSha;
		resolution.createdAt = Instant.now();
		return resolution;
	}

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "issue_id", nullable = false, foreignKey = @ForeignKey(name = "fk_finding_resolutions_issue"))
	private Issue issue;

	@Enumerated(EnumType.STRING)
	@Column(name = "action", nullable = false, length = 32)
	private ResolutionAction action;

	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "actor_id", foreignKey = @ForeignKey(name = "fk_finding_resolutions_actor"))
	private AppUser actor;

	@Column(name = "note", columnDefinition = "text")
	private String note;

	@Column(name = "fix_commit_sha", length = 64)
	private String fixCommitSha;

	@Column(name = "created_at", nullable = false)
	private Instant createdAt;
}
