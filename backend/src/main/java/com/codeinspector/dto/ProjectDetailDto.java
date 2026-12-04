package com.codeinspector.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public record ProjectDetailDto(
                Long id,
                String name,
                String description,
                String status,
                RepositoryResponseDto repository,
                String defaultBranch,
                boolean autoAnalysis,
                List<TeamBriefDto> teams,
                List<ContributorDto> contributors,
                ProjectStatsDto stats,
                List<CommitListItemDto> recentCommits,
                List<AnalysisRunDto> analysisHistory
) {
        public record AnalysisRunDto(
                        Long reviewId,
                        String status,
                        String triggeredSource,
                        String triggeredBy,
                        Instant triggeredAt,
                        Instant completedAt,
                        BigDecimal qualityScore,
                        Integer totalIssues,
                        Integer criticalIssues,
                        Long durationMs
        ) {
        }
}
