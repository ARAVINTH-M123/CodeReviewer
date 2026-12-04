package com.codeinspector.dto;

import java.time.Instant;
import java.util.List;

public record FindingListItemDto(
		Long id,
		String title,
		String severity,
		String category,
		String resolutionStatus,
		String filePath,
		Integer lineNumber,
		String analyzer,
		String ruleKey,
		Long projectId,
		String projectName,
		Long commitId,
		String commitSha,
		String authorLogin,
		Integer remediationMinutes,
		Instant detectedAt
) {
}
