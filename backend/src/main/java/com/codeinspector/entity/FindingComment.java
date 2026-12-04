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

import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(
		name = "finding_comments",
		indexes = {
			@Index(name = "idx_finding_comments_issue", columnList = "issue_id")
		}
)
@Getter
@Setter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class FindingComment {

	public static FindingComment create(Issue issue, AppUser author, String comment) {
		FindingComment findingComment = new FindingComment();
		findingComment.issue = issue;
		findingComment.author = author;
		findingComment.comment = comment;
		findingComment.createdAt = Instant.now();
		return findingComment;
	}

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "issue_id", nullable = false, foreignKey = @ForeignKey(name = "fk_finding_comments_issue"))
	private Issue issue;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "author_id", nullable = false, foreignKey = @ForeignKey(name = "fk_finding_comments_author"))
	private AppUser author;

	@Column(name = "comment", nullable = false, columnDefinition = "text")
	private String comment;

	@Column(name = "created_at", nullable = false)
	private Instant createdAt;
}
