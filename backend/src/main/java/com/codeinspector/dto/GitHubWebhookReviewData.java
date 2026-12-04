package com.codeinspector.dto;

import java.time.Instant;

public record GitHubWebhookReviewData(
		String repositoryName,
		String branchName,
		String commitId,
		String pusherName,
		Instant timestamp,
		String repositoryFullName,
		String repositoryHtmlUrl,
		String repositoryCloneUrl,
		boolean repositoryPrivate,
		String defaultBranch,
		String deliveryId
) {
}