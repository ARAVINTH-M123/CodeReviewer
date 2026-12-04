package com.codeinspector.service;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.codeinspector.dto.AnalyzerStatusDto;
import com.codeinspector.dto.CommitDetailDto;
import com.codeinspector.dto.CommitListItemDto;
import com.codeinspector.dto.FindingListItemDto;
import com.codeinspector.dto.RunSummaryDto;
import com.codeinspector.entity.AnalysisJob;
import com.codeinspector.entity.AnalysisTrigger;
import com.codeinspector.entity.AppUser;
import com.codeinspector.entity.Commit;
import com.codeinspector.entity.Project;
import com.codeinspector.entity.Review;
import com.codeinspector.entity.ReviewStatus;
import com.codeinspector.exception.ResourceNotFoundException;
import com.codeinspector.repository.AnalysisJobRepository;
import com.codeinspector.repository.CommitRepository;
import com.codeinspector.repository.IssueRepository;
import com.codeinspector.repository.ProjectRepository;
import com.codeinspector.repository.ReviewAnalyzerStatusRepository;
import com.codeinspector.repository.ReviewRepository;

/**
 * Commit queries: paginated commit history with filters (managers),
 * employee-scoped commit history, and the detailed commit analysis used by
 * the commit modal. Historical commits are never modified; a re-analysis
 * always creates a new analysis run.
 */
@Service
public class CommitQueryService {

	private final CommitRepository commitRepository;
	private final ReviewRepository reviewRepository;
	private final IssueRepository issueRepository;
	private final ProjectRepository projectRepository;
	private final ReviewAnalyzerStatusRepository analyzerStatusRepository;
	private final AnalysisJobRepository analysisJobRepository;
	private final ProjectAccessService projectAccessService;

	public CommitQueryService(CommitRepository commitRepository, ReviewRepository reviewRepository,
			IssueRepository issueRepository, ProjectRepository projectRepository,
			ReviewAnalyzerStatusRepository analyzerStatusRepository, AnalysisJobRepository analysisJobRepository,
			ProjectAccessService projectAccessService) {
		this.commitRepository = commitRepository;
		this.reviewRepository = reviewRepository;
		this.issueRepository = issueRepository;
		this.projectRepository = projectRepository;
		this.analyzerStatusRepository = analyzerStatusRepository;
		this.analysisJobRepository = analysisJobRepository;
		this.projectAccessService = projectAccessService;
	}

	public record CommitFilters(
			Long projectId,
			Long teamId,
			String authorLogin,
			String severity,
			String reviewStatus,
			String search,
			Instant from,
			Instant to
	) {
	}

	/**
	 * Global commit history across projects (managers), with filters.
	 */
	@Transactional(readOnly = true)
	public Page<CommitListItemDto> listCommits(CommitFilters filters, Pageable pageable) {
		return commitRepository.searchCommits(
				filters.projectId(),
				filters.teamId(),
				normalizeForSearch(filters.authorLogin()),
				filters.severity(),
				filters.reviewStatus(),
				normalizeForSearch(filters.search()),
				filters.from(),
				filters.to(),
				pageable)
				.map(commit -> toListItem(commit, projectFor(commit)));
	}

	/**
	 * Commits authored by the logged-in employee (matched by GitHub login,
	 * email or name).
	 */
	@Transactional(readOnly = true)
	public Page<CommitListItemDto> listMyCommits(AppUser user, Long projectId, String reviewStatus, Pageable pageable) {
		return commitRepository.searchMyCommits(
				user.getGithubLogin() == null ? "" : user.getGithubLogin(),
				user.getEmail(),
				user.getFullName(),
				projectId,
				reviewStatus,
				pageable)
				.map(commit -> toListItem(commit, projectFor(commit)));
	}

	/**
	 * Commit history for projects assigned to the user's teams.
	 */
	@Transactional(readOnly = true)
	public Page<CommitListItemDto> listMyProjectCommits(AppUser user, Pageable pageable) {
		return commitRepository.findByUserProjects(user.getId(), pageable)
				.map(commit -> toListItem(commit, projectFor(commit)));
	}

	/**
	 * Commit history of one project. Employees can only access projects
	 * assigned to their teams.
	 */
	@Transactional(readOnly = true)
	public Page<CommitListItemDto> listProjectCommits(AppUser user, Long projectId, String reviewStatus,
			String severity, String search, Pageable pageable) {
		Project project = projectAccessService.getAccessibleProject(user, projectId);
		return commitRepository.searchProjectCommits(
				project.getRepository() == null ? -1 : project.getRepository().getId(),
				reviewStatus, severity, normalizeForSearch(search), pageable)
				.map(commit -> toListItem(commit, project));
	}

	/**
	 * Detailed commit analysis: commit information, the latest completed run
	 * with all findings, analyzer statuses and the run history.
	 */
	@Transactional(readOnly = true)
	public CommitDetailDto getCommitDetail(AppUser user, Long commitId) {
		Commit commit = commitRepository.findWithRepositoryById(commitId)
				.orElseThrow(() -> new ResourceNotFoundException("Commit not found with id: " + commitId));

		Project project = commit.getRepository() == null ? null : projectFor(commit);
		if (project != null) {
			projectAccessService.assertAccess(user, project);
		}

		List<Review> runs = reviewRepository.findByCommitIdOrderByTriggeredAtDesc(commitId);
		Review latest = runs.isEmpty() ? null : runs.getFirst();

		List<FindingListItemDto> findings = latest == null ? List.of()
				: issueRepository.findByReviewId(latest.getId()).stream()
						.map(issue -> toFindingListItem(issue, project, commit))
						.sorted(java.util.Comparator.comparing(
								f -> severityOrder(f.severity())))
						.toList();

		List<AnalyzerStatusDto> analyzerStatuses = latest == null ? List.of()
				: analyzerStatusRepository.findByReviewId(latest.getId()).stream()
						.map(status -> new AnalyzerStatusDto(status.getReview().getId(), status.getAnalyzer(),
								status.getStatus().name(), status.getDurationMs(), status.getErrorMessage()))
						.toList();

		List<RunSummaryDto> runHistory = runs.stream()
				.map(this::toRunSummary)
				.toList();

		return new CommitDetailDto(
				commit.getId(),
				commit.getCommitSha(),
				commit.getCommitMessage(),
				commit.getAuthorName(),
				commit.getAuthorLogin(),
				commit.getAuthorEmail(),
				commit.getCommittedAt(),
				commit.getFirstSeenAt(),
				commit.getBranchName(),
				commit.getCommitUrl(),
				project == null ? null : project.getId(),
				project == null ? null : project.getName(),
				commit.getRepository().getGithubFullName(),
				commit.getRepository().getGithubHtmlUrl(),
				latest == null ? null : latest.getId(),
				commit.getLatestStatus(),
				latest == null ? null : latest.getTriggeredSource().name(),
				commit.getLatestQualityScore(),
				commit.getLatestCriticality(),
				commit.getLatestTotalIssues(),
				latest == null || latest.getSummary() == null ? null : latest.getSummary().getCriticalIssues(),
				latest == null || latest.getSummary() == null ? null : latest.getSummary().getHighIssues(),
				latest == null || latest.getSummary() == null ? null : latest.getSummary().getMediumIssues(),
				latest == null || latest.getSummary() == null ? null : latest.getSummary().getLowIssues(),
				latest == null || latest.getSummary() == null ? null : latest.getSummary().getTotalFilesScanned(),
				latest == null || latest.getSummary() == null ? null
						: latest.getSummary().getTechnicalDebtMinutes(),
				latest == null ? null : latest.getAnalysisDurationMs(),
				analyzerStatuses,
				runHistory,
				findings);
	}

	/**
	 * Manually triggers a new analysis run for a commit (managers only).
	 * The commit history itself is never modified; a new run is appended.
	 */
	@Transactional
	public RunSummaryDto reanalyze(AppUser actor, Long commitId) {
		Commit commit = commitRepository.findWithRepositoryById(commitId)
				.orElseThrow(() -> new ResourceNotFoundException("Commit not found with id: " + commitId));
		Project project = commit.getRepository() == null ? null : projectFor(commit);
		if (project == null) {
			throw new IllegalArgumentException("The repository of this commit is not linked to a project");
		}

		Review review = Review.create(
				commit.getRepository(),
				project,
				commit,
				null,
				"reanalysis-" + commit.getCommitSha() + "-" + System.currentTimeMillis(),
				commit.getCommitSha(),
				commit.getBranchName(),
				commit.getAuthorLogin(),
				Instant.now(),
				ReviewStatus.PENDING,
				AnalysisTrigger.MANUAL);
		Review saved = reviewRepository.save(review);
		analysisJobRepository.save(AnalysisJob.create(saved, AnalysisTrigger.MANUAL, 3));
		return toRunSummary(saved);
	}

	private Project projectFor(Commit commit) {
		if (commit.getRepository() == null) {
			return null;
		}
		return projectRepository.findByRepositoryId(commit.getRepository().getId()).orElse(null);
	}

	private CommitListItemDto toListItem(Commit commit, Project project) {
		return new CommitListItemDto(
				commit.getId(),
				commit.getCommitSha(),
				commit.getCommitMessage(),
				commit.getAuthorName(),
				commit.getAuthorLogin(),
				project == null ? null : project.getId(),
				project == null ? null : project.getName(),
				commit.getRepository() == null ? null : commit.getRepository().getGithubFullName(),
				commit.getBranchName(),
				commit.getCommittedAt(),
				commit.getFirstSeenAt(),
				commit.getLatestStatus(),
				commit.getLatestQualityScore(),
				commit.getLatestCriticality(),
				commit.getLatestTotalIssues(),
				commit.getCommitUrl());
	}

	private FindingListItemDto toFindingListItem(com.codeinspector.entity.Issue issue, Project project, Commit commit) {
		return new FindingListItemDto(
				issue.getId(),
				issue.getTitle(),
				issue.getSeverity().name(),
				issue.getCategory().name(),
				issue.getResolutionStatus().name(),
				issue.getFilePath(),
				issue.getLineNumber(),
				issue.getAnalyzerName(),
				issue.getRuleKey(),
				project == null ? null : project.getId(),
				project == null ? null : project.getName(),
				commit.getId(),
				commit.getCommitSha(),
				commit.getAuthorLogin(),
				issue.getRemediationMinutes(),
				issue.getReview().getTriggeredAt());
	}

	private RunSummaryDto toRunSummary(Review review) {
		return new RunSummaryDto(
				review.getId(),
				review.getStatus().name(),
				review.getTriggeredSource().name(),
				review.getPusherLogin(),
				review.getTriggeredAt(),
				review.getCompletedAt(),
				review.getSummary() == null ? null : review.getSummary().getQualityScore(),
				review.getSummary() == null ? null : review.getSummary().getTotalIssues(),
				review.getSummary() == null ? null : review.getSummary().getCriticalIssues(),
				review.getAnalysisDurationMs());
	}

	private int severityOrder(String severity) {
		return switch (severity == null ? "" : severity) {
			case "CRITICAL" -> 0;
			case "HIGH" -> 1;
			case "MEDIUM" -> 2;
			case "LOW" -> 3;
			default -> 4;
		};
	}

	private String normalizeForSearch(String value) {
		return value == null || value.isBlank() ? "" : value.trim();
	}
}
