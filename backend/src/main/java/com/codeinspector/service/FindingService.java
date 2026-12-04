package com.codeinspector.service;

import java.time.Instant;
import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.codeinspector.audit.AuditService;
import com.codeinspector.dto.FindingDetailDto;
import com.codeinspector.dto.FindingListItemDto;
import com.codeinspector.entity.AppUser;
import com.codeinspector.entity.Commit;
import com.codeinspector.entity.FindingComment;
import com.codeinspector.entity.FindingResolution;
import com.codeinspector.entity.FindingResolutionStatus;
import com.codeinspector.entity.Issue;
import com.codeinspector.entity.IssueCategory;
import com.codeinspector.entity.IssueSeverity;
import com.codeinspector.entity.Project;
import com.codeinspector.entity.Review;
import com.codeinspector.entity.ResolutionAction;
import com.codeinspector.exception.ResourceNotFoundException;
import com.codeinspector.notification.NotificationService;
import com.codeinspector.repository.AppUserRepository;
import com.codeinspector.repository.FindingCommentRepository;
import com.codeinspector.repository.FindingResolutionRepository;
import com.codeinspector.repository.IssueRepository;
import com.codeinspector.repository.ProjectRepository;

/**
 * Finding queries and the resolution workflow.
 *
 * Employees may comment on and mark findings of their own commits as fixed
 * (subject to project access). Marking a finding as fixed does not close it:
 * the next analysis run of the same file verifies it automatically. Only
 * managers dismiss findings or resolve them directly.
 */
@Service
public class FindingService {

	private final IssueRepository issueRepository;
	private final FindingCommentRepository findingCommentRepository;
	private final FindingResolutionRepository findingResolutionRepository;
	private final ProjectRepository projectRepository;
	private final ProjectAccessService projectAccessService;
	private final AppUserRepository appUserRepository;
	private final AuditService auditService;
	private final NotificationService notificationService;

	public FindingService(IssueRepository issueRepository, FindingCommentRepository findingCommentRepository,
			FindingResolutionRepository findingResolutionRepository, ProjectRepository projectRepository,
			ProjectAccessService projectAccessService, AppUserRepository appUserRepository,
			AuditService auditService, NotificationService notificationService) {
		this.issueRepository = issueRepository;
		this.findingCommentRepository = findingCommentRepository;
		this.findingResolutionRepository = findingResolutionRepository;
		this.projectRepository = projectRepository;
		this.projectAccessService = projectAccessService;
		this.appUserRepository = appUserRepository;
		this.auditService = auditService;
		this.notificationService = notificationService;
	}

	public record FindingFilters(
			Long projectId,
			IssueSeverity severity,
			IssueCategory category,
			FindingResolutionStatus resolutionStatus,
			String search
	) {
	}

	@Transactional(readOnly = true)
	public Page<FindingListItemDto> listFindings(AppUser user, FindingFilters filters, Pageable pageable) {
		Page<Issue> issues;
		if (user.isManager()) {
			issues = issueRepository.searchFindings(
					filters.projectId(), filters.severity(), filters.category(), filters.resolutionStatus(),
					normalize(filters.search()), "", pageable);
		} else {
			String identity = user.getGithubLogin() == null ? "" : user.getGithubLogin();
			issues = issueRepository.searchFindingsForEmployee(
					user.getId(), identity, user.getEmail(), filters.projectId(), filters.severity(),
					filters.category(), filters.resolutionStatus(), normalize(filters.search()), pageable);
		}
		return issues.map(this::toListItem);
	}

	@Transactional(readOnly = true)
	public FindingDetailDto getFinding(AppUser user, Long findingId) {
		Issue issue = issueRepository.findWithDetailsById(findingId)
				.orElseThrow(() -> new ResourceNotFoundException("Finding not found with id: " + findingId));
		assertFindingAccess(user, issue);
		return toDetailDto(issue);
	}

	@Transactional
	public FindingDetailDto markAsFixed(AppUser actor, Long findingId, String note, String fixCommitSha) {
		Issue issue = requireFinding(findingId);
		assertCanModify(actor, issue);
		requireOpen(issue);

		issue.setResolutionStatus(FindingResolutionStatus.MARKED_FIXED);
		issue.setFixCommitSha(fixCommitSha);
		findingResolutionRepository.save(FindingResolution.create(
				issue, ResolutionAction.MARKED_FIXED, actor, note, fixCommitSha));
		auditService.record(actor, "FINDING_MARKED_FIXED", "ISSUE", findingId,
				"fixCommit=" + fixCommitSha);
		return getFinding(actor, findingId);
	}

	@Transactional
	public FindingDetailDto resolve(AppUser actor, Long findingId, String note) {
		Issue issue = requireFinding(findingId);
		requireManager(actor, "Only managers can resolve findings directly");
		requireOpen(issue);

		completeResolution(issue, actor, FindingResolutionStatus.RESOLVED, ResolutionAction.OVERRIDE_RESOLVED, note);
		auditService.record(actor, "FINDING_RESOLVED", "ISSUE", findingId, null);
		return getFinding(actor, findingId);
	}

	@Transactional
	public FindingDetailDto dismiss(AppUser actor, Long findingId, String reason) {
		Issue issue = requireFinding(findingId);
		requireManager(actor, "Only managers can dismiss findings");
		requireOpen(issue);

		issue.setResolutionStatus(FindingResolutionStatus.DISMISSED);
		issue.setResolved(true);
		issue.setResolvedBy(actor);
		issue.setResolvedAt(Instant.now());
		issue.setDismissedReason(reason);
		findingResolutionRepository.save(FindingResolution.create(
				issue, ResolutionAction.DISMISSED, actor, reason, null));
		auditService.record(actor, "FINDING_DISMISSED", "ISSUE", findingId, "reason=" + reason);
		return getFinding(actor, findingId);
	}

	@Transactional
	public FindingDetailDto reopen(AppUser actor, Long findingId, String note) {
		Issue issue = requireFinding(findingId);
		requireManager(actor, "Only managers can reopen findings");
		if (issue.getResolutionStatus() == FindingResolutionStatus.OPEN) {
			throw new IllegalArgumentException("The finding is already open");
		}

		issue.setResolutionStatus(FindingResolutionStatus.OPEN);
		issue.setResolved(false);
		issue.setResolvedBy(null);
		issue.setResolvedAt(null);
		issue.setDismissedReason(null);
		findingResolutionRepository.save(FindingResolution.create(
				issue, ResolutionAction.REOPENED, actor, note, null));
		auditService.record(actor, "FINDING_REOPENED", "ISSUE", findingId, null);
		return getFinding(actor, findingId);
	}

	@Transactional
	public FindingDetailDto addComment(AppUser actor, Long findingId, String comment) {
		Issue issue = requireFinding(findingId);
		assertCanModify(actor, issue);
		findingCommentRepository.save(FindingComment.create(issue, actor, comment));
		auditService.record(actor, "FINDING_COMMENTED", "ISSUE", findingId, null);
		if (!actor.getId().equals(commitAuthorUserId(issue))) {
			appUserRepository.findById(commitAuthorUserId(issue)).ifPresent(author ->
					notificationService.notifyUser(author,
							com.codeinspector.entity.NotificationType.ANALYSIS_COMPLETED,
							"New comment on a finding",
							actor.getFullName() + " commented on a finding of your commit.",
							"/findings"));
		}
		return getFinding(actor, findingId);
	}

	private void completeResolution(Issue issue, AppUser actor, FindingResolutionStatus status,
			ResolutionAction action, String note) {
		issue.setResolutionStatus(status);
		issue.setResolved(status == FindingResolutionStatus.RESOLVED);
		issue.setResolvedBy(actor);
		issue.setResolvedAt(Instant.now());
		findingResolutionRepository.save(FindingResolution.create(issue, action, actor, note, null));
	}

	private Long commitAuthorUserId(Issue issue) {
		Commit commit = issue.getReview().getCommit();
		if (commit == null) {
			return null;
		}
		if (commit.getAuthorLogin() != null) {
			var author = appUserRepository.findByGithubLoginIgnoreCase(commit.getAuthorLogin());
			if (author.isPresent()) {
				return author.get().getId();
			}
		}
		if (commit.getAuthorEmail() != null) {
			return appUserRepository.findAll().stream()
					.filter(candidate -> commit.getAuthorEmail().equalsIgnoreCase(candidate.getEmail()))
					.map(AppUser::getId)
					.findFirst()
					.orElse(null);
		}
		return null;
	}

	private Issue requireFinding(Long findingId) {
		return issueRepository.findWithDetailsById(findingId)
				.orElseThrow(() -> new ResourceNotFoundException("Finding not found with id: " + findingId));
	}

	private void requireOpen(Issue issue) {
		if (issue.getResolutionStatus() != FindingResolutionStatus.OPEN
				&& issue.getResolutionStatus() != FindingResolutionStatus.MARKED_FIXED) {
			throw new IllegalArgumentException("The finding is already " + issue.getResolutionStatus());
		}
	}

	private void requireManager(AppUser user, String message) {
		if (!user.isManager()) {
			throw new org.springframework.security.access.AccessDeniedException(message);
		}
	}

	private void assertFindingAccess(AppUser user, Issue issue) {
		Review review = issue.getReview();
		Project project = review.getProject();
		if (project != null) {
			projectAccessService.assertAccess(user, project);
			return;
		}
		if (!user.isManager()) {
			throw new org.springframework.security.access.AccessDeniedException(
					"You do not have access to this finding");
		}
	}

	/**
	 * Employees may only act on findings of their own commits within
	 * accessible projects; managers may act on any finding.
	 */
	private void assertCanModify(AppUser user, Issue issue) {
		if (user.isManager()) {
			return;
		}
		assertFindingAccess(user, issue);
		Commit commit = issue.getReview().getCommit();
		boolean ownCommit = commit != null && (
				(commit.getAuthorLogin() != null
						&& (commit.getAuthorLogin().equalsIgnoreCase(user.getGithubLogin())
								|| commit.getAuthorLogin().equalsIgnoreCase(user.getEmail())))
				|| (commit.getAuthorEmail() != null
						&& commit.getAuthorEmail().equalsIgnoreCase(user.getEmail()))
				|| (commit.getAuthorName() != null
						&& commit.getAuthorName().equalsIgnoreCase(user.getFullName())));
		if (!ownCommit) {
			throw new org.springframework.security.access.AccessDeniedException(
					"Employees can only manage findings of their own commits");
		}
	}

	private FindingListItemDto toListItem(Issue issue) {
		Review review = issue.getReview();
		Commit commit = review.getCommit();
		Project project = review.getProject();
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
				commit == null ? null : commit.getId(),
				commit == null ? review.getCommitSha() : commit.getCommitSha(),
				commit == null ? review.getPusherLogin() : commit.getAuthorLogin(),
				issue.getRemediationMinutes(),
				review.getTriggeredAt());
	}

	private FindingDetailDto toDetailDto(Issue issue) {
		Review review = issue.getReview();
		Commit commit = review.getCommit();
		Project project = review.getProject();

		List<FindingDetailDto.CommentDto> comments = findingCommentRepository
				.findByIssueIdOrderByCreatedAtAsc(issue.getId()).stream()
				.map(comment -> new FindingDetailDto.CommentDto(
						comment.getId(),
						AuthService.toDto(comment.getAuthor()),
						comment.getComment(),
						comment.getCreatedAt()))
				.toList();

		List<FindingDetailDto.ResolutionHistoryDto> history = findingResolutionRepository
				.findByIssueIdOrderByCreatedAtAsc(issue.getId()).stream()
				.map(resolution -> new FindingDetailDto.ResolutionHistoryDto(
						resolution.getId(),
						resolution.getAction().name(),
						resolution.getActor() == null ? null : AuthService.toDto(resolution.getActor()),
						resolution.getNote(),
						resolution.getFixCommitSha(),
						resolution.getCreatedAt()))
				.toList();

		return new FindingDetailDto(
				issue.getId(),
				issue.getTitle(),
				issue.getSeverity().name(),
				issue.getCategory().name(),
				issue.getResolutionStatus().name(),
				issue.getConfidence(),
				issue.getRemediationMinutes(),
				issue.getFilePath(),
				issue.getLineNumber(),
				issue.getEndLineNumber(),
				issue.getAnalyzerName(),
				issue.getRuleKey(),
				issue.getDescription(),
				issue.getRecommendation(),
				issue.getCodeSnippet(),
				project == null ? null : project.getId(),
				project == null ? null : project.getName(),
				commit == null ? null : commit.getId(),
				commit == null ? review.getCommitSha() : commit.getCommitSha(),
				commit == null ? null : commit.getCommitUrl(),
				commit == null ? review.getPusherLogin() : commit.getAuthorLogin(),
				review.getTriggeredAt(),
				issue.getDismissedReason(),
				issue.getFixCommitSha(),
				issue.getResolvedBy() == null ? null : AuthService.toDto(issue.getResolvedBy()),
				issue.getResolvedAt(),
				comments,
				history);
	}

	private String normalize(String value) {
		return value == null || value.isBlank() ? "" : value.trim();
	}
}
