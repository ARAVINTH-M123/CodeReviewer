package com.codeinspector.dto;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * A commit row as shown in commit listings. The analysis information is the
 * denormalized summary of the latest analysis run for the commit.
 */
public record CommitListItemDto(
                Long id,
                String commitSha,
                String commitMessage,
                String authorName,
                String authorLogin,
                Long projectId,
                String projectName,
                String repositoryFullName,
                String branchName,
                Instant committedAt,
                Instant firstSeenAt,
                String reviewStatus,
                BigDecimal qualityScore,
                String criticality,
                Integer totalIssues,
                String commitUrl
) {
}
