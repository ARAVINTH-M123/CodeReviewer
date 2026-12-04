package com.codeinspector.controller;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.codeinspector.dto.CreateProjectRequest;
import com.codeinspector.dto.PagedResponse;
import com.codeinspector.dto.ProjectDetailDto;
import com.codeinspector.dto.ProjectDto;
import com.codeinspector.dto.UpdateProjectRequest;
import com.codeinspector.entity.ProjectStatus;
import com.codeinspector.security.AppUserPrincipal;
import com.codeinspector.service.ProjectService;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/projects")
public class ProjectController {

	private final ProjectService projectService;

	public ProjectController(ProjectService projectService) {
		this.projectService = projectService;
	}

	@GetMapping
	public ResponseEntity<PagedResponse<ProjectDto>> listProjects(
			@AuthenticationPrincipal AppUserPrincipal principal,
			@RequestParam(defaultValue = "") String search,
			@RequestParam(required = false) String status,
			@RequestParam(defaultValue = "0") int page,
			@RequestParam(defaultValue = "20") int size) {

		Pageable pageable = PageRequest.of(page, Math.min(size, 100), Sort.by(Sort.Direction.DESC, "createdAt"));
		ProjectStatus statusFilter = status == null || status.isBlank() ? null
				: ProjectStatus.valueOf(status.toUpperCase());
		return ResponseEntity.ok(
				PagedResponse.from(projectService.listProjects(principal.user(), search, statusFilter, pageable)));
	}

	@GetMapping("/{id}")
	public ResponseEntity<ProjectDetailDto> getProject(
			@AuthenticationPrincipal AppUserPrincipal principal,
			@PathVariable Long id) {
		return ResponseEntity.ok(projectService.getProjectDetail(principal.user(), id));
	}

	@PostMapping
	@PreAuthorize("hasRole('MANAGER')")
	public ResponseEntity<ProjectDto> createProject(
			@AuthenticationPrincipal AppUserPrincipal principal,
			@Valid @RequestBody CreateProjectRequest request) {
		return ResponseEntity.ok(projectService.createProject(principal.user(), request));
	}

	@PatchMapping("/{id}")
	@PreAuthorize("hasRole('MANAGER')")
	public ResponseEntity<ProjectDto> updateProject(
			@AuthenticationPrincipal AppUserPrincipal principal,
			@PathVariable Long id,
			@Valid @RequestBody UpdateProjectRequest request) {
		return ResponseEntity.ok(projectService.updateProject(principal.user(), id, request));
	}

	@DeleteMapping("/{id}")
	@PreAuthorize("hasRole('MANAGER')")
	public ResponseEntity<Void> deleteProject(
			@AuthenticationPrincipal AppUserPrincipal principal,
			@PathVariable Long id) {
		projectService.deleteProject(principal.user(), id);
		return ResponseEntity.noContent().build();
	}
}
