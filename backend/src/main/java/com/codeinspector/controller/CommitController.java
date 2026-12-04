package com.codeinspector.controller;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.codeinspector.dto.CommitDetailDto;
import com.codeinspector.dto.CommitListItemDto;
import com.codeinspector.dto.PagedResponse;
import com.codeinspector.dto.RunSummaryDto;
import com.codeinspector.security.AppUserPrincipal;
import com.codeinspector.service.CommitQueryService;

@RestController
@RequestMapping("/api/commits")
public class CommitController {

	private final CommitQueryService commitQueryService;

	public CommitController(CommitQueryService commitQueryService) {
		this.commitQueryService = commitQueryService;
	}

	/**
	 * Global commit history across all projects (managers). Supports project,
	 * team, author, severity, review status, search and date filters.
	 */
	@GetMapping
	@PreAuthorize("hasRole('MANAGER')")
	public ResponseEntity<PagedResponse<CommitListItemDto>> listCommits(
			@RequestParam(required = false) Long projectId,
			@RequestParam(required = false) Long teamId,
			@RequestParam(required = false) String author,
			@RequestParam(required = false) String severity,
			@RequestParam(required = false) String reviewStatus,
			@RequestParam(defaultValue = "") String search,
			@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
			@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
			@RequestParam(defaultValue = "0") int page,
			@RequestParam(defaultValue = "20") int size,
			@RequestParam(defaultValue = "committedAt") String sort,
			@RequestParam(defaultValue = "desc") String direction) {

		Pageable pageable = pageable(page, size, sort, direction);
		CommitQueryService.CommitFilters filters = new CommitQueryService.CommitFilters(
				projectId, teamId, author, severity, reviewStatus, search.isBlank() ? null : search,
				from == null ? null : from.atStartOfDay(ZoneOffset.UTC).toInstant(),
				to == null ? null : to.plusDays(1).atStartOfDay(ZoneOffset.UTC).toInstant());
		return ResponseEntity.ok(PagedResponse.from(commitQueryService.listCommits(filters, pageable)));
	}

	/**
	 * Commits authored by the logged-in employee.
	 */
	@GetMapping("/mine")
	public ResponseEntity<PagedResponse<CommitListItemDto>> myCommits(
			@AuthenticationPrincipal AppUserPrincipal principal,
			@RequestParam(required = false) Long projectId,
			@RequestParam(required = false) String reviewStatus,
			@RequestParam(defaultValue = "0") int page,
			@RequestParam(defaultValue = "20") int size) {

		Pageable pageable = pageable(page, size, "committedAt", "desc");
		return ResponseEntity.ok(PagedResponse.from(
				commitQueryService.listMyCommits(principal.user(), projectId, reviewStatus, pageable)));
	}

	/**
	 * Commits across projects assigned to the logged-in user's teams.
	 */
	@GetMapping("/my-projects")
	public ResponseEntity<PagedResponse<CommitListItemDto>> myProjectCommits(
			@AuthenticationPrincipal AppUserPrincipal principal,
			@RequestParam(defaultValue = "0") int page,
			@RequestParam(defaultValue = "20") int size) {

		Pageable pageable = pageable(page, size, "committedAt", "desc");
		return ResponseEntity.ok(PagedResponse.from(
				commitQueryService.listMyProjectCommits(principal.user(), pageable)));
	}

	/**
	 * Detailed commit analysis: commit information, latest run findings with
	 * code snippets, per-analyzer status and run history.
	 */
	@GetMapping("/{id}")
	public ResponseEntity<CommitDetailDto> getCommit(
			@AuthenticationPrincipal AppUserPrincipal principal,
			@PathVariable Long id) {
		return ResponseEntity.ok(commitQueryService.getCommitDetail(principal.user(), id));
	}

	/**
	 * Triggers a new analysis run for a historical commit. The commit itself
	 * is never modified; re-analysis appends a new run.
	 */
	@PostMapping("/{id}/reanalyze")
	@PreAuthorize("hasRole('MANAGER')")
	public ResponseEntity<RunSummaryDto> reanalyze(
			@AuthenticationPrincipal AppUserPrincipal principal,
			@PathVariable Long id) {
		return ResponseEntity.accepted().body(commitQueryService.reanalyze(principal.user(), id));
	}

	private Pageable pageable(int page, int size, String sort, String direction) {
		String sortProperty = switch (sort == null ? "" : sort) {
			case "qualityScore" -> "latestQualityScore";
			case "totalIssues" -> "latestTotalIssues";
			case "criticality" -> "latestCriticality";
			case "status" -> "latestStatus";
			default -> "committedAt";
		};
		Sort.Direction sortDirection = "asc".equalsIgnoreCase(direction)
				? Sort.Direction.ASC
				: Sort.Direction.DESC;
		return PageRequest.of(page, Math.min(size, 100), Sort.by(sortDirection, sortProperty));
	}
}
