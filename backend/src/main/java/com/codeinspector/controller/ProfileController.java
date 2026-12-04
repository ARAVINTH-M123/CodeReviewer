package com.codeinspector.controller;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.codeinspector.dto.UpdateProfileRequest;
import com.codeinspector.dto.UserDto;
import com.codeinspector.security.AppUserPrincipal;
import com.codeinspector.service.AuthService;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/profile")
public class ProfileController {

	private final AuthService authService;

	public ProfileController(AuthService authService) {
		this.authService = authService;
	}

	@PatchMapping
	public ResponseEntity<UserDto> updateProfile(
			@AuthenticationPrincipal AppUserPrincipal principal,
			@Valid @RequestBody UpdateProfileRequest request) {
		return ResponseEntity.ok(authService.updateProfile(principal, request.fullName(), request.githubLogin()));
	}
}
