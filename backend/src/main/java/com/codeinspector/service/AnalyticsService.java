package com.codeinspector.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.codeinspector.dto.CategoryCountDto;
import com.codeinspector.dto.DebtTrendPointDto;
import com.codeinspector.dto.EmployeeContributionDto;
import com.codeinspector.dto.ProblemFileDto;
import com.codeinspector.dto.ProjectComparisonDto;
import com.codeinspector.dto.ResolvedUnresolvedDto;
import com.codeinspector.dto.SeverityCountDto;
import com.codeinspector.dto.SecurityTrendPointDto;
import com.codeinspector.dto.TeamPerformanceDto;
import com.codeinspector.dto.TrendPointDto;
import com.codeinspector.entity.AppUser;
import com.codeinspector.entity.Issue;
import com.codeinspector.entity.Project;
import com.codeinspector.entity.Review;
import com.codeinspector.entity.Team;
import com.codeinspector.repository.AppUserRepository;
import com.codeinspector.repository.CommitRepository;
import com.codeinspector.repository.FindingResolutionRepository;
import com.codeinspector.repository.IssueRepository;
import com.codeinspector.repository.ProjectRepository;
import com.codeinspector.repository.ProjectTeamRepository;
import com.codeinspector.repository.ReviewRepository;
import com.codeinspector.repository.TeamMemberRepository;
import com.codeinspector.repository.TeamRepository;

/**
 * Analytics computed from real database data: quality and debt trends, issue
 * distributions, project/team/employee comparisons, most problematic files
 * and resolution statistics. No statistics are invented.
 */
@Service
public class AnalyticsService {

	private static final int MAX_TREND_DAYS = 365;

	private final ReviewRepository reviewRepository;
	private final IssueRepository issueRepository;
	private final ProjectRepository projectRepository;
	private final ProjectTeamRepository projectTeamRepository;
	private final TeamRepository teamRepository;
	private final TeamMemberRepository teamMemberRepository;
	private final AppUserRepository appUserRepository;
	private final CommitRepository commitRepository;
	private final FindingResolutionRepository findingResolutionRepository;
	private final ProjectService projectService;

	public AnalyticsService(ReviewRepository reviewRepository, IssueRepository issueRepository,
			ProjectRepository projectRepository, ProjectTeamRepository projectTeamRepository,
			TeamRepository teamRepository, TeamMemberRepository teamMemberRepository,
			AppUserRepository appUserRepository, CommitRepository commitRepository,
			FindingResolutionRepository findingResolutionRepository, ProjectService projectService) {
		this.reviewRepository = reviewRepository;
		this.issueRepository = issueRepository;
		this.projectRepository = projectRepository;
		this.projectTeamRepository = projectTeamRepository;
		this.teamRepository = teamRepository;
		this.teamMemberRepository = teamMemberRepository;
		this.appUserRepository = appUserRepository;
		this.commitRepository = commitRepository;
		this.findingResolutionRepository = findingResolutionRepository;
		this.projectService = projectService;
	}

	@Transactional(readOnly = true)
	public List<TrendPointDto> qualityTrend(Long projectId, int days) {
		int range = Math.min(Math.max(days, 1), MAX_TREND_DAYS);
		Instant from = LocalDate.now().minusDays(range - 1).atStartOfDay(ZoneOffset.UTC).toInstant();
		Map<LocalDate, List<Review>> buckets = new LinkedHashMap<>();
		for (int i = range - 1; i >= 0; i--) {
			buckets.put(LocalDate.now().minusDays(i), new ArrayList<>());
		}

		for (Review review : reviewRepository.findCompletedSince(projectId, from)) {
			LocalDate date = review.getTriggeredAt().atZone(ZoneOffset.UTC).toLocalDate();
			List<Review> bucket = buckets.get(date);
			if (bucket != null) {
				bucket.add(review);
			}
		}

		List<TrendPointDto> points = new ArrayList<>();
		for (Map.Entry<LocalDate, List<Review>> entry : buckets.entrySet()) {
			List<Review> reviews = entry.getValue();
			BigDecimal avg = reviews.isEmpty() ? null
					: reviews.stream()
							.map(review -> review.getSummary() == null ? null : review.getSummary().getQualityScore())
							.filter(score -> score != null)
							.reduce(BigDecimal.ZERO, BigDecimal::add)
							.divide(BigDecimal.valueOf(reviews.size()), 2, RoundingMode.HALF_UP);
			long findings = reviews.stream()
					.mapToLong(review -> review.getSummary() == null ? 0 : review.getSummary().getTotalIssues())
					.sum();
			points.add(new TrendPointDto(entry.getKey(), avg, reviews.size(), findings));
		}
		return points;
	}

	@Transactional(readOnly = true)
	public List<DebtTrendPointDto> debtTrend(Long projectId, int days) {
		int range = Math.min(Math.max(days, 1), MAX_TREND_DAYS);
		Instant from = LocalDate.now().minusDays(range - 1).atStartOfDay(ZoneOffset.UTC).toInstant();
		Map<LocalDate, Long> buckets = new LinkedHashMap<>();
		for (int i = range - 1; i >= 0; i--) {
			buckets.put(LocalDate.now().minusDays(i), 0L);
		}
		for (Review review : reviewRepository.findCompletedSince(projectId, from)) {
			if (review.getSummary() == null) {
				continue;
			}
			LocalDate date = review.getTriggeredAt().atZone(ZoneOffset.UTC).toLocalDate();
			buckets.computeIfPresent(date, (key, value) -> value + review.getSummary().getTechnicalDebtMinutes());
		}
		return buckets.entrySet().stream()
				.map(entry -> new DebtTrendPointDto(entry.getKey(), entry.getValue()))
				.toList();
	}

	@Transactional(readOnly = true)
	public List<SecurityTrendPointDto> securityTrend(Long projectId, int days) {
		int range = Math.min(Math.max(days, 1), MAX_TREND_DAYS);
		Instant from = LocalDate.now().minusDays(range - 1).atStartOfDay(ZoneOffset.UTC).toInstant();
		Map<LocalDate, Long> buckets = new LinkedHashMap<>();
		for (int i = range - 1; i >= 0; i--) {
			buckets.put(LocalDate.now().minusDays(i), 0L);
		}
		for (Issue issue : issueRepository.findSecuritySince(projectId, from)) {
			LocalDate date = issue.getReview().getTriggeredAt().atZone(ZoneOffset.UTC).toLocalDate();
			buckets.computeIfPresent(date, (key, value) -> value + 1);
		}
		return buckets.entrySet().stream()
				.map(entry -> new SecurityTrendPointDto(entry.getKey(), entry.getValue()))
				.toList();
	}

	@Transactional(readOnly = true)
	public List<SeverityCountDto> issuesBySeverity(Long projectId) {
		return issueRepository.countGroupBySeverity(projectId).stream()
				.map(row -> new SeverityCountDto(String.valueOf(row[0]), (Long) row[1]))
				.sorted(Comparator.comparing(SeverityCountDto::count).reversed())
				.toList();
	}

	@Transactional(readOnly = true)
	public List<CategoryCountDto> issuesByCategory(Long projectId) {
		return issueRepository.countGroupByCategory(projectId).stream()
				.map(row -> new CategoryCountDto(String.valueOf(row[0]), (Long) row[1]))
				.sorted(Comparator.comparing(CategoryCountDto::count).reversed())
				.toList();
	}

	@Transactional(readOnly = true)
	public List<ProjectComparisonDto> projectComparison() {
		List<ProjectComparisonDto> result = new ArrayList<>();
		for (Project project : projectRepository.findAll()) {
			if (project.getRepository() == null) {
				continue;
			}
			var stats = projectService.getStats(project);
			result.add(new ProjectComparisonDto(
					project.getId(),
					project.getName(),
					stats.commitCount(),
					stats.analyzedCommits(),
					stats.avgQualityScore(),
					stats.totalFindings(),
					stats.criticalFindings(),
					stats.technicalDebtMinutes()));
		}
		return result.stream()
				.sorted(Comparator.comparing(ProjectComparisonDto::avgQualityScore).reversed())
				.toList();
	}

	@Transactional(readOnly = true)
	public List<TeamPerformanceDto> teamPerformance() {
		List<TeamPerformanceDto> result = new ArrayList<>();
		for (Team team : teamRepository.findAll()) {
			result.add(new TeamPerformanceDto(
					team.getId(),
					team.getName(),
					teamMemberRepository.countByTeamId(team.getId()),
					projectTeamRepository.findByTeamId(team.getId()).size(),
					teamRepository.countCommitsByTeam(team.getId()),
					teamRepository.averageQualityScoreByTeam(team.getId()),
					teamRepository.countOpenFindingsByTeam(team.getId()),
					teamRepository.countCriticalOpenFindingsByTeam(team.getId())));
		}
		return result;
	}

	@Transactional(readOnly = true)
	public List<EmployeeContributionDto> employeeContributions() {
		List<EmployeeContributionDto> result = new ArrayList<>();
		for (AppUser user : appUserRepository.findAll()) {
			if (user.isManager()) {
				continue;
			}
			long commitCount = countCommits(user);
			long findings = issueRepository.countFindingsByAuthor(
					user.getGithubLogin() == null ? "" : user.getGithubLogin(),
					user.getEmail(),
					user.getFullName());
			long fixed = findingResolutionRepository.countByActorIdAndActionIn(user.getId(),
					List.of(com.codeinspector.entity.ResolutionAction.MARKED_FIXED,
							com.codeinspector.entity.ResolutionAction.VERIFIED,
							com.codeinspector.entity.ResolutionAction.AUTO_VERIFIED));
			result.add(new EmployeeContributionDto(user.getId(), user.getFullName(), user.getGithubLogin(),
					commitCount, findings, fixed));
		}
		return result.stream()
				.sorted(Comparator.comparingLong(EmployeeContributionDto::commitCount).reversed())
				.toList();
	}

	@Transactional(readOnly = true)
	public List<ProblemFileDto> mostProblematicFiles(Long projectId, int limit) {
		return issueRepository.findMostProblematicFiles(projectId,
						PageRequest.of(0, Math.min(Math.max(limit, 1), 50))).stream()
				.map(row -> new ProblemFileDto(
						(String) row[0],
						((Number) row[1]).longValue(),
						((Number) row[2]).longValue(),
						((Number) row[3]).longValue()))
				.sorted(Comparator.comparingLong(ProblemFileDto::total).reversed())
				.toList();
	}

	@Transactional(readOnly = true)
	public ResolvedUnresolvedDto resolvedVsUnresolved(Long projectId) {
		long open = issueRepository.countByProjectIdAndResolutionStatus(projectId,
				com.codeinspector.entity.FindingResolutionStatus.OPEN);
		long markedFixed = issueRepository.countByProjectIdAndResolutionStatus(projectId,
				com.codeinspector.entity.FindingResolutionStatus.MARKED_FIXED);
		long resolved = issueRepository.countByProjectIdAndResolutionStatus(projectId,
				com.codeinspector.entity.FindingResolutionStatus.RESOLVED);
		long dismissed = issueRepository.countByProjectIdAndResolutionStatus(projectId,
				com.codeinspector.entity.FindingResolutionStatus.DISMISSED);
		return new ResolvedUnresolvedDto(open, markedFixed, resolved, dismissed,
				open + markedFixed + resolved + dismissed);
	}

	private long countCommits(AppUser user) {
		return commitRepository.countByAuthorIdentity(
				user.getGithubLogin() == null ? "" : user.getGithubLogin(),
				user.getEmail(),
				user.getFullName());
	}
}
