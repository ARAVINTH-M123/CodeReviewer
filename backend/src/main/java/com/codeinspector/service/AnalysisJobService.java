package com.codeinspector.service;

import java.time.Instant;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import com.codeinspector.analysis.AnalysisProperties;
import com.codeinspector.entity.AnalysisJob;
import com.codeinspector.entity.AnalysisJobStatus;
import com.codeinspector.entity.NotificationType;
import com.codeinspector.entity.Review;
import com.codeinspector.entity.ReviewStatus;
import com.codeinspector.notification.NotificationService;
import com.codeinspector.queue.AnalysisJobQueue;
import com.codeinspector.repository.AnalysisJobRepository;
import com.codeinspector.repository.ReviewRepository;

/**
 * Lifecycle management for asynchronous analysis jobs: creation, claiming
 * (atomically), retry accounting, failure handling, dead-letter handling and
 * a sweeper for stuck jobs.
 */
@Service
public class AnalysisJobService {

        private static final Logger logger = LoggerFactory.getLogger(AnalysisJobService.class);

        private final AnalysisJobRepository analysisJobRepository;
        private final ReviewRepository reviewRepository;
        private final ReviewOrchestratorService orchestratorService;
        private final NotificationService notificationService;
        private final AnalysisProperties properties;
        private final TransactionTemplate transactionTemplate;
        private final ObjectProvider<AnalysisJobQueue> analysisJobQueue;

        public AnalysisJobService(AnalysisJobRepository analysisJobRepository, ReviewRepository reviewRepository,
                        ReviewOrchestratorService orchestratorService, NotificationService notificationService,
                        AnalysisProperties properties, PlatformTransactionManager transactionManager,
                        ObjectProvider<AnalysisJobQueue> analysisJobQueue) {
                this.analysisJobRepository = analysisJobRepository;
                this.reviewRepository = reviewRepository;
                this.orchestratorService = orchestratorService;
                this.notificationService = notificationService;
                this.properties = properties;
                this.transactionTemplate = new TransactionTemplate(transactionManager);
                this.analysisJobQueue = analysisJobQueue;
        }

        @Transactional
        public AnalysisJob createJob(Review review, com.codeinspector.entity.AnalysisTrigger trigger) {
                return analysisJobRepository.save(
                                AnalysisJob.create(review, trigger, properties.maxAttempts()));
        }

        /**
         * Executes one attempt of a job. Returns true when the caller should
         * retry (message re-queued), false when the job reached a terminal state
         * or was already claimed by another worker.
         */
        public boolean execute(Long jobId) {
                AnalysisJob job = claim(jobId);
                if (job == null) {
                        return false;
                }
                Review review = job.getReview();
                boolean retriable = false;
                try {
                        orchestratorService.run(review.getId());
                        complete(job);
                } catch (Exception exception) {
                        logger.error("Analysis job {} failed (attempt {}/{})", jobId, job.getAttempts(), job.getMaxAttempts(),
                                        exception);
                        if (job.getAttempts() >= job.getMaxAttempts()) {
                                fail(job, exception.getMessage());
                        } else {
                                markRetry(job, exception.getMessage());
                                retriable = true;
                        }
                }
                return retriable;
        }

        /**
         * Claims the job atomically: only one worker can move a job from QUEUED
         * to RUNNING. Duplicate deliveries of the same job are no-ops.
         */
        private AnalysisJob claim(Long jobId) {
                return transactionTemplate.execute(status -> {
                        AnalysisJob job = analysisJobRepository.findById(jobId).orElse(null);
                        if (job == null) {
                                logger.warn("Analysis job {} does not exist", jobId);
                                return null;
                        }
                        if (job.getStatus() != AnalysisJobStatus.QUEUED) {
                                logger.info("Analysis job {} ignored because it is {}", jobId, job.getStatus());
                                return null;
                        }
                        job.setStatus(AnalysisJobStatus.RUNNING);
                        job.setAttempts(job.getAttempts() + 1);
                        job.setStartedAt(Instant.now());
                        AnalysisJob claimed = analysisJobRepository.save(job);

                        Review review = claimed.getReview();
                        review.setStatus(ReviewStatus.IN_PROGRESS);
                        reviewRepository.save(review);
                        return claimed;
                });
        }

        private void complete(AnalysisJob job) {
                transactionTemplate.executeWithoutResult(status -> {
                        job.setStatus(AnalysisJobStatus.COMPLETED);
                        job.setFinishedAt(Instant.now());
                        analysisJobRepository.save(job);
                });
        }

        private void fail(AnalysisJob job, String message) {
                transactionTemplate.executeWithoutResult(status -> {
                        job.setStatus(AnalysisJobStatus.FAILED);
                        job.setFinishedAt(Instant.now());
                        job.setErrorMessage(truncate(message));
                        analysisJobRepository.save(job);

                        Review review = job.getReview();
                        review.setStatus(ReviewStatus.FAILED);
                        review.setCompletedAt(Instant.now());
                        reviewRepository.save(review);

                        String projectLabel = review.getProject() == null
                                        ? review.getRepository().getGithubFullName()
                                        : review.getProject().getName();
                        notificationService.notifyManagers(
                                        NotificationType.ANALYSIS_FAILED,
                                        "Analysis failed",
                                        "The analysis of commit " + shortSha(review.getCommitSha()) + " in project '" + projectLabel
                                                        + "' failed after " + job.getMaxAttempts() + " attempts.",
                                        review.getProject() == null ? null : "/projects/" + review.getProject().getId());
                });
        }

        private void markRetry(AnalysisJob job, String message) {
                transactionTemplate.executeWithoutResult(status -> {
                        job.setStatus(AnalysisJobStatus.QUEUED);
                        job.setErrorMessage(truncate(message));
                        analysisJobRepository.save(job);

                        Review review = job.getReview();
                        review.setStatus(ReviewStatus.PENDING);
                        reviewRepository.save(review);
                });
        }

        @Transactional
        public void deadLetter(Long jobId) {
                analysisJobRepository.findById(jobId).ifPresent(job -> {
                        if (job.getStatus() == AnalysisJobStatus.COMPLETED) {
                                return;
                        }
                        job.setStatus(AnalysisJobStatus.DEAD_LETTERED);
                        job.setFinishedAt(Instant.now());
                        analysisJobRepository.save(job);
                        Review review = job.getReview();
                        review.setStatus(ReviewStatus.FAILED);
                        review.setCompletedAt(Instant.now());
                        reviewRepository.save(review);
                        logger.error("Analysis job {} was moved to the dead-letter queue", jobId);
                });
        }

        /**
         * Recovers jobs that were lost between persistence and enqueue (for
         * example after a crash) and fails jobs that exceeded the overall
         * timeout. The QUEUED->RUNNING claim check in {@link #execute} makes
         * re-enqueueing safe.
         */
        @Scheduled(fixedDelayString = "PT60S", initialDelayString = "PT60S")
        public void sweepStuckJobs() {
                Instant now = Instant.now();
                Instant requeueThreshold = now.minusSeconds(300);
                Instant timeoutThreshold = now.minusSeconds(properties.jobTimeoutMinutes() * 60L);

                List<AnalysisJob> queued = analysisJobRepository.findByStatusIn(List.of(AnalysisJobStatus.QUEUED));
                for (AnalysisJob job : queued) {
                        if (job.getQueuedAt().isAfter(requeueThreshold)) {
                                continue;
                        }
                        if (job.getAttempts() >= job.getMaxAttempts()) {
                                fail(job, "Job exceeded the maximum number of attempts while queued");
                        } else {
                                logger.info("Sweeper re-queues analysis job {} (queued at {})", job.getId(), job.getQueuedAt());
                                AnalysisJobQueue queue = analysisJobQueue.getIfAvailable();
                                if (queue != null) {
                                        queue.enqueue(job.getId());
                                }
                        }
                }

                List<AnalysisJob> running = analysisJobRepository.findByStatusIn(List.of(AnalysisJobStatus.RUNNING));
                for (AnalysisJob job : running) {
                        if (job.getStartedAt() != null && job.getStartedAt().isBefore(timeoutThreshold)) {
                                fail(job, "Analysis exceeded the configured timeout of " + properties.jobTimeoutMinutes()
                                                + " minutes");
                        }
                }
        }

        private String truncate(String message) {
                if (message == null) {
                        return null;
                }
                return message.length() <= 2000 ? message : message.substring(0, 1997) + "...";
        }

        private String shortSha(String sha) {
                return sha == null ? "?" : sha.substring(0, Math.min(7, sha.length()));
        }
}
