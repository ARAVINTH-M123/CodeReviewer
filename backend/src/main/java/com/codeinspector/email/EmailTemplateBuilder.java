package com.codeinspector.email;

import org.springframework.stereotype.Component;

import com.codeinspector.analysis.NormalizedFinding;
import com.codeinspector.dto.EmailRequest;
import com.codeinspector.dto.ReviewResult;

@Component
public class EmailTemplateBuilder {
	public ReviewEmailModel buildReviewSummaryModel(EmailRequest emailRequest) {
		ReviewResult reviewResult = emailRequest.reviewResult();
		return new ReviewEmailModel(
				reviewResult.reviewRequest().repositoryName(),
				reviewResult.reviewRequest().repositoryFullName(),
				reviewResult.reviewRequest().commitSha(),
				reviewResult.reviewRequest().branchName(),
				reviewResult.qualityScore(),
				reviewResult.criticalIssues(),
				reviewResult.highIssues(),
				reviewResult.mediumIssues(),
				reviewResult.lowIssues(),
				reviewResult.totalIssues(),
				reviewResult.findings().stream().map(this::toView).toList()
		);
	}

	private ReviewEmailIssueView toView(NormalizedFinding finding) {
		return new ReviewEmailIssueView(
				finding.fileName(),
				finding.startLine(),
				finding.severity().name(),
				finding.title(),
				finding.description(),
				finding.recommendation()
		);
	}
}
