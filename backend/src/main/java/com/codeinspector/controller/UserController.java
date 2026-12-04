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

import com.codeinspector.audit.AuditService;
import com.codeinspector.dto.CreateUserRequest;
import com.codeinspector.dto.PagedResponse;
import com.codeinspector.dto.ResetPasswordRequest;
import com.codeinspector.dto.UpdateUserRequest;
import com.codeinspector.dto.UserDto;
import com.codeinspector.entity.AppRole;
import com.codeinspector.security.AppUserPrincipal;
import com.codeinspector.service.UserManagementService;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/users")
@PreAuthorize("hasRole('MANAGER')")
public class UserController {

	private final UserManagementService userManagementService;
	private final AuditService auditService;

	public UserController(UserManagementService userManagementService, AuditService auditService) {
		this.userManagementService = userManagementService;
		this.auditService = auditService;
	}

	@GetMapping
	public ResponseEntity<PagedResponse<UserDto>> listUsers(
			@RequestParam(defaultValue = "") String search,
			@RequestParam(required = false) String role,
			@RequestParam(defaultValue = "0") int page,
			@RequestParam(defaultValue = "20") int size) {

		Pageable pageable = PageRequest.of(page, Math.min(size, 100), Sort.by(Sort.Direction.ASC, "fullName"));
		AppRole roleFilter = role == null || role.isBlank() ? null : AppRole.valueOf(role.toUpperCase());
		return ResponseEntity.ok(PagedResponse.from(userManagementService.listUsers(search, roleFilter, pageable)));
	}

	@PostMapping
	public ResponseEntity<UserDto> createUser(
			@AuthenticationPrincipal AppUserPrincipal principal,
			@Valid @RequestBody CreateUserRequest request) {
		UserDto created = userManagementService.createUser(principal.user(), request);
		return ResponseEntity.ok(created);
	}

	@PatchMapping("/{id}")
	public ResponseEntity<UserDto> updateUser(
			@AuthenticationPrincipal AppUserPrincipal principal,
			@PathVariable Long id,
			@RequestBody UpdateUserRequest request) {
		return ResponseEntity.ok(userManagementService.updateUser(principal.user(), id, request));
	}

	@PostMapping("/{id}/reset-password")
	public ResponseEntity<Void> resetPassword(
			@AuthenticationPrincipal AppUserPrincipal principal,
			@PathVariable Long id,
			@Valid @RequestBody ResetPasswordRequest request) {
		userManagementService.resetPassword(principal.user(), id, request.newPassword());
		return ResponseEntity.noContent().build();
	}

	@DeleteMapping("/{id}")
	public ResponseEntity<Void> deleteUser(
			@AuthenticationPrincipal AppUserPrincipal principal,
			@PathVariable Long id) {
		userManagementService.deleteUser(principal.user(), id);
		return ResponseEntity.noContent().build();
	}
}
