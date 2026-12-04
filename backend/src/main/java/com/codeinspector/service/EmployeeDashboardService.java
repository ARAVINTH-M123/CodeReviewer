package com.codeinspector.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.codeinspector.dto.CommitListItemDto;
import com.codeinspector.dto.EmployeeDashboardDto;
import com.codeinspector.dto.FindingListItemDto;
import com.codeinspector.entity.AppUser;
import com.codeinspector.entity.FindingResolutionStatus;
import com.codeinspector.entity.IssueSeverity;
import com.codeinspector.entity.Project;
import com.codeinspector.entity.ProjectStatus;
import com.codeinspector.notification.NotificationService;
import com.codeinspector.repository.CommitRepository;
import com.codeinspector.repository.ProjectRepository;

/**
 * The employee overview: only data of the employee's own commits within the
 * projects their teams are assigned to.
 */
@Service
public class EmployeeDashboardService {

	private final CommitQueryService commitQueryService;
	private final FindingService findingService;
	private final CommitRepository commitRepository;
	private final ProjectRepository projectRepository;
	private final ProjectAccessService projectAccessService;
	private final NotificationService notificationService;

	public EmployeeDashboardService(CommitQueryService commitQueryService, FindingService findingService,
			CommitRepository commitRepository, ProjectRepository projectRepository,
			ProjectAccessService projectAccessService, NotificationService notificationService) {
		this.commitQueryService = commitQueryService;
		this.findingService = findingService;
		this.commitRepository = commitRepository;
		this.projectRepository = projectRepository;
		this.projectAccessService = projectAccessService;
		this.notificationService = notificationService;
	}

	@Transactional(readOnly = true)
	public EmployeeDashboardDto getOverview(AppUser user) {
		Pageable top5 = PageRequest.of(0, 5);
		Pageable top6 = PageRequest.of(0, 6);

		List<CommitListItemDto> recentCommits = commitQueryService
				.listMyCommits(user, null, null, top5).getContent();
		List<FindingListItemDto> recentFindings = findingService
				.listFindings(user, new FindingService.FindingFilters(null, null, null, null, null), top6)
				.getContent();
		List<FindingListItemDto> attention = findingService
				.listFindings(user, new FindingService.FindingFilters(null, IssueSeverity.CRITICAL, null,
						FindingResolutionStatus.OPEN, null), top6)
				.getContent();

		String login = user.getGithubLogin() == null ? "" : user.getGithubLogin();
		return new EmployeeDashboardDto(
				assignedProjectCount(user),
				commitRepository.countByAuthorIdentity(login, user.getEmail(), user.getFullName()),
				commitRepository.countAnalyzedByAuthor(login, user.getEmail(), user.getFullName()),
				findingCount(user, FindingResolutionStatus.OPEN)
						+ findingCount(user, FindingResolutionStatus.MARKED_FIXED),
				criticalCount(user),
				findingCount(user, FindingResolutionStatus.RESOLVED),
				commitRepository.averageQualityScoreByAuthor(login, user.getEmail(), user.getFullName())
						.setScale(2, RoundingMode.HALF_UP),
				recentCommits,
				recentFindings,
				attention,
				notificationService.unreadCount(user.getId()));
	}

	private long assignedProjectCount(AppUser user) {
		return projectAccessService.accessibleProjectIds(user).stream()
				.map(projectRepository::findById)
				.filter(java.util.Optional::isPresent)
				.map(java.util.Optional::get)
				.filter(project -> project.getStatus() == ProjectStatus.ACTIVE)
				.count();
	}

	private long findingCount(AppUser user, FindingResolutionStatus status) {
		return findingService
				.listFindings(user, new FindingService.FindingFilters(null, null, null, status, null),
						PageRequest.of(0, 1))
				.getTotalElements();
	}

	private long criticalCount(AppUser user) {
		return findingService
				.listFindings(user,
						new FindingService.FindingFilters(null, IssueSeverity.CRITICAL, null, null, null),
						PageRequest.of(0, 1))
				.getTotalElements();
	}
}
