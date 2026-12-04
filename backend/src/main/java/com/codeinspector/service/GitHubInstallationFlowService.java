package com.codeinspector.service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Base64;
import java.net.URI;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.util.UriComponentsBuilder;

import com.codeinspector.dto.GitHubInstallationUrlDto;
import com.codeinspector.entity.AppUser;
import com.codeinspector.entity.GitHubInstallation;
import com.codeinspector.entity.GitHubInstallationState;
import com.codeinspector.entity.InstallationStatus;
import com.codeinspector.exception.GitHubConfigurationException;
import com.codeinspector.exception.ResourceNotFoundException;
import com.codeinspector.github.GitHubAppInstallationResponse;
import com.codeinspector.github.GitHubAppProperties;
import com.codeinspector.github.GitHubService;
import com.codeinspector.github.GitHubInstallationTokenService;
import com.codeinspector.repository.GitHubInstallationRepository;
import com.codeinspector.repository.GitHubInstallationStateRepository;
import com.codeinspector.repository.SyncedRepositoryRepository;
import com.codeinspector.repository.GitRepositoryRepository;

@Service
public class GitHubInstallationFlowService {

	private static final java.time.Duration STATE_LIFETIME = java.time.Duration.ofMinutes(10);
	private static final SecureRandom SECURE_RANDOM = new SecureRandom();

	private final GitHubAppProperties appProperties;
	private final GitHubService gitHubService;
	private final GitHubInstallationRepository installationRepository;
	private final GitHubInstallationStateRepository stateRepository;
	private final GitHubSyncService syncService;
	private final SyncedRepositoryRepository syncedRepositoryRepository;
	private final GitRepositoryRepository gitRepositoryRepository;
	private final GitHubInstallationTokenService installationTokenService;

	public GitHubInstallationFlowService(GitHubAppProperties appProperties, GitHubService gitHubService,
			GitHubInstallationRepository installationRepository,
			GitHubInstallationStateRepository stateRepository, GitHubSyncService syncService,
			SyncedRepositoryRepository syncedRepositoryRepository,
			GitRepositoryRepository gitRepositoryRepository,
			GitHubInstallationTokenService installationTokenService) {
		this.appProperties = appProperties;
		this.gitHubService = gitHubService;
		this.installationRepository = installationRepository;
		this.stateRepository = stateRepository;
		this.syncService = syncService;
		this.syncedRepositoryRepository = syncedRepositoryRepository;
		this.gitRepositoryRepository = gitRepositoryRepository;
		this.installationTokenService = installationTokenService;
	}

	@Transactional
	public void disconnectInstallation(AppUser manager, long installationId) {
		GitHubInstallation installation = installationRepository.findById(installationId)
				.orElseThrow(() -> new ResourceNotFoundException("GitHub installation was not found"));
		if (installation.getInitiatedBy() == null
				|| !installation.getInitiatedBy().getId().equals(manager.getId())) {
			throw new org.springframework.security.access.AccessDeniedException(
					"GitHub installation does not belong to this manager");
		}
		if (installation.getStatus() != InstallationStatus.REMOVED) {
			gitHubService.uninstallAppInstallation(installationId);
		}
		installation.setStatus(InstallationStatus.REMOVED);
		installationRepository.save(installation);
		syncedRepositoryRepository.findByInstallationIdOrderByFullNameAsc(installationId).forEach(repository -> {
			repository.setActive(false);
			syncedRepositoryRepository.save(repository);
		});
		gitRepositoryRepository.findByInstallationId(installationId).forEach(repository -> {
			repository.setActive(false);
			gitRepositoryRepository.save(repository);
		});
		installationTokenService.evict(installationId);
	}

	@Transactional
	public GitHubInstallationUrlDto createInstallationUrl(AppUser manager) {
		if (!manager.isManager()) {
			throw new org.springframework.security.access.AccessDeniedException("Only managers can install GitHub Apps");
		}
		if (!appProperties.isInstallationFlowConfigured()) {
			throw new GitHubConfigurationException(
					"GitHub App installation is not configured. Set GITHUB_APP_ID, the private key, and GITHUB_APP_SLUG or GITHUB_APP_INSTALLATION_URL.");
		}

		byte[] randomState = new byte[32];
		SECURE_RANDOM.nextBytes(randomState);
		String state = Base64.getUrlEncoder().withoutPadding().encodeToString(randomState);
		Instant now = Instant.now();
		Instant expiresAt = now.plus(STATE_LIFETIME);
		stateRepository.save(GitHubInstallationState.create(hash(state), manager, now, expiresAt));

		URI configuredUri = URI.create(appProperties.resolvedInstallationUrl());
		if (!"https".equalsIgnoreCase(configuredUri.getScheme())
				|| !"github.com".equalsIgnoreCase(configuredUri.getHost())
				|| configuredUri.getPath() == null
				|| !configuredUri.getPath().matches("/apps/[A-Za-z0-9-]+/installations/new")) {
			throw new GitHubConfigurationException(
					"GITHUB_APP_INSTALLATION_URL must be an HTTPS GitHub App installation URL.");
		}
		String url = UriComponentsBuilder.fromUriString(appProperties.resolvedInstallationUrl())
				.replaceQueryParam("state", state)
				.build()
				.encode()
				.toUriString();
		return new GitHubInstallationUrlDto(url, expiresAt);
	}

	@Transactional
	public void completeInstallation(AppUser manager, long installationId, String state, String setupAction) {
		if (!manager.isManager()) {
			throw new org.springframework.security.access.AccessDeniedException("Only managers can connect GitHub Apps");
		}
		if (setupAction == null || !(setupAction.equals("install") || setupAction.equals("update"))) {
			throw new IllegalArgumentException("GitHub returned an unsupported installation setup action");
		}
		if (state == null || state.isBlank()) {
			throw new IllegalArgumentException("GitHub installation state is missing");
		}

		GitHubInstallationState savedState = stateRepository.findByStateHashForUpdate(hash(state))
				.orElseThrow(() -> new IllegalArgumentException("GitHub installation state is invalid or already used"));
		Instant now = Instant.now();
		if (!savedState.getManager().getId().equals(manager.getId())) {
			throw new org.springframework.security.access.AccessDeniedException(
					"GitHub installation was started by a different manager");
		}
		if (savedState.getConsumedAt() != null || !savedState.getExpiresAt().isAfter(now)) {
			throw new IllegalArgumentException("GitHub installation state is expired or already used");
		}

		GitHubAppInstallationResponse verified = gitHubService.getAppInstallation(installationId);
		if (verified.id() == null || verified.id() != installationId
				|| verified.app_id() == null || !verified.app_id().equals(appProperties.appId())
				|| verified.account() == null || verified.account().id() == null
				|| verified.account().login() == null || verified.account().type() == null) {
			throw new IllegalArgumentException("GitHub installation could not be verified for this GitHub App");
		}
		Instant githubCreatedAt = parseInstant(verified.created_at());
		GitHubInstallation installation = installationRepository.findById(installationId).orElse(null);
		if (installation != null && installation.getInitiatedBy() != null
				&& !installation.getInitiatedBy().getId().equals(manager.getId())) {
			throw new org.springframework.security.access.AccessDeniedException(
					"GitHub installation is already associated with a different manager");
		}
		if ((installation == null || installation.getInitiatedBy() == null) && (githubCreatedAt == null
				|| githubCreatedAt.isBefore(savedState.getCreatedAt().minus(1, ChronoUnit.MINUTES)))) {
			throw new org.springframework.security.access.AccessDeniedException(
					"GitHub installation does not match the recently initiated setup flow");
		}

		InstallationStatus status = verified.suspended_at() == null
				? InstallationStatus.ACTIVE
				: InstallationStatus.SUSPENDED;
		if (installation == null) {
			installation = GitHubInstallation.create(installationId, verified.account().id(),
					verified.account().login(), verified.account().name(), verified.account().type(), status);
		} else {
			installation.setAccountGithubId(verified.account().id());
			installation.setAccountLogin(verified.account().login());
			installation.setAccountName(verified.account().name());
			installation.setAccountType(verified.account().type());
			installation.setStatus(status);
		}
		if (githubCreatedAt != null) {
			installation.setInstalledAt(githubCreatedAt);
		}
		installation.setInitiatedBy(manager);
		installationRepository.save(installation);
		savedState.setConsumedAt(now);

		if (status == InstallationStatus.ACTIVE) {
			syncService.synchronizeInstallation(manager.getId(), installation);
		} else {
			syncedRepositoryRepository.findByInstallationIdOrderByFullNameAsc(installationId).forEach(repository -> {
				repository.setActive(false);
				syncedRepositoryRepository.save(repository);
			});
		}
	}

	private String hash(String state) {
		try {
			byte[] digest = MessageDigest.getInstance("SHA-256")
					.digest(state.getBytes(StandardCharsets.UTF_8));
			return java.util.HexFormat.of().formatHex(digest);
		} catch (java.security.NoSuchAlgorithmException exception) {
			throw new IllegalStateException("SHA-256 is unavailable", exception);
		}
	}

	private Instant parseInstant(String value) {
		if (value == null || value.isBlank()) {
			return null;
		}
		try {
			return Instant.parse(value);
		} catch (java.time.format.DateTimeParseException exception) {
			return null;
		}
	}
}
