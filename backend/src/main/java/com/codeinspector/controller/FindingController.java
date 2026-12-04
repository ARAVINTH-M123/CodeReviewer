package com.codeinspector.controller;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.codeinspector.dto.AddCommentRequest;
import com.codeinspector.dto.DismissFindingRequest;
import com.codeinspector.dto.FindingDetailDto;
import com.codeinspector.dto.FindingListItemDto;
import com.codeinspector.dto.PagedResponse;
import com.codeinspector.dto.ResolveFindingRequest;
import com.codeinspector.entity.FindingResolutionStatus;
import com.codeinspector.entity.IssueCategory;
import com.codeinspector.entity.IssueSeverity;
import com.codeinspector.security.AppUserPrincipal;
import com.codeinspector.service.FindingService;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/findings")
public class FindingController {

	private final FindingService findingService;

	public FindingController(FindingService findingService) {
		this.findingService = findingService;
	}

	@GetMapping
	public ResponseEntity<PagedResponse<FindingListItemDto>> listFindings(
			@AuthenticationPrincipal AppUserPrincipal principal,
			@RequestParam(required = false) Long projectId,
			@RequestParam(required = false) String severity,
			@RequestParam(required = false) String category,
			@RequestParam(required = false) String resolutionStatus,
			@RequestParam(defaultValue = "") String search,
			@RequestParam(defaultValue = "0") int page,
			@RequestParam(defaultValue = "20") int size) {

		Pageable pageable = PageRequest.of(page, Math.min(size, 100));
		FindingService.FindingFilters filters = new FindingService.FindingFilters(
				projectId,
				parseSeverity(severity),
				parseCategory(category),
				parseResolutionStatus(resolutionStatus),
				search.isBlank() ? null : search);
		return ResponseEntity.ok(PagedResponse.from(
				findingService.listFindings(principal.user(), filters, pageable)));
	}

	@GetMapping("/{id}")
	public ResponseEntity<FindingDetailDto> getFinding(
			@AuthenticationPrincipal AppUserPrincipal principal,
			@PathVariable Long id) {
		return ResponseEntity.ok(findingService.getFinding(principal.user(), id));
	}

	/**
	 * Marks a finding as fixed. The finding stays pending verification until
	 * the next analysis run of the same file confirms the fix.
	 */
	@PostMapping("/{id}/resolve")
	public ResponseEntity<FindingDetailDto> markAsFixed(
			@AuthenticationPrincipal AppUserPrincipal principal,
			@PathVariable Long id,
			@Valid @RequestBody ResolveFindingRequest request) {
		return ResponseEntity.ok(findingService.markAsFixed(principal.user(), id, request.note(),
				request.fixCommitSha()));
	}

	@PostMapping("/{id}/dismiss")
	@org.springframework.security.access.prepost.PreAuthorize("hasRole('MANAGER')")
	public ResponseEntity<FindingDetailDto> dismiss(
			@AuthenticationPrincipal AppUserPrincipal principal,
			@PathVariable Long id,
			@Valid @RequestBody DismissFindingRequest request) {
		return ResponseEntity.ok(findingService.dismiss(principal.user(), id, request.reason()));
	}

	@PostMapping("/{id}/confirm-resolution")
	@org.springframework.security.access.prepost.PreAuthorize("hasRole('MANAGER')")
	public ResponseEntity<FindingDetailDto> resolve(
			@AuthenticationPrincipal AppUserPrincipal principal,
			@PathVariable Long id,
			@RequestBody(required = false) ResolveFindingRequest request) {
		return ResponseEntity.ok(findingService.resolve(principal.user(), id,
				request == null ? null : request.note()));
	}

	@PostMapping("/{id}/reopen")
	@org.springframework.security.access.prepost.PreAuthorize("hasRole('MANAGER')")
	public ResponseEntity<FindingDetailDto> reopen(
			@AuthenticationPrincipal AppUserPrincipal principal,
			@PathVariable Long id,
			@RequestBody(required = false) ResolveFindingRequest request) {
		return ResponseEntity.ok(findingService.reopen(principal.user(), id,
				request == null ? null : request.note()));
	}

	@PostMapping("/{id}/comments")
	public ResponseEntity<FindingDetailDto> addComment(
			@AuthenticationPrincipal AppUserPrincipal principal,
			@PathVariable Long id,
			@Valid @RequestBody AddCommentRequest request) {
		return ResponseEntity.ok(findingService.addComment(principal.user(), id, request.comment()));
	}

	private IssueSeverity parseSeverity(String value) {
		return value == null || value.isBlank() ? null : IssueSeverity.valueOf(value.toUpperCase());
	}

	private IssueCategory parseCategory(String value) {
		return value == null || value.isBlank() ? null : IssueCategory.valueOf(value.toUpperCase());
	}

	private FindingResolutionStatus parseResolutionStatus(String value) {
		return value == null || value.isBlank() ? null : FindingResolutionStatus.valueOf(value.toUpperCase());
	}
}
