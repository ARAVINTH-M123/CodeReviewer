package com.codeinspector.controller;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.codeinspector.audit.AuditService;
import com.codeinspector.dto.ChangePasswordRequest;
import com.codeinspector.dto.LoginRequest;
import com.codeinspector.dto.LoginResponse;
import com.codeinspector.dto.UserDto;
import com.codeinspector.service.AuthService;
import com.codeinspector.security.AppUserPrincipal;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

	private final AuthService authService;
	private final AuditService auditService;

	public AuthController(AuthService authService, AuditService auditService) {
		this.authService = authService;
		this.auditService = auditService;
	}

	@PostMapping("/login")
	public ResponseEntity<LoginResponse> login(@Valid @RequestBody LoginRequest request) {
		AuthService.LoginResult result = authService.login(request.email(), request.password());
		return ResponseEntity.ok(new LoginResponse(
				result.token(),
				"Bearer",
				result.expiresInHours(),
				AuthService.toDto(result.user())));
	}

	@GetMapping("/me")
	public ResponseEntity<UserDto> me(@AuthenticationPrincipal AppUserPrincipal principal) {
		return ResponseEntity.ok(AuthService.toDto(principal.user()));
	}

	@PostMapping("/change-password")
	public ResponseEntity<Void> changePassword(
			@AuthenticationPrincipal AppUserPrincipal principal,
			@Valid @RequestBody ChangePasswordRequest request) {
		authService.changePassword(principal, request);
		return ResponseEntity.noContent().build();
	}

	@PostMapping("/logout")
	public ResponseEntity<Void> logout(@AuthenticationPrincipal AppUserPrincipal principal) {
		// Stateless JWT authentication: the client discards the token. The
		// logout is recorded for auditing.
		auditService.record(principal, "LOGOUT", "USER", principal.getId(), null);
		return ResponseEntity.noContent().build();
	}

	@GetMapping("/check")
	public ResponseEntity<Void> check(Authentication authentication) {
		return authentication != null && authentication.isAuthenticated()
				? ResponseEntity.ok().build()
				: ResponseEntity.status(401).build();
	}
}
