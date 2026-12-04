package com.codeinspector.service;

import java.util.List;
import java.util.Optional;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import com.codeinspector.analysis.NormalizedFinding;
import com.codeinspector.analysis.StaticAnalysisService;
import com.codeinspector.dto.ReviewRequest;
import com.codeinspector.dto.SourceFile;
import com.codeinspector.dto.ReviewResult;
import com.codeinspector.entity.AppUser;
import com.codeinspector.entity.Commit;
import com.codeinspector.entity.NotificationType;
import com.codeinspector.entity.Review;
import com.codeinspector.github.GitHubService;
import com.codeinspector.notification.NotificationService;
import com.codeinspector.repository.AppUserRepository;
import com.codeinspector.repository.ReviewRepository;
import com.codeinspector.github.GitHubCommitResponse;

/**
 * Executes one analysis run synchronously. Called by the queue workers
 * (RabbitMQ listener or in-process worker); the webhook never blocks on this.
 *
 * The workflow is: enrich the commit from the GitHub API (best effort),
 * fetch the changed files, run the enabled deterministic analyzers,
 * aggregate the documented quality score and technical debt, persist the
 * findings, and notify the users.
 *
 * There is intentionally no AI step: all findings come from deterministic
 * static analysis.
 */
@Service
public class ReviewOrchestratorService {

        private static final Logger logger = LoggerFactory.getLogger(ReviewOrchestratorService.class);

        private final GitHubService gitHubService;
        private final StaticAnalysisService staticAnalysisService;
        private final ReviewAggregationService reviewAggregationService;
        private final ReviewPersistenceService reviewPersistenceService;
        private final NotificationService notificationService;
        private final AppUserRepository appUserRepository;
        private final ReviewRepository reviewRepository;

        public ReviewOrchestratorService(
                        GitHubService gitHubService,
                        StaticAnalysisService staticAnalysisService,
                        ReviewAggregationService reviewAggregationService,
                        ReviewPersistenceService reviewPersistenceService,
                        NotificationService notificationService,
                        AppUserRepository appUserRepository,
                        ReviewRepository reviewRepository
        ) {
                this.gitHubService = gitHubService;
                this.staticAnalysisService = staticAnalysisService;
                this.reviewAggregationService = reviewAggregationService;
                this.reviewPersistenceService = reviewPersistenceService;
                this.notificationService = notificationService;
                this.appUserRepository = appUserRepository;
                this.reviewRepository = reviewRepository;
        }

        /**
         * Executes one analysis run. Loads the run with all required associations
         * (repository, installation, commit, project) up-front so the long-running
         * analysis does not depend on an open session.
         */
        public void run(Long reviewId) {
                Review review = reviewRepository.findWithDetailsById(reviewId)
                                .orElseThrow(() -> new IllegalStateException("Analysis run " + reviewId + " no longer exists"));
                run(review);
        }

        public void run(Review review) {
                long start = System.currentTimeMillis();
                Commit commit = review.getCommit();
                if (commit == null) {
                        throw new IllegalStateException("The analysis run has no commit linked");
                }

                Long installationId = review.getRepository().getInstallation() == null
                                ? null
                                : review.getRepository().getInstallation().getId();
                String owner = review.getRepository().getGithubOwner();
                String repoName = review.getRepository().getGithubRepositoryName();

                enrichCommit(commit, owner, repoName, review.getCommitSha(), installationId);

                List<SourceFile> sourceFiles = gitHubService.getSourceFiles(
                                owner, repoName, review.getCommitSha(), installationId, true);

                StaticAnalysisService.AnalysisOutput analysis = staticAnalysisService.analyze(sourceFiles);

                ReviewRequest request = toReviewRequest(review);
                ReviewResult result = reviewAggregationService.aggregate(request, sourceFiles,
                                analysis.findings(), analysis.analyzerStatuses());

                reviewPersistenceService.persist(review, commit, result);

                long duration = System.currentTimeMillis() - start;
                logger.info("Analysis of commit {} completed in {}ms with {} findings",
                                review.getCommitSha(), duration, result.totalIssues());

                notifyCompleted(review, result);
        }

        private void enrichCommit(Commit commit, String owner, String repoName, String sha, Long installationId) {
                try {
                        GitHubCommitResponse commitResponse = gitHubService.getCommit(owner, repoName, sha, installationId);
                        if (commitResponse.sha() != null) {
                                commit.setCommitSha(commitResponse.sha());
                        }
                        if (commitResponse.html_url() != null) {
                                commit.setCommitUrl(commitResponse.html_url());
                        }
                        if (commitResponse.commit() != null && commitResponse.commit().message() != null) {
                                commit.setCommitMessage(commitResponse.commit().message());
                        }
                        if (commitResponse.commit() != null && commitResponse.commit().author() != null) {
                                var author = commitResponse.commit().author();
                                if (author.name() != null) {
                                        commit.setAuthorName(author.name());
                                }
                                if (author.email() != null) {
                                        commit.setAuthorEmail(author.email());
                                }
                                if (author.date() != null) {
                                        try {
                                                commit.setCommittedAt(java.time.Instant.parse(author.date()));
                                        } catch (Exception ignored) {
                                                // keep webhook-provided timestamp
                                        }
                                }
                        }
                        if (commitResponse.author() != null && commitResponse.author().login() != null) {
                                commit.setAuthorLogin(commitResponse.author().login());
                        }
                } catch (Exception exception) {
                        logger.warn("Could not enrich commit {} from the GitHub API; using webhook data only", sha, exception);
                }
        }

        private void notifyCompleted(Review review, ReviewResult result) {
                String projectLabel = review.getProject() == null
                                ? review.getRepository().getGithubFullName()
                                : review.getProject().getName();
                String shortSha = review.getCommitSha().substring(0, Math.min(7, review.getCommitSha().length()));
                String link = review.getProject() == null ? null : "/projects/" + review.getProject().getId();

                notificationService.notifyManagers(
                                NotificationType.ANALYSIS_COMPLETED,
                                "Analysis completed",
                                "Commit " + shortSha + " in project '" + projectLabel + "' was analyzed: "
                                                + result.totalIssues() + " findings, quality score " + result.qualityScore() + ".",
                                link);

                if (result.criticalIssues() > 0) {
                        notificationService.notifyManagers(
                                        NotificationType.CRITICAL_FINDINGS,
                                        "Critical findings detected",
                                        "Commit " + shortSha + " in project '" + projectLabel + "' introduced "
                                                        + result.criticalIssues() + " critical finding(s).",
                                        link);
                        notifyCommitAuthor(review, NotificationType.CRITICAL_FINDINGS,
                                        "Critical findings in your commit",
                                        "Your commit " + shortSha + " in project '" + projectLabel + "' introduced "
                                                        + result.criticalIssues() + " critical finding(s).",
                                        link);
                } else {
                        notifyCommitAuthor(review, NotificationType.ANALYSIS_COMPLETED,
                                        "Your commit was analyzed",
                                        "Your commit " + shortSha + " in project '" + projectLabel + "' was analyzed: "
                                                        + result.totalIssues() + " findings, quality score " + result.qualityScore() + ".",
                                        link);
                }
        }

        private void notifyCommitAuthor(Review review, NotificationType type, String title, String body, String link) {
                Commit commit = review.getCommit();
                if (commit == null) {
                        return;
                }
                Optional<AppUser> author = Optional.empty();
                if (commit.getAuthorLogin() != null && !commit.getAuthorLogin().isBlank()) {
                        author = appUserRepository.findByGithubLoginIgnoreCase(commit.getAuthorLogin());
                }
                if (author.isEmpty() && commit.getAuthorEmail() != null) {
                        author = appUserRepository.findAll().stream()
                                        .filter(user -> commit.getAuthorEmail().equalsIgnoreCase(user.getEmail()))
                                        .findFirst();
                }
                author.ifPresent(user -> notificationService.notifyUser(user, type, title, body, link));
        }

        private ReviewRequest toReviewRequest(Review review) {
                return new ReviewRequest(
                                review.getRepository().getGithubOwner(),
                                review.getRepository().getGithubRepositoryName(),
                                review.getRepository().getGithubFullName(),
                                review.getRepository().getGithubHtmlUrl(),
                                review.getRepository().getGithubCloneUrl(),
                                review.getRepository().getDefaultBranch(),
                                review.getRepository().isPrivateRepository(),
                                review.getBranchName(),
                                review.getCommitSha(),
                                review.getPusherLogin(),
                                review.getTriggeredAt(),
                                review.getGithubDeliveryId()
                );
        }
}
