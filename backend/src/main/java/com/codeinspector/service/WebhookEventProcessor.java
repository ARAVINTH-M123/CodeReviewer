package com.codeinspector.service;

import java.time.Instant;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import com.codeinspector.entity.AnalysisTrigger;
import com.codeinspector.entity.Commit;
import com.codeinspector.entity.GitRepository;
import com.codeinspector.entity.GitHubInstallation;
import com.codeinspector.entity.InstallationStatus;
import com.codeinspector.entity.NotificationType;
import com.codeinspector.entity.Project;
import com.codeinspector.entity.ProjectStatus;
import com.codeinspector.entity.PullRequest;
import com.codeinspector.entity.Review;
import com.codeinspector.entity.ReviewStatus;
import com.codeinspector.entity.WebhookEvent;
import com.codeinspector.entity.WebhookEventStatus;
import com.codeinspector.exception.WebhookPayloadException;
import com.codeinspector.notification.NotificationService;
import com.codeinspector.queue.AnalysisJobQueue;
import com.codeinspector.repository.CommitRepository;
import com.codeinspector.repository.GitHubInstallationRepository;
import com.codeinspector.repository.GitRepositoryRepository;
import com.codeinspector.repository.ProjectRepository;
import com.codeinspector.repository.PullRequestRepository;
import com.codeinspector.repository.ReviewRepository;
import com.codeinspector.repository.SyncedRepositoryRepository;
import tools.jackson.databind.JsonNode;

/**
 * Processes one verified GitHub webhook event inside a single short
 * transaction. Push events and pull request events are distinct workflows:
 * both store a commit and queue an asynchronous analysis job, recorded with
 * their own trigger source. Events for repositories that are not linked to
 * an active project are ignored and reported to the managers instead of
 * silently creating projects.
 */
@Service
public class WebhookEventProcessor {

	private static final Logger logger = LoggerFactory.getLogger(WebhookEventProcessor.class);

	private final GitRepositoryRepository gitRepositoryRepository;
	private final ProjectRepository projectRepository;
	private final PullRequestRepository pullRequestRepository;
	private final CommitRepository commitRepository;
	private final ReviewRepository reviewRepository;
	private final AnalysisJobService analysisJobService;
	private final AnalysisJobQueue analysisJobQueue;
	private final NotificationService notificationService;
	private final GitHubInstallationRepository installationRepository;
	private final SyncedRepositoryRepository syncedRepositoryRepository;
	private final GitHubSyncService gitHubSyncService;

	public WebhookEventProcessor(
			GitRepositoryRepository gitRepositoryRepository,
			ProjectRepository projectRepository,
			PullRequestRepository pullRequestRepository,
			CommitRepository commitRepository,
			ReviewRepository reviewRepository,
			AnalysisJobService analysisJobService,
			AnalysisJobQueue analysisJobQueue,
			NotificationService notificationService,
			GitHubInstallationRepository installationRepository,
			SyncedRepositoryRepository syncedRepositoryRepository,
			GitHubSyncService gitHubSyncService
	) {
		this.gitRepositoryRepository = gitRepositoryRepository;
		this.projectRepository = projectRepository;
		this.pullRequestRepository = pullRequestRepository;
		this.commitRepository = commitRepository;
		this.reviewRepository = reviewRepository;
		this.analysisJobService = analysisJobService;
		this.analysisJobQueue = analysisJobQueue;
		this.notificationService = notificationService;
		this.installationRepository = installationRepository;
		this.syncedRepositoryRepository = syncedRepositoryRepository;
		this.gitHubSyncService = gitHubSyncService;
	}

	@Transactional
	public WebhookEventStatus process(WebhookEvent event, JsonNode root, String eventType) {
		String repositoryFullName = root.path("repository").path("full_name").asText(null);
		return switch (eventType) {
			case "ping" -> WebhookEventStatus.PROCESSED;
			case "push" -> handlePush(event, root, repositoryFullName);
			case "pull_request" -> handlePullRequest(event, root, repositoryFullName);
			case "pull_request_review", "pull_request_review_comment" -> WebhookEventStatus.PROCESSED;
			case "installation" -> handleInstallation(root);
			case "installation_repositories" -> handleInstallationRepositories(root);
			default -> {
				logger.info("Ignoring unsupported GitHub event type {}", eventType);
				yield WebhookEventStatus.IGNORED_UNSUPPORTED_EVENT;
			}
		};
	}

	private WebhookEventStatus handlePush(WebhookEvent event, JsonNode root, String repositoryFullName) {
		JsonNode headCommit = root.path("head_commit");
		if (root.path("deleted").asBoolean(false) || headCommit.isMissingNode() || !headCommit.hasNonNull("id")) {
			logger.info("Push event for {} did not contain a head commit; nothing to analyze", repositoryFullName);
			return WebhookEventStatus.IGNORED_NO_COMMIT;
		}

		Long installationId = installationId(root);
		ProjectContext context = resolveProject(repositoryFullName, installationId);
		if (context == null) {
			notifyUnmappedRepository(repositoryFullName);
			return WebhookEventStatus.IGNORED_UNMAPPED;
		}
		if (!context.project().isAutoAnalysis()) {
			return WebhookEventStatus.IGNORED_DISABLED;
		}

		String ref = root.path("ref").asText("");
		String branchName = ref.startsWith("refs/heads/") ? ref.substring("refs/heads/".length()) : ref;
		String commitSha = headCommit.path("id").asText();
		String pusherLogin = root.path("pusher").path("name").asText(context.repository().getGithubOwner());
		String message = headCommit.path("message").asText(null);
		String commitUrl = headCommit.path("url").asText(null);
		Instant timestamp = parseTimestamp(headCommit.path("timestamp").asText(null));

		Commit commit = upsertCommit(context.repository(), commitSha, branchName, message, pusherLogin,
				headCommit.path("author").path("name").asText(null),
				headCommit.path("author").path("email").asText(null),
				commitUrl, timestamp);

		createAnalysisRun(context, commit, null, event.getDeliveryId(), commitSha, branchName, pusherLogin,
				AnalysisTrigger.WEBHOOK);
		return WebhookEventStatus.PROCESSED;
	}

	private WebhookEventStatus handlePullRequest(WebhookEvent event, JsonNode root, String repositoryFullName) {
		String action = root.path("action").asText("");
		JsonNode pullRequestNode = root.path("pull_request");
		if (pullRequestNode.isMissingNode() || !pullRequestNode.hasNonNull("number")) {
			throw new WebhookPayloadException("Pull request payload is missing the pull_request object");
		}

		Long installationId = installationId(root);
		ProjectContext context = resolveProject(repositoryFullName, installationId);
		if (context == null) {
			notifyUnmappedRepository(repositoryFullName);
			return WebhookEventStatus.IGNORED_UNMAPPED;
		}

		PullRequest pullRequest = upsertPullRequest(context.repository(), pullRequestNode);

		boolean analyze = switch (action) {
			case "opened", "synchronize", "reopened", "ready_for_review" -> true;
			default -> false;
		};
		if (!analyze || !context.project().isAutoAnalysis()) {
			return WebhookEventStatus.PROCESSED;
		}

		String headSha = pullRequestNode.path("head").path("sha").asText(null);
		String headBranch = pullRequestNode.path("head").path("ref").asText("");
		String authorLogin = pullRequestNode.path("user").path("login").asText(null);
		String title = pullRequestNode.path("title").asText(null);

		Commit commit = upsertCommit(context.repository(), headSha, headBranch, title, authorLogin, null, null,
				pullRequestNode.path("html_url").asText(null), null);

		createAnalysisRun(context, commit, pullRequest, event.getDeliveryId(), headSha, headBranch,
				authorLogin == null ? "unknown" : authorLogin, AnalysisTrigger.PULL_REQUEST);
		return WebhookEventStatus.PROCESSED;
	}

	private WebhookEventStatus handleInstallation(JsonNode root) {
		JsonNode installation = root.path("installation");
		if (!installation.hasNonNull("id")) {
			throw new WebhookPayloadException("Installation payload is missing the installation id");
		}
		String action = root.path("action").asText("");
		long installationId = installation.path("id").asLong();
		JsonNode account = installation.path("account");
		String accountLogin = account.path("login").asText("unknown");
		String accountName = account.path("name").asText(null);
		Long accountId = account.hasNonNull("id") ? account.path("id").asLong() : null;
		String accountType = account.path("type").asText(null);
		GitHubInstallation saved = installationRepository.findById(installationId).orElseGet(
				() -> GitHubInstallation.create(installationId, accountId, accountLogin, accountName,
						accountType, InstallationStatus.PENDING));
		saved.setAccountGithubId(accountId);
		saved.setAccountLogin(accountLogin);
		saved.setAccountName(accountName);
		saved.setAccountType(accountType);

		if ("deleted".equals(action)) {
			saved.setStatus(InstallationStatus.REMOVED);
			installationRepository.save(saved);
			deactivateInstallationRepositories(installationId);
			if (saved.getInitiatedBy() != null) {
				notificationService.notifyUser(saved.getInitiatedBy(),
					NotificationType.GITHUB_APP_INSTALLED,
					"GitHub App removed",
					"The GitHub App was uninstalled from account '" + accountLogin
							+ "'. Linked repositories were deactivated.",
					"/settings");
			}
			return WebhookEventStatus.PROCESSED;
		}

		if ("suspend".equals(action) || installation.hasNonNull("suspended_at")) {
			saved.setStatus(InstallationStatus.SUSPENDED);
			deactivateInstallationRepositories(installationId);
		} else if ("unsuspend".equals(action)) {
			saved.setStatus(saved.getInitiatedBy() == null
					? InstallationStatus.PENDING : InstallationStatus.ACTIVE);
		} else if (saved.getInitiatedBy() == null) {
			saved.setStatus(InstallationStatus.PENDING);
		}
		installationRepository.save(saved);
		if (saved.getStatus() == InstallationStatus.ACTIVE && saved.getInitiatedBy() != null) {
			gitHubSyncService.synchronizeInstallation(saved.getInitiatedBy().getId(), saved);
		}
		if (saved.getInitiatedBy() != null) {
			notificationService.notifyUser(saved.getInitiatedBy(),
				NotificationType.GITHUB_APP_INSTALLED,
				"GitHub App installation updated",
				"The GitHub App installation on account '" + accountLogin + "' was " + action
						+ ". Synchronize repositories from the settings page.",
				"/settings");
		}
		return WebhookEventStatus.PROCESSED;
	}

	private WebhookEventStatus handleInstallationRepositories(JsonNode root) {
		JsonNode installation = root.path("installation");
		if (!installation.hasNonNull("id")) {
			throw new WebhookPayloadException("Installation payload is missing the installation id");
		}
		String action = root.path("action").asText("");
		String accountLogin = installation.path("account").path("login").asText("unknown");
		long installationId = installation.path("id").asLong();
		GitHubInstallation savedInstallation = installationRepository.findById(installationId).orElse(null);
		if (savedInstallation != null && savedInstallation.getStatus() == InstallationStatus.ACTIVE
				&& savedInstallation.getInitiatedBy() != null) {
			gitHubSyncService.synchronizeInstallation(savedInstallation.getInitiatedBy().getId(), savedInstallation);
		}

		if (savedInstallation != null && savedInstallation.getInitiatedBy() != null) {
			notificationService.notifyUser(
					savedInstallation.getInitiatedBy(),
					NotificationType.GITHUB_APP_INSTALLED,
					"GitHub App repository access changed",
					"Repositories were " + action + " for the GitHub App installation on account '" + accountLogin
							+ "'. Repository access has been refreshed.",
					"/settings");
		}
		return WebhookEventStatus.PROCESSED;
	}

	private void deactivateInstallationRepositories(long installationId) {
		syncedRepositoryRepository.findByInstallationIdOrderByFullNameAsc(installationId).forEach(repository -> {
			repository.setActive(false);
			syncedRepositoryRepository.save(repository);
		});
		gitRepositoryRepository.findByInstallationId(installationId).forEach(repository -> {
			repository.setActive(false);
			gitRepositoryRepository.save(repository);
		});
	}

	private record ProjectContext(GitRepository repository, Project project) {
	}

	private ProjectContext resolveProject(String repositoryFullName, Long installationId) {
		if (repositoryFullName == null || repositoryFullName.isBlank()) {
			return null;
		}
		return gitRepositoryRepository.findByGithubFullName(repositoryFullName)
				.filter(GitRepository::isActive)
				.filter(repository -> installationId == null
						? repository.getInstallation() == null
								|| repository.getInstallation().getStatus() == InstallationStatus.ACTIVE
						: repository.getInstallation() != null
								&& repository.getInstallation().getId().equals(installationId)
								&& repository.getInstallation().getStatus() == InstallationStatus.ACTIVE)
				.map(repository -> {
					Project project = projectRepository.findByRepositoryId(repository.getId()).orElse(null);
					return project != null && project.getStatus() == ProjectStatus.ACTIVE
							? new ProjectContext(repository, project)
							: null;
				})
				.orElse(null);
	}

	private Long installationId(JsonNode root) {
		JsonNode id = root.path("installation").path("id");
		return id.isNumber() ? id.asLong() : null;
	}

	private Commit upsertCommit(GitRepository repository, String commitSha, String branchName, String message,
			String authorLogin, String authorName, String authorEmail, String commitUrl, Instant committedAt) {
		if (commitSha == null || commitSha.isBlank()) {
			throw new WebhookPayloadException("Commit payload is missing the commit id");
		}
		Commit commit = commitRepository.findByRepositoryIdAndCommitSha(repository.getId(), commitSha)
				.orElseGet(() -> Commit.create(repository, commitSha, branchName));
		if (message != null && !message.isBlank()) {
			commit.setCommitMessage(message);
		}
		if (branchName != null && !branchName.isBlank()) {
			commit.setBranchName(branchName);
		}
		if (authorLogin != null && !authorLogin.isBlank()) {
			commit.setAuthorLogin(authorLogin);
		}
		if (authorName != null && !authorName.isBlank()) {
			commit.setAuthorName(authorName);
		}
		if (authorEmail != null && !authorEmail.isBlank()) {
			commit.setAuthorEmail(authorEmail);
		}
		if (commitUrl != null && !commitUrl.isBlank()) {
			commit.setCommitUrl(commitUrl);
		}
		if (committedAt != null) {
			commit.setCommittedAt(committedAt);
		}
		return commitRepository.save(commit);
	}

	private PullRequest upsertPullRequest(GitRepository repository, JsonNode node) {
		int number = node.path("number").asInt();
		PullRequest pullRequest = pullRequestRepository
				.findByRepositoryIdAndPrNumber(repository.getId(), number)
				.orElseGet(() -> {
					PullRequest created = PullRequest.create(repository, number,
							node.path("title").asText("Pull request " + number),
							node.path("state").asText("open"));
					created.setOpenedAt(Instant.now());
					return created;
				});
		pullRequest.setTitle(node.path("title").asText(pullRequest.getTitle()));
		pullRequest.setState(node.path("state").asText(pullRequest.getState()));
		pullRequest.setHeadSha(node.path("head").path("sha").asText(pullRequest.getHeadSha()));
		pullRequest.setHeadBranch(node.path("head").path("ref").asText(pullRequest.getHeadBranch()));
		pullRequest.setBaseBranch(node.path("base").path("ref").asText(pullRequest.getBaseBranch()));
		pullRequest.setAuthorLogin(node.path("user").path("login").asText(pullRequest.getAuthorLogin()));
		pullRequest.setPrUrl(node.path("html_url").asText(pullRequest.getPrUrl()));
		pullRequest.setUpdatedAt(Instant.now());
		return pullRequestRepository.save(pullRequest);
	}

	/**
	 * Creates the analysis-run and job records and registers the queue
	 * publish for execution only after the current transaction commits.
	 */
	private void createAnalysisRun(ProjectContext context, Commit commit, PullRequest pullRequest,
			String deliveryId, String commitSha, String branchName, String pusherLogin, AnalysisTrigger trigger) {
		Review review = Review.create(
				context.repository(),
				context.project(),
				commit,
				pullRequest,
				deliveryId,
				commitSha,
				branchName,
				pusherLogin,
				Instant.now(),
				ReviewStatus.PENDING,
				trigger);
		Review savedReview = reviewRepository.save(review);
		var job = analysisJobService.createJob(savedReview, trigger);

		TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
			@Override
			public void afterCommit() {
				analysisJobQueue.enqueue(job.getId());
			}
		});
	}

	private void notifyUnmappedRepository(String repositoryFullName) {
		logger.warn("GitHub event for repository {} which is not linked to any project", repositoryFullName);
		notificationService.notifyManagers(
				NotificationType.UNMAPPED_REPOSITORY,
				"Event from unlinked repository",
				"GitHub sent an event for repository '" + repositoryFullName
						+ "' which is not linked to any project. Link it to a project or adjust the GitHub App "
						+ "repository access.",
				"/settings");
	}

	private Instant parseTimestamp(String value) {
		if (value == null || value.isBlank()) {
			return null;
		}
		try {
			return Instant.parse(value);
		} catch (Exception exception) {
			return null;
		}
	}
}
