package com.codeinspector.dto;

import java.time.Instant;

public record ReviewRequest(
		String repositoryOwner,
		String repositoryName,
		String repositoryFullName,
		String repositoryHtmlUrl,
		String repositoryCloneUrl,
		String defaultBranch,
		boolean repositoryPrivate,
		String branchName,
		String commitSha,
		String pusherName,
		Instant timestamp,
		String deliveryId
) {
}