package com.codeinspector.dto;

import java.time.Instant;
import java.util.List;

public record FindingDetailDto(
		Long id,
		String title,
		String severity,
		String category,
		String resolutionStatus,
		String confidence,
		Integer remediationMinutes,
		String filePath,
		Integer lineNumber,
		Integer endLineNumber,
		String analyzer,
		String ruleKey,
		String description,
		String recommendation,
		String codeSnippet,
		Long projectId,
		String projectName,
		Long commitId,
		String commitSha,
		String commitUrl,
		String authorLogin,
		Instant detectedAt,
		String dismissedReason,
		String fixCommitSha,
		UserDto resolvedBy,
		Instant resolvedAt,
		List<CommentDto> comments,
		List<ResolutionHistoryDto> resolutionHistory
) {
	public record CommentDto(
			Long id,
			UserDto author,
			String comment,
			Instant createdAt
	) {
	}

	public record ResolutionHistoryDto(
			Long id,
			String action,
			UserDto actor,
			String note,
			String fixCommitSha,
			Instant createdAt
	) {
	}
}
