package com.codeinspector.email;

import java.math.BigDecimal;
import java.util.List;

public record ReviewEmailModel(
		String repositoryName,
		String repositoryFullName,
		String commitSha,
		String branchName,
		BigDecimal qualityScore,
		Integer criticalIssues,
		Integer highIssues,
		Integer mediumIssues,
		Integer lowIssues,
		Integer totalIssues,
		List<ReviewEmailIssueView> issues
) {
}