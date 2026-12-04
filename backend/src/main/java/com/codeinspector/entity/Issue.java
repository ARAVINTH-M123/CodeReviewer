package com.codeinspector.entity;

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
		name = "issues",
		indexes = {
			@Index(name = "idx_issues_review_id", columnList = "review_id"),
			@Index(name = "idx_issues_severity", columnList = "severity"),
			@Index(name = "idx_issues_file_path", columnList = "file_path")
		}
)
@Getter
@Setter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Issue {

	/**
	 * Legacy factory retained for backward compatibility. New code should use
	 * {@link #createFinding} which carries the full analyzer metadata.
	 */
	public static Issue create(
			Review review,
			String filePath,
			Integer lineNumber,
			IssueSeverity severity,
			IssueCategory category,
			String ruleKey,
			String title,
			String description,
			String recommendation,
			String codeSnippet,
			boolean resolved
	) {
		Issue issue = new Issue();
		issue.setReview(review);
		issue.setFilePath(filePath);
		issue.setLineNumber(lineNumber);
		issue.setSeverity(severity);
		issue.setCategory(category);
		issue.setRuleKey(ruleKey);
		issue.setTitle(title);
		issue.setDescription(description);
		issue.setRecommendation(recommendation);
		issue.setCodeSnippet(codeSnippet);
		issue.setResolved(resolved);
		issue.setResolutionStatus(resolved ? FindingResolutionStatus.RESOLVED : FindingResolutionStatus.OPEN);
		return issue;
	}

	public static Issue createFinding(
			Review review,
			String filePath,
			Integer lineNumber,
			Integer endLineNumber,
			IssueSeverity severity,
			IssueCategory category,
			String ruleKey,
			String analyzerName,
			String confidence,
			Integer remediationMinutes,
			String title,
			String description,
			String recommendation,
			String codeSnippet
	) {
		Issue issue = new Issue();
		issue.setReview(review);
		issue.setFilePath(filePath);
		issue.setLineNumber(lineNumber == null ? 1 : lineNumber);
		issue.setEndLineNumber(endLineNumber);
		issue.setSeverity(severity);
		issue.setCategory(category);
		issue.setRuleKey(ruleKey);
		issue.setAnalyzerName(analyzerName);
		issue.setConfidence(confidence);
		issue.setRemediationMinutes(remediationMinutes);
		issue.setTitle(title);
		issue.setDescription(description);
		issue.setRecommendation(recommendation);
		issue.setCodeSnippet(codeSnippet);
		issue.setResolved(false);
		issue.setResolutionStatus(FindingResolutionStatus.OPEN);
		return issue;
	}

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "review_id", nullable = false, foreignKey = @ForeignKey(name = "fk_issues_review"))
	private Review review;

	@Column(name = "file_path", nullable = false, length = 1024)
	private String filePath;

	@Column(name = "line_number", nullable = false)
	private Integer lineNumber;

	@Column(name = "column_number")
	private Integer columnNumber;

	@Enumerated(EnumType.STRING)
	@Column(name = "severity", nullable = false, length = 32)
	private IssueSeverity severity;

	@Enumerated(EnumType.STRING)
	@Column(name = "category", nullable = false, length = 64)
	private IssueCategory category;

	@Column(name = "rule_key", nullable = false, length = 255)
	private String ruleKey;

	@Column(name = "title", nullable = false, length = 255)
	private String title;

	@Column(name = "description", nullable = false, columnDefinition = "text")
	private String description;

	@Column(name = "recommendation", columnDefinition = "text")
	private String recommendation;

	@Column(name = "code_snippet", columnDefinition = "text")
	private String codeSnippet;

	@Column(name = "is_resolved", nullable = false)
	private boolean resolved = false;

	@Column(name = "analyzer_name", length = 64)
	private String analyzerName;

	@Column(name = "end_line_number")
	private Integer endLineNumber;

	@Column(name = "confidence", length = 32)
	private String confidence;

	@Column(name = "remediation_minutes")
	private Integer remediationMinutes;

	@Enumerated(EnumType.STRING)
	@Column(name = "resolution_status", nullable = false, length = 32)
	private FindingResolutionStatus resolutionStatus = FindingResolutionStatus.OPEN;

	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "resolved_by", foreignKey = @ForeignKey(name = "fk_issues_resolved_by"))
	private AppUser resolvedBy;

	@Column(name = "resolved_at")
	private java.time.Instant resolvedAt;

	@Column(name = "dismissed_reason", columnDefinition = "text")
	private String dismissedReason;

	@Column(name = "fix_commit_sha", length = 64)
	private String fixCommitSha;
}
