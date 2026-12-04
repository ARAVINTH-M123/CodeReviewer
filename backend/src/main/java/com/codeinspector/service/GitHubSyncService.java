package com.codeinspector.service;

import java.time.Instant;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.codeinspector.dto.GitHubStatusDto;
import com.codeinspector.dto.InstallationDto;
import com.codeinspector.dto.SyncedRepositoryDto;
import com.codeinspector.entity.GitHubInstallation;
import com.codeinspector.entity.InstallationStatus;
import com.codeinspector.entity.Project;
import com.codeinspector.entity.SyncedRepository;
import com.codeinspector.exception.GitHubConfigurationException;
import com.codeinspector.github.GitHubAppJwtService;
import com.codeinspector.github.GitHubAppProperties;
import com.codeinspector.github.GitHubRepositoryResponse;
import com.codeinspector.github.GitHubService;
import com.codeinspector.repository.GitHubInstallationRepository;
import com.codeinspector.repository.GitRepositoryRepository;
import com.codeinspector.repository.ProjectRepository;
import com.codeinspector.repository.SyncedRepositoryRepository;

@Service
public class GitHubSyncService {

	private static final Logger logger = LoggerFactory.getLogger(GitHubSyncService.class);
	private static final java.time.Duration SYNC_TTL = java.time.Duration.ofMinutes(5);

	private final GitHubService gitHubService;
	private final GitHubAppJwtService appJwtService;
	private final GitHubAppProperties appProperties;
	private final GitHubInstallationRepository installationRepository;
	private final SyncedRepositoryRepository syncedRepositoryRepository;
	private final GitRepositoryRepository gitRepositoryRepository;
	private final ProjectRepository projectRepository;

	public GitHubSyncService(GitHubService gitHubService, GitHubAppJwtService appJwtService,
			GitHubAppProperties appProperties, GitHubInstallationRepository installationRepository,
			SyncedRepositoryRepository syncedRepositoryRepository, GitRepositoryRepository gitRepositoryRepository,
			ProjectRepository projectRepository) {
		this.gitHubService = gitHubService;
		this.appJwtService = appJwtService;
		this.appProperties = appProperties;
		this.installationRepository = installationRepository;
		this.syncedRepositoryRepository = syncedRepositoryRepository;
		this.gitRepositoryRepository = gitRepositoryRepository;
		this.projectRepository = projectRepository;
	}

	@Transactional
	public int synchronizeForManager(Long managerId) {
		if (!appJwtService.isConfigured()) {
			throw new GitHubConfigurationException(
					"GitHub App is not configured; repository synchronization is unavailable");
		}
		List<GitHubInstallation> installations = installationRepository
				.findByInitiatedByIdAndStatusInOrderByIdAsc(managerId, List.of(InstallationStatus.ACTIVE));
		int repositoryCount = 0;
		for (GitHubInstallation installation : installations) {
			repositoryCount += synchronizeInstallation(managerId, installation);
		}
		logger.info("Manager {} synchronized {} installation(s) and {} repositories",
				managerId, installations.size(), repositoryCount);
		return repositoryCount;
	}

	@Transactional
	public int synchronizeInstallation(Long managerId, GitHubInstallation installation) {
		if (installation.getInitiatedBy() == null
				|| !installation.getInitiatedBy().getId().equals(managerId)) {
			throw new AccessDeniedException("GitHub installation does not belong to this manager");
		}
		if (installation.getStatus() != InstallationStatus.ACTIVE) {
			throw new IllegalArgumentException("Only active GitHub installations can be synchronized");
		}

		List<GitHubRepositoryResponse> repositories =
				gitHubService.listInstallationRepositories(installation.getId());
		Set<Long> seenIds = new HashSet<>();
		Set<String> seenNames = new HashSet<>();
		for (GitHubRepositoryResponse repository : repositories) {
			upsertSyncedRepository(installation, repository);
			if (repository.id() != null) {
				seenIds.add(repository.id());
			}
			if (repository.full_name() != null) {
				seenNames.add(normalizeName(repository.full_name()));
			}
		}

		for (SyncedRepository existing : syncedRepositoryRepository
				.findByInstallationIdOrderByFullNameAsc(installation.getId())) {
			boolean present = existing.getGithubId() == null
					? seenNames.contains(normalizeName(existing.getFullName()))
					: seenIds.contains(existing.getGithubId());
			if (!present) {
				existing.setActive(false);
				syncedRepositoryRepository.save(existing);
				gitRepositoryRepository.findByGithubFullName(existing.getFullName())
						.filter(repository -> repository.getInstallation() != null
								&& repository.getInstallation().getId().equals(installation.getId()))
						.ifPresent(repository -> {
							repository.setActive(false);
							gitRepositoryRepository.save(repository);
						});
			}
		}

		installation.setLastSyncedAt(Instant.now());
		installationRepository.save(installation);
		return repositories.size();
	}

	private void upsertSyncedRepository(GitHubInstallation installation, GitHubRepositoryResponse repository) {
		String fullName = repository.full_name() == null
				? (repository.owner() == null ? repository.name()
						: repository.owner().login() + "/" + repository.name())
				: repository.full_name();
		SyncedRepository synced = repository.id() == null
				? syncedRepositoryRepository.findByInstallationIdAndFullNameIgnoreCase(installation.getId(), fullName)
						.orElseGet(() -> createSyncedRepository(installation, repository, fullName))
				: syncedRepositoryRepository.findByInstallationIdAndGithubId(installation.getId(), repository.id())
						.orElseGet(() -> createSyncedRepository(installation, repository, fullName));

		synced.setInstallation(installation);
		synced.setGithubId(repository.id());
		synced.setFullName(fullName);
		synced.setOwner(repository.owner() == null ? "" : repository.owner().login());
		synced.setName(repository.name() == null ? fullName : repository.name());
		synced.setPrivateRepository(repository.isPrivateRepository());
		synced.setDefaultBranch(repository.default_branch());
		synced.setHtmlUrl(repository.html_url() == null ? "https://github.com/" + fullName : repository.html_url());
		synced.setCloneUrl(repository.clone_url() == null
				? "https://github.com/" + fullName + ".git" : repository.clone_url());
		synced.setLanguage(repository.language());
		synced.setActive(true);
		synced.setSyncedAt(Instant.now());
		syncedRepositoryRepository.save(synced);

		gitRepositoryRepository.findByGithubFullName(fullName).ifPresent(existing -> {
			if (existing.getInstallation() == null
					|| existing.getInstallation().getId().equals(installation.getId())) {
				existing.setInstallation(installation);
				existing.setActive(true);
				existing.setGithubOwner(synced.getOwner());
				existing.setGithubRepositoryName(synced.getName());
				existing.setGithubHtmlUrl(synced.getHtmlUrl());
				existing.setGithubCloneUrl(synced.getCloneUrl());
				existing.setDefaultBranch(synced.getDefaultBranch() == null ? "main" : synced.getDefaultBranch());
				existing.setPrivateRepository(synced.isPrivateRepository());
				gitRepositoryRepository.save(existing);
			}
		});
	}

	private SyncedRepository createSyncedRepository(GitHubInstallation installation,
			GitHubRepositoryResponse repository, String fullName) {
		return SyncedRepository.create(
				installation,
				repository.id(),
				fullName,
				repository.owner() == null ? "" : repository.owner().login(),
				repository.name() == null ? fullName : repository.name(),
				repository.isPrivateRepository(),
				repository.default_branch(),
				repository.html_url() == null ? "https://github.com/" + fullName : repository.html_url(),
				repository.clone_url() == null ? "https://github.com/" + fullName + ".git" : repository.clone_url());
	}

	@Transactional
	public List<SyncedRepositoryDto> listRepositoriesForSelection(Long managerId, boolean forceSync) {
		if (forceSync || isCacheStale(managerId)) {
			synchronizeForManager(managerId);
		}
		return syncedRepositoryRepository.findByInstallationInitiatedByIdAndActiveTrueOrderByFullNameAsc(managerId)
				.stream()
				.map(repository -> toDto(repository, managerId))
				.toList();
	}

	@Transactional(readOnly = true)
	public GitHubStatusDto getStatus(Long managerId) {
		List<GitHubInstallation> installations = installationRepository.findByInitiatedByIdAndStatusInOrderByIdAsc(
				managerId, List.of(InstallationStatus.ACTIVE, InstallationStatus.PENDING, InstallationStatus.SUSPENDED));
		List<InstallationDto> installationDtos = installations.stream()
				.map(installation -> new InstallationDto(
						installation.getId(),
						installation.getAccountGithubId(),
						installation.getAccountLogin(),
						installation.getAccountName(),
						installation.getAccountType(),
						installation.getStatus().name(),
						installation.getInstalledAt(),
						installation.getLastSyncedAt(),
						syncedRepositoryRepository.findByInstallationIdAndActiveTrue(installation.getId()).size()))
				.toList();
		long repositoryCount = installationDtos.stream().mapToLong(InstallationDto::repositoryCount).sum();
		String appConfigurationUrl = installations.stream()
				.findFirst()
				.map(installation -> "https://github.com/settings/installations/" + installation.getId())
				.orElse(null);

		return new GitHubStatusDto(
				gitHubService.authMode(),
				appJwtService.isConfigured(),
				appProperties.isInstallationFlowConfigured(),
				installationDtos.size(),
				repositoryCount,
				appConfigurationUrl,
				installationDtos);
	}

	@Transactional(readOnly = true)
	public Project linkedProject(SyncedRepository syncedRepository) {
		return gitRepositoryRepository.findByGithubFullName(syncedRepository.getFullName())
				.flatMap(repository -> projectRepository.findByRepositoryId(repository.getId()))
				.orElse(null);
	}

	private boolean isCacheStale(Long managerId) {
		return installationRepository
				.findByInitiatedByIdAndStatusInOrderByIdAsc(managerId, List.of(InstallationStatus.ACTIVE))
				.stream()
				.anyMatch(installation -> installation.getLastSyncedAt() == null
						|| installation.getLastSyncedAt().isBefore(Instant.now().minus(SYNC_TTL)));
	}

	private SyncedRepositoryDto toDto(SyncedRepository repository, Long managerId) {
		Project linked = linkedProject(repository);
		if (linked != null && (linked.getCreatedBy() == null
				|| !linked.getCreatedBy().getId().equals(managerId))) {
			linked = null;
		}
		return new SyncedRepositoryDto(
				repository.getId(),
				repository.getInstallation() == null ? null : repository.getInstallation().getId(),
				repository.getFullName(),
				repository.getOwner(),
				repository.getName(),
				repository.isPrivateRepository(),
				repository.getDefaultBranch(),
				repository.getHtmlUrl(),
				repository.getLanguage(),
				repository.isActive(),
				linked == null ? null : linked.getId(),
				linked == null ? null : linked.getName(),
				repository.getSyncedAt());
	}

	private String normalizeName(String name) {
		return name.toLowerCase(java.util.Locale.ROOT);
	}
}
