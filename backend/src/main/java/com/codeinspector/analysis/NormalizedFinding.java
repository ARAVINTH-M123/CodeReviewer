package com.codeinspector.analysis;

import com.codeinspector.entity.IssueCategory;
import com.codeinspector.entity.IssueSeverity;

/**
 * The common, normalized finding format shared by every analyzer. Severity,
 * category and remediation effort are already resolved through the
 * {@link RuleCatalog} when this record is created.
 */
public record NormalizedFinding(
		String analyzer,
		String ruleId,
		IssueSeverity severity,
		IssueCategory category,
		String confidence,
		Integer remediationMinutes,
		String filePath,
		String fileName,
		Integer startLine,
		Integer endLine,
		String title,
		String description,
		String recommendation,
		String codeSnippet
) {

	public static NormalizedFinding of(
			String analyzer,
			String ruleId,
			IssueSeverity severity,
			IssueCategory category,
			String confidence,
			Integer remediationMinutes,
			String filePath,
			Integer startLine,
			Integer endLine,
			String title,
			String description,
			String recommendation) {
		return new NormalizedFinding(
				analyzer,
				ruleId,
				severity,
				category,
				confidence,
				remediationMinutes,
				filePath,
				extractFileName(filePath),
				startLine,
				endLine,
				title,
				description,
				recommendation,
				null);
	}

	public String dedupeKey() {
		return analyzer + "|" + ruleId + "|" + filePath + "|" + startLine;
	}

	public String crossAnalyzerKey() {
		return filePath + "|" + startLine + "|" + endLine + "|" + title;
	}

	private static String extractFileName(String filePath) {
		if (filePath == null) {
			return null;
		}
		int separatorIndex = filePath.lastIndexOf('/');
		return separatorIndex >= 0 ? filePath.substring(separatorIndex + 1) : filePath;
	}
}
