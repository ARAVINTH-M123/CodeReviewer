package com.codeinspector.github;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.core.ParameterizedTypeReference;

import com.codeinspector.dto.SourceFile;

@Service
public class RestClientGitHubService implements GitHubService {

	private static final Logger logger = LoggerFactory.getLogger(RestClientGitHubService.class);

	/**
	 * File extensions analysed as source code by the language analyzers.
	 */
	private static final Set<String> SUPPORTED_EXTENSIONS = Set.of(
			".java",
			".kt",
			".groovy",
			".js",
			".mjs",
			".cjs",
			".ts",
			".tsx",
			".jsx",
			".py",
			".xml",
			".yaml",
			".yml",
			".properties");

	/**
	 * Dependency manifests and lockfiles consumed by the dependency
	 * vulnerability scanner.
	 */
	private static final Set<String> SUPPORTED_MANIFESTS = Set.of(
			"package-lock.json",
			"npm-shrinkwrap.json",
			"yarn.lock",
			"pnpm-lock.yaml",
			"pom.xml",
			"build.gradle",
			"build.gradle.kts",
			"gradle.lockfile",
			"requirements.txt",
			"pyproject.toml",
			"go.mod",
			"go.sum",
			"Cargo.toml",
			"Cargo.lock",
			"Gemfile.lock",
			"composer.lock",
			"Gemfile");

	private static final int MAX_FILES_PER_COMMIT = 200;

	private final RestClient gitHubRestClient;
	private final GitHubInstallationTokenService installationTokenService;
	private final GitHubAppJwtService appJwtService;

	public RestClientGitHubService(RestClient gitHubRestClient,
			GitHubInstallationTokenService installationTokenService, GitHubAppJwtService appJwtService) {
		this.gitHubRestClient = gitHubRestClient;
		this.installationTokenService = installationTokenService;
		this.appJwtService = appJwtService;
	}

	@Override
	public GitHubRepositoryResponse getRepository(String owner, String repositoryName) {
		return getRepository(owner, repositoryName, null);
	}

	@Override
	public GitHubRepositoryResponse getRepository(String owner, String repositoryName, Long installationId) {
		return execute(() -> gitHubRestClient.get()
				.uri("/repos/{owner}/{repo}", owner, repositoryName)
				.headers(headers -> headers.setBearerAuth(resolveToken(installationId)))
				.retrieve()
				.body(GitHubRepositoryResponse.class));
	}

	@Override
	public GitHubCommitResponse getCommit(String owner, String repositoryName, String commitSha) {
		return getCommit(owner, repositoryName, commitSha, null);
	}

	@Override
	public GitHubCommitResponse getCommit(String owner, String repositoryName, String commitSha, Long installationId) {
		return execute(() -> gitHubRestClient.get()
				.uri("/repos/{owner}/{repo}/commits/{sha}", owner, repositoryName, commitSha)
				.headers(headers -> headers.setBearerAuth(resolveToken(installationId)))
				.retrieve()
				.body(GitHubCommitResponse.class));
	}

	@Override
	public List<GitHubChangedFileResponse> getChangedFiles(String owner, String repositoryName, String commitSha) {
		return getChangedFiles(owner, repositoryName, commitSha, null);
	}

	@Override
	public List<GitHubChangedFileResponse> getChangedFiles(String owner, String repositoryName, String commitSha,
			Long installationId) {
		GitHubCommitResponse commitResponse = getCommit(owner, repositoryName, commitSha, installationId);
		return commitResponse.files() == null ? List.of() : commitResponse.files();
	}

	@Override
	public List<SourceFile> getSourceFiles(String owner, String repositoryName, String commitSha) {
		return getSourceFiles(owner, repositoryName, commitSha, null, false);
	}

	@Override
	public List<SourceFile> getSourceFiles(String owner, String repositoryName, String commitSha, Long installationId,
			boolean includeManifests) {
		if (installationId == null) {
			throw new GitHubApiException(
					"An installation ID is required to fetch source files through the GitHub App");
		}

		List<GitHubChangedFileResponse> changedFiles = getChangedFiles(owner, repositoryName, commitSha, installationId)
				.stream()
				.filter(file -> file.filename() != null && !"removed".equalsIgnoreCase(file.status()))
				.toList();

		List<SourceFile> sourceFiles = new ArrayList<>();
		int fetched = 0;
		for (GitHubChangedFileResponse file : changedFiles) {
			if (fetched >= MAX_FILES_PER_COMMIT) {
				logger.warn("Commit {} changed more than {} files; remaining files are skipped", commitSha,
						MAX_FILES_PER_COMMIT);
				break;
			}
			if (!isAnalyzable(file.filename(), includeManifests)) {
				continue;
			}
			if (file.contents_url() == null || file.contents_url().isBlank()) {
				throw new GitHubApiException(
						"GitHub did not provide a Contents API URL for changed source file " + file.filename());
			}
			SourceFile sourceFile = fetchSourceFile(file.filename(), file.contents_url(), installationId);
			sourceFiles.add(sourceFile);
			fetched++;
		}
		return sourceFiles;
	}

	@Override
	public List<GitHubAppInstallationResponse> listAppInstallations() {
		if (!appJwtService.isConfigured()) {
			return List.of();
		}
		return execute(() -> {
			List<GitHubAppInstallationResponse> response = gitHubRestClient.get()
					.uri("/app/installations?per_page=100")
					.headers(headers -> headers.setBearerAuth(appJwtService.createAppJwt()))
					.retrieve()
					.body(new ParameterizedTypeReference<List<GitHubAppInstallationResponse>>() {});
			return response == null ? List.of() : response;
		});
	}

	@Override
	public GitHubAppInstallationResponse getAppInstallation(long installationId) {
		if (!appJwtService.isConfigured()) {
			throw new GitHubApiException("GitHub App is not configured");
		}
		return execute(() -> gitHubRestClient.get()
				.uri("/app/installations/{id}", installationId)
				.headers(headers -> headers.setBearerAuth(appJwtService.createAppJwt()))
				.retrieve()
				.body(GitHubAppInstallationResponse.class));
	}

	@Override
	public void uninstallAppInstallation(long installationId) {
		if (!appJwtService.isConfigured()) {
			throw new GitHubApiException("GitHub App is not configured");
		}
		try {
			gitHubRestClient.delete()
					.uri("/app/installations/{id}", installationId)
					.headers(headers -> headers.setBearerAuth(appJwtService.createAppJwt()))
					.retrieve()
					.toBodilessEntity();
		} catch (Exception exception) {
			throw new GitHubApiException("Failed to uninstall the GitHub App installation", exception);
		}
	}

	@Override
	public List<GitHubRepositoryResponse> listInstallationRepositories(long installationId) {
		return execute(() -> {
			List<GitHubRepositoryResponse> repositories = new ArrayList<>();
			for (int page = 1; ; page++) {
				GitHubInstallationRepositoriesResponse response = gitHubRestClient.get()
						.uri("/installation/repositories?per_page=100&page={page}", page)
						.headers(headers -> headers.setBearerAuth(
								installationTokenService.getInstallationToken(installationId)))
						.retrieve()
						.body(GitHubInstallationRepositoriesResponse.class);
				List<GitHubRepositoryResponse> currentPage =
						response == null || response.repositories() == null ? List.of() : response.repositories();
				repositories.addAll(currentPage);
				if (currentPage.size() < 100) {
					return repositories;
				}
			}
		});
	}

	@Override
	public boolean isConfigured() {
		return appJwtService.isConfigured();
	}

	@Override
	public String authMode() {
		return appJwtService.isConfigured() ? "GITHUB_APP" : "NONE";
	}

	private String resolveToken(Long installationId) {
		if (installationId == null) {
			throw new GitHubApiException(
					"An installation ID is required for GitHub API requests; Personal Access Tokens are not supported");
		}
		return installationTokenService.getInstallationToken(installationId);
	}

	private SourceFile fetchSourceFile(String filePath, String contentsUrl, Long installationId) {
		try {
			String content = gitHubRestClient.get()
					.uri(contentsUrl)
					.headers(headers -> {
						headers.setBearerAuth(resolveToken(installationId));
						headers.setAccept(List.of(
								org.springframework.http.MediaType.parseMediaType("application/vnd.github.raw+json")));
					})
					.retrieve()
					.body(String.class);
			if (content == null) {
				throw new GitHubApiException("GitHub returned no content for changed source file " + filePath);
			}
			return new SourceFile(filePath, extractFileName(filePath), content);
		} catch (RestClientResponseException exception) {
			throw new GitHubApiException("GitHub API returned HTTP " + exception.getStatusCode().value()
					+ " while fetching changed source file " + filePath);
		}
	}

	private boolean isAnalyzable(String filePath, boolean includeManifests) {
		String normalized = filePath.toLowerCase();
		int slash = normalized.lastIndexOf('/');
		String fileName = slash >= 0 ? normalized.substring(slash + 1) : normalized;
		if (includeManifests && SUPPORTED_MANIFESTS.contains(fileName)) {
			return true;
		}
		for (String extension : SUPPORTED_EXTENSIONS) {
			if (normalized.endsWith(extension)) {
				return true;
			}
		}
		return false;
	}

	private String extractFileName(String filePath) {
		int separatorIndex = filePath.lastIndexOf('/');
		return separatorIndex >= 0 ? filePath.substring(separatorIndex + 1) : filePath;
	}

	private <T> T execute(SupplierWithException<T> supplier) {
		try {
			T value = supplier.get();
			if (value == null) {
				throw new GitHubApiException("GitHub API returned an empty response");
			}
			return value;
		} catch (GitHubApiException exception) {
			throw exception;
		} catch (RestClientResponseException exception) {
			int status = exception.getStatusCode().value();
			String remaining = exception.getResponseHeaders().getFirst("X-RateLimit-Remaining");
			if (status == 429 || (status == 403 && "0".equals(remaining))) {
				String retryAfter = exception.getResponseHeaders().getFirst("Retry-After");
				String resetAt = exception.getResponseHeaders().getFirst("X-RateLimit-Reset");
				String retryHint = retryAfter != null
						? "Retry after " + retryAfter + " seconds."
						: resetAt != null ? "Rate limit resets at epoch " + resetAt + "." : "Retry later.";
				throw new GitHubApiException("GitHub API rate limit exceeded. " + retryHint, exception);
			}
			throw new GitHubApiException("GitHub API returned HTTP " + status, exception);
		} catch (Exception exception) {
			logger.error("Unexpected exception while calling GitHub REST API", exception);
			throw new GitHubApiException("Failed to call GitHub REST API", exception);
		}
	}

	@FunctionalInterface
	private interface SupplierWithException<T> {
		T get();
	}
}
