package com.codeinspector.service;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.codeinspector.analysis.NormalizedFinding;
import com.codeinspector.dto.ReviewResult;
import com.codeinspector.entity.AppUser;
import com.codeinspector.entity.Commit;
import com.codeinspector.entity.FindingResolution;
import com.codeinspector.entity.FindingResolutionStatus;
import com.codeinspector.entity.GitRepository;
import com.codeinspector.entity.Issue;
import com.codeinspector.entity.IssueCategory;
import com.codeinspector.entity.IssueSeverity;
import com.codeinspector.entity.Review;
import com.codeinspector.entity.ReviewAnalyzerStatus;
import com.codeinspector.entity.ReviewStatus;
import com.codeinspector.entity.ReviewSummary;
import com.codeinspector.exception.ReviewProcessingException;
import com.codeinspector.repository.CommitRepository;
import com.codeinspector.repository.FindingResolutionRepository;
import com.codeinspector.repository.IssueRepository;
import com.codeinspector.repository.ReviewAnalyzerStatusRepository;
import com.codeinspector.repository.ReviewRepository;

/**
 * Persists a completed analysis run: findings, summary, per-analyzer status,
 * the denormalized commit statistics and the automatic verification of
 * findings previously marked as fixed.
 */
@Service
public class ReviewPersistenceService {

        private final ReviewRepository reviewRepository;
        private final IssueRepository issueRepository;
        private final ReviewAnalyzerStatusRepository analyzerStatusRepository;
        private final FindingResolutionRepository findingResolutionRepository;
        private final CommitRepository commitRepository;

        public ReviewPersistenceService(ReviewRepository reviewRepository, IssueRepository issueRepository,
                        ReviewAnalyzerStatusRepository analyzerStatusRepository,
                        FindingResolutionRepository findingResolutionRepository, CommitRepository commitRepository) {
                this.reviewRepository = reviewRepository;
                this.issueRepository = issueRepository;
                this.analyzerStatusRepository = analyzerStatusRepository;
                this.findingResolutionRepository = findingResolutionRepository;
                this.commitRepository = commitRepository;
        }

        @Transactional
        public ReviewResult persist(Review review, Commit commit, ReviewResult reviewResult) {
                try {
                        review.setStatus(ReviewStatus.COMPLETED);
                        review.setCompletedAt(reviewResult.completedAt());
                        review.setAnalysisDurationMs(System.currentTimeMillis()
                                        - review.getTriggeredAt().toEpochMilli());

                        ReviewSummary summary = ReviewSummary.create(
                                        review,
                                        reviewResult.qualityScore(),
                                        reviewResult.totalFilesScanned(),
                                        (int) reviewResult.totalLinesScanned(),
                                        reviewResult.totalIssues(),
                                        reviewResult.criticalIssues(),
                                        reviewResult.highIssues(),
                                        reviewResult.mediumIssues(),
                                        reviewResult.lowIssues(),
                                        reviewResult.technicalDebtMinutes(),
                                        reviewResult.completedAt());
                        review.setSummary(summary);

                        List<Issue> issues = new ArrayList<>();
                        for (NormalizedFinding finding : reviewResult.findings()) {
                                issues.add(buildIssue(review, finding));
                        }

                        Review savedReview = reviewRepository.save(review);
                        issueRepository.saveAll(issues);

                        if (reviewResult.analyzerStatuses() != null) {
                                for (var status : reviewResult.analyzerStatuses()) {
                                        analyzerStatusRepository.save(ReviewAnalyzerStatus.create(
                                                        savedReview,
                                                        status.analyzer(),
                                                        status.status(),
                                                        status.durationMs(),
                                                        status.message()));
                                }
                        }

                        updateCommitStatistics(commit, savedReview, issues);

                        verifyMarkedFixedFindings(savedReview, reviewResult.findings());

                        return reviewResult.withIds(savedReview.getId(), savedReview.getRepository().getId());
                } catch (Exception exception) {
                        throw new ReviewProcessingException("Failed to persist review result", exception);
                }
        }

        private Issue buildIssue(Review review, NormalizedFinding finding) {
                return Issue.createFinding(
                                review,
                                finding.filePath(),
                                finding.startLine() == null ? 1 : finding.startLine(),
                                finding.endLine(),
                                finding.severity(),
                                finding.category(),
                                finding.analyzer() + ":" + finding.ruleId(),
                                finding.analyzer(),
                                finding.confidence(),
                                finding.remediationMinutes(),
                                truncate(finding.title(), 250),
                                finding.description(),
                                finding.recommendation(),
                                finding.codeSnippet());
        }

        /**
         * Updates the denormalized latest-run statistics on the commit so listing
         * queries stay single-table.
         */
        private void updateCommitStatistics(Commit commit, Review review, List<Issue> issues) {
                if (commit == null) {
                        return;
                }
                commit.setLatestReviewId(review.getId());
                commit.setLatestStatus(review.getStatus().name());
                if (review.getSummary() != null) {
                        commit.setLatestQualityScore(review.getSummary().getQualityScore());
                        commit.setLatestTotalIssues(review.getSummary().getTotalIssues());
                }
                commit.setLatestCriticality(resolveCriticality(issues));
                commitRepository.save(commit);
        }

        private String resolveCriticality(List<Issue> issues) {
                Set<IssueSeverity> severities = new HashSet<>();
                for (Issue issue : issues) {
                        severities.add(issue.getSeverity());
                }
                if (severities.contains(IssueSeverity.CRITICAL)) {
                        return "CRITICAL";
                }
                if (severities.contains(IssueSeverity.HIGH)) {
                        return "HIGH";
                }
                if (severities.contains(IssueSeverity.MEDIUM)) {
                        return "MEDIUM";
                }
                if (severities.contains(IssueSeverity.LOW)) {
                        return "LOW";
                }
                return "NONE";
        }

        /**
         * Verification workflow: findings previously marked as fixed are verified
         * when a newer analysis run of the same file no longer reports the same
         * rule, and automatically re-opened when it still does.
         */
        private void verifyMarkedFixedFindings(Review review, List<NormalizedFinding> currentFindings) {
                GitRepository repository = review.getRepository();
                Set<String> currentRules = new HashSet<>();
                Set<String> files = new HashSet<>();
                for (NormalizedFinding finding : currentFindings) {
                        currentRules.add(finding.filePath() + "|" + finding.analyzer() + ":" + finding.ruleId());
                        files.add(finding.filePath());
                }

                List<Issue> markedFixed = issueRepository.findMarkedFixedByRepositoryAndFiles(
                                repository.getId(), review.getId(), files);
                for (Issue issue : markedFixed) {
                        if (issue.getReview().getId().equals(review.getId())) {
                                continue;
                        }
                        String ruleKey = issue.getFilePath() + "|" + issue.getRuleKey();
                        if (currentRules.contains(ruleKey)) {
                                issue.setResolutionStatus(FindingResolutionStatus.OPEN);
                                issue.setResolved(false);
                                issue.setResolvedAt(null);
                                issue.setResolvedBy(null);
                                findingResolutionRepository.save(FindingResolution.create(
                                                issue,
                                                com.codeinspector.entity.ResolutionAction.AUTO_REOPENED,
                                                null,
                                                "The issue reappeared in a newer analysis of this file.",
                                                null));
                        } else {
                                issue.setResolutionStatus(FindingResolutionStatus.RESOLVED);
                                issue.setResolved(true);
                                issue.setResolvedAt(java.time.Instant.now());
                                findingResolutionRepository.save(FindingResolution.create(
                                                issue,
                                                com.codeinspector.entity.ResolutionAction.AUTO_VERIFIED,
                                                null,
                                                "Verified automatically: the rule no longer appears in a newer analysis of this file.",
                                                null));
                        }
                }
        }

        private String truncate(String value, int maxLength) {
                if (value == null) {
                        return null;
                }
                return value.length() <= maxLength ? value : value.substring(0, maxLength - 3) + "...";
        }
}
