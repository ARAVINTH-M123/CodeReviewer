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
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.codeinspector.dto.CreateTeamRequest;
import com.codeinspector.dto.PagedResponse;
import com.codeinspector.dto.TeamDetailDto;
import com.codeinspector.dto.TeamDto;
import com.codeinspector.dto.UpdateTeamRequest;
import com.codeinspector.entity.TeamStatus;
import com.codeinspector.security.AppUserPrincipal;
import com.codeinspector.service.TeamService;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/teams")
@PreAuthorize("hasRole('MANAGER')")
public class TeamController {

	private final TeamService teamService;

	public TeamController(TeamService teamService) {
		this.teamService = teamService;
	}

	@GetMapping
	public ResponseEntity<PagedResponse<TeamDto>> listTeams(
			@RequestParam(defaultValue = "") String search,
			@RequestParam(required = false) String status,
			@RequestParam(defaultValue = "0") int page,
			@RequestParam(defaultValue = "20") int size) {

		Pageable pageable = PageRequest.of(page, Math.min(size, 100), Sort.by(Sort.Direction.ASC, "name"));
		TeamStatus statusFilter = status == null || status.isBlank() ? null
				: TeamStatus.valueOf(status.toUpperCase());
		return ResponseEntity.ok(PagedResponse.from(teamService.listTeams(search, statusFilter, pageable)));
	}

	@GetMapping("/{id}")
	public ResponseEntity<TeamDetailDto> getTeam(@PathVariable Long id) {
		return ResponseEntity.ok(teamService.getTeamDetail(id));
	}

	@PostMapping
	public ResponseEntity<TeamDto> createTeam(
			@AuthenticationPrincipal AppUserPrincipal principal,
			@Valid @RequestBody CreateTeamRequest request) {
		return ResponseEntity.ok(teamService.createTeam(principal.user(), request));
	}

	@PatchMapping("/{id}")
	public ResponseEntity<TeamDto> updateTeam(
			@AuthenticationPrincipal AppUserPrincipal principal,
			@PathVariable Long id,
			@Valid @RequestBody UpdateTeamRequest request) {
		return ResponseEntity.ok(teamService.updateTeam(principal.user(), id, request));
	}

	@DeleteMapping("/{id}")
	public ResponseEntity<Void> deleteTeam(
			@AuthenticationPrincipal AppUserPrincipal principal,
			@PathVariable Long id) {
		teamService.deleteTeam(principal.user(), id);
		return ResponseEntity.noContent().build();
	}

	@PostMapping("/{id}/members/{userId}")
	public ResponseEntity<TeamDto> addMember(
			@AuthenticationPrincipal AppUserPrincipal principal,
			@PathVariable Long id,
			@PathVariable Long userId) {
		return ResponseEntity.ok(teamService.addMember(principal.user(), id, userId));
	}

	@DeleteMapping("/{id}/members/{userId}")
	public ResponseEntity<TeamDto> removeMember(
			@AuthenticationPrincipal AppUserPrincipal principal,
			@PathVariable Long id,
			@PathVariable Long userId) {
		return ResponseEntity.ok(teamService.removeMember(principal.user(), id, userId));
	}

	@PutMapping("/{id}/lead")
	public ResponseEntity<TeamDto> setLead(
			@AuthenticationPrincipal AppUserPrincipal principal,
			@PathVariable Long id,
			@RequestBody UserIdRequest request) {
		return ResponseEntity.ok(teamService.setLead(principal.user(), id, request.userId()));
	}

	public record UserIdRequest(Long userId) {
	}
}
