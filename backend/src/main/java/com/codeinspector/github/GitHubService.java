package com.codeinspector.github;

import java.util.List;

import com.codeinspector.dto.SourceFile;

public interface GitHubService {

	GitHubRepositoryResponse getRepository(String owner, String repositoryName);

	GitHubRepositoryResponse getRepository(String owner, String repositoryName, Long installationId);

	GitHubCommitResponse getCommit(String owner, String repositoryName, String commitSha);

	GitHubCommitResponse getCommit(String owner, String repositoryName, String commitSha, Long installationId);

	List<GitHubChangedFileResponse> getChangedFiles(String owner, String repositoryName, String commitSha);

	List<GitHubChangedFileResponse> getChangedFiles(String owner, String repositoryName, String commitSha,
			Long installationId);

	List<SourceFile> getSourceFiles(String owner, String repositoryName, String commitSha);

	/**
	 * Fetches the content of the files changed in a commit. When
	 * {@code includeManifests} is true, dependency manifests and lockfiles are
	 * included so the dependency scanner can analyze them.
	 */
	List<SourceFile> getSourceFiles(String owner, String repositoryName, String commitSha, Long installationId,
			boolean includeManifests);

	/**
	 * Lists installations of the GitHub App. Requires GitHub App credentials.
	 */
	List<GitHubAppInstallationResponse> listAppInstallations();

	GitHubAppInstallationResponse getAppInstallation(long installationId);

	void uninstallAppInstallation(long installationId);

	/**
	 * Lists repositories accessible to a GitHub App installation.
	 */
	List<GitHubRepositoryResponse> listInstallationRepositories(long installationId);

	/**
	 * True when the GitHub App is configured.
	 */
	boolean isConfigured();

	/**
	 * "GITHUB_APP" or "NONE" depending on the configured credentials.
	 */
	String authMode();
}
