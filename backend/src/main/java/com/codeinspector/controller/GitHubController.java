package com.codeinspector.controller;

import java.util.List;

import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.codeinspector.dto.GitHubInstallationCompleteRequest;
import com.codeinspector.dto.GitHubInstallationUrlDto;
import com.codeinspector.dto.GitHubStatusDto;
import com.codeinspector.dto.SyncedRepositoryDto;
import com.codeinspector.security.AppUserPrincipal;
import com.codeinspector.service.GitHubInstallationFlowService;
import com.codeinspector.service.GitHubSyncService;

@RestController
@RequestMapping("/api/github")
@PreAuthorize("hasRole('MANAGER')")
@Validated
public class GitHubController {

	private final GitHubSyncService gitHubSyncService;
	private final GitHubInstallationFlowService installationFlowService;

	public GitHubController(GitHubSyncService gitHubSyncService,
			GitHubInstallationFlowService installationFlowService) {
		this.gitHubSyncService = gitHubSyncService;
		this.installationFlowService = installationFlowService;
	}

	/**
	 * Repositories available for the project dropdown, synchronized from the
	 * GitHub App installations. Managers never create webhooks or tokens
	 * manually.
	 */
	@GetMapping("/repositories")
	public ResponseEntity<List<SyncedRepositoryDto>> repositories(
			@AuthenticationPrincipal AppUserPrincipal principal,
			@RequestParam(defaultValue = "false") boolean sync) {
		return ResponseEntity.ok(gitHubSyncService.listRepositoriesForSelection(principal.getId(), sync));
	}

	@GetMapping("/status")
	public ResponseEntity<GitHubStatusDto> status(@AuthenticationPrincipal AppUserPrincipal principal) {
		return ResponseEntity.ok(gitHubSyncService.getStatus(principal.getId()));
	}

	@PostMapping("/sync")
	public ResponseEntity<Void> synchronize(@AuthenticationPrincipal AppUserPrincipal principal) {
		gitHubSyncService.synchronizeForManager(principal.getId());
		return ResponseEntity.noContent().build();
	}

	@PostMapping("/install-url")
	public ResponseEntity<GitHubInstallationUrlDto> createInstallationUrl(
			@AuthenticationPrincipal AppUserPrincipal principal) {
		return ResponseEntity.ok(installationFlowService.createInstallationUrl(principal.user()));
	}

	@PostMapping("/installations/complete")
	public ResponseEntity<Void> completeInstallation(
			@AuthenticationPrincipal AppUserPrincipal principal,
			@jakarta.validation.Valid @RequestBody GitHubInstallationCompleteRequest request) {
		installationFlowService.completeInstallation(
				principal.user(), request.installationId(), request.state(), request.setupAction());
		return ResponseEntity.noContent().build();
	}

	@DeleteMapping("/installations/{installationId}")
	public ResponseEntity<Void> disconnectInstallation(
			@AuthenticationPrincipal AppUserPrincipal principal,
			@org.springframework.web.bind.annotation.PathVariable long installationId) {
		installationFlowService.disconnectInstallation(principal.user(), installationId);
		return ResponseEntity.noContent().build();
	}
}
