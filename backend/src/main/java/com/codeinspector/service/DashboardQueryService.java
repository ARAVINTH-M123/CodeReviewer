package com.codeinspector.service;

import java.util.Comparator;
import java.util.List;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.codeinspector.dto.CommitListItemDto;
import com.codeinspector.dto.DashboardActivityDto;
import com.codeinspector.dto.DashboardResponseDto;
import com.codeinspector.dto.RepositoryResponseDto;
import com.codeinspector.dto.ReviewListItemDto;
import com.codeinspector.entity.AnalysisJobStatus;
import com.codeinspector.entity.AppRole;
import com.codeinspector.entity.Project;
import com.codeinspector.entity.Review;
import com.codeinspector.repository.AnalysisJobRepository;
import com.codeinspector.repository.AppUserRepository;
import com.codeinspector.repository.CommitRepository;
import com.codeinspector.repository.GitRepositoryRepository;
import com.codeinspector.repository.IssueRepository;
import com.codeinspector.repository.ProjectRepository;
import com.codeinspector.repository.TeamRepository;

/**
 * Aggregates the manager overview. All statistics come from the database.
 */
@Service
public class DashboardQueryService {

	private final ReviewQueryService reviewQueryService;
	private final RepositoryQueryService repositoryQueryService;
	private final TeamRepository teamRepository;
	private final ProjectRepository projectRepository;
	private final CommitRepository commitRepository;
	private final IssueRepository issueRepository;
	private final GitRepositoryRepository gitRepositoryRepository;
	private final AnalysisJobRepository analysisJobRepository;
	private final AppUserRepository appUserRepository;
	private final ProjectService projectService;

	public DashboardQueryService(ReviewQueryService reviewQueryService, RepositoryQueryService repositoryQueryService,
			TeamRepository teamRepository, ProjectRepository projectRepository, CommitRepository commitRepository,
			IssueRepository issueRepository, GitRepositoryRepository gitRepositoryRepository,
			AnalysisJobRepository analysisJobRepository, AppUserRepository appUserRepository,
			ProjectService projectService) {
		this.reviewQueryService = reviewQueryService;
		this.repositoryQueryService = repositoryQueryService;
		this.teamRepository = teamRepository;
		this.projectRepository = projectRepository;
		this.commitRepository = commitRepository;
		this.issueRepository = issueRepository;
		this.gitRepositoryRepository = gitRepositoryRepository;
		this.analysisJobRepository = analysisJobRepository;
		this.appUserRepository = appUserRepository;
		this.projectService = projectService;
	}

	@Transactional(readOnly = true)
	public DashboardResponseDto getDashboard() {
		List<ReviewListItemDto> recentReviews = reviewQueryService.getRecentReviewsForDashboard();
		List<RepositoryResponseDto> connectedRepositories = repositoryQueryService.getRepositories();

		List<CommitListItemDto> recentCommits = commitRepository
				.findAll(PageRequest.of(0, 8, Sort.by(Sort.Direction.DESC, "firstSeenAt")))
				.getContent().stream()
				.map(commit -> new CommitListItemDto(
						commit.getId(),
						commit.getCommitSha(),
						commit.getCommitMessage(),
						commit.getAuthorName(),
						commit.getAuthorLogin(),
						null,
						null,
						commit.getRepository() == null ? null : commit.getRepository().getGithubFullName(),
						commit.getBranchName(),
						commit.getCommittedAt(),
						commit.getFirstSeenAt(),
						commit.getLatestStatus(),
						commit.getLatestQualityScore(),
						commit.getLatestCriticality(),
						commit.getLatestTotalIssues(),
						commit.getCommitUrl()))
				.toList();

		List<DashboardResponseDto.TeamQualityDto> teamQuality = teamRepository.findAll().stream()
				.map(team -> new DashboardResponseDto.TeamQualityDto(
						team.getId(),
						team.getName(),
						teamRepository.averageQualityScoreByTeam(team.getId()),
						teamRepository.countOpenFindingsByTeam(team.getId()),
						teamRepository.countCriticalOpenFindingsByTeam(team.getId())))
				.sorted(Comparator.comparing(DashboardResponseDto.TeamQualityDto::avgQualityScore).reversed())
				.toList();

		List<DashboardResponseDto.DashboardProjectDto> criticalProjects = projectRepository.findAll().stream()
				.filter(project -> project.getStatus() == com.codeinspector.entity.ProjectStatus.ACTIVE)
				.map(this::toDashboardProject)
				.filter(project -> project.criticalIssues() > 0)
				.sorted(Comparator.comparingLong(DashboardResponseDto.DashboardProjectDto::criticalIssues).reversed())
				.limit(5)
				.toList();

		return new DashboardResponseDto(
				recentReviews,
				reviewQueryService.getAverageQualityScore().setScale(2, java.math.RoundingMode.HALF_UP),
				repositoryQueryService.getConnectedRepositoryCount(),
				connectedRepositories,
				reviewQueryService.getPendingReviewCount(),
				recentReviews.stream().map(this::toActivityDto).toList(),
				teamRepository.count(),
				appUserRepository.countByRole(AppRole.EMPLOYEE),
				projectRepository.countByStatus(com.codeinspector.entity.ProjectStatus.ACTIVE),
				commitRepository.count(),
				countOpenCriticalFindings(),
				issueRepository.sumOpenRemediationMinutes(),
				analysisJobRepository.countByStatus(AnalysisJobStatus.QUEUED),
				analysisJobRepository.countByStatus(AnalysisJobStatus.RUNNING),
				analysisJobRepository.countByStatus(AnalysisJobStatus.FAILED)
						+ analysisJobRepository.countByStatus(AnalysisJobStatus.DEAD_LETTERED),
				recentCommits,
				teamQuality,
				criticalProjects);
	}

	private long countOpenCriticalFindings() {
		return projectRepository.findAll().stream()
				.mapToLong(project -> issueRepository.countOpenByProjectIdAndSeverity(project.getId(),
						com.codeinspector.entity.IssueSeverity.CRITICAL))
				.sum();
	}

	private DashboardResponseDto.DashboardProjectDto toDashboardProject(Project project) {
		var stats = projectService.getStats(project);
		return new DashboardResponseDto.DashboardProjectDto(
				project.getId(),
				project.getName(),
				stats.criticalFindings(),
				stats.openFindings(),
				stats.avgQualityScore());
	}

	private DashboardActivityDto toActivityDto(ReviewListItemDto review) {
		return new DashboardActivityDto(
				review.triggeredAt(),
				"Review " + review.status().toLowerCase() + " for " + review.repositoryFullName(),
				"Commit " + review.commitSha() + " on branch " + review.branchName(),
				review.status());
	}
}
