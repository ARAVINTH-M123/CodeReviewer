package com.codeinspector.service;

import java.time.Instant;
import java.util.Optional;

import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.codeinspector.audit.AuditService;
import com.codeinspector.dto.ChangePasswordRequest;
import com.codeinspector.dto.UserDto;
import com.codeinspector.entity.AppUser;
import com.codeinspector.exception.ResourceNotFoundException;
import com.codeinspector.repository.AppUserRepository;
import com.codeinspector.security.AppUserPrincipal;
import com.codeinspector.security.JwtTokenService;

@Service
public class AuthService {

	private final AppUserRepository appUserRepository;
	private final PasswordEncoder passwordEncoder;
	private final JwtTokenService jwtTokenService;
	private final AuditService auditService;

	public AuthService(AppUserRepository appUserRepository, PasswordEncoder passwordEncoder,
			JwtTokenService jwtTokenService, AuditService auditService) {
		this.appUserRepository = appUserRepository;
		this.passwordEncoder = passwordEncoder;
		this.jwtTokenService = jwtTokenService;
		this.auditService = auditService;
	}

	public record LoginResult(String token, int expiresInHours, AppUser user) {
	}

	public LoginResult login(String email, String rawPassword) {
		AppUser user = appUserRepository.findByEmailIgnoreCase(email)
				.orElseThrow(() -> new BadCredentialsException("Invalid email or password"));
		if (!user.isEnabled()) {
			throw new BadCredentialsException("Account is disabled");
		}
		if (!passwordEncoder.matches(rawPassword, user.getPasswordHash())) {
			auditService.record(user, "LOGIN_FAILED", "USER", user.getId(), null);
			throw new BadCredentialsException("Invalid email or password");
		}

		JwtTokenService.TokenInfo token = jwtTokenService.issueToken(user);
		auditService.record(user, "LOGIN", "USER", user.getId(), null);
		return new LoginResult(token.token(), token.expiryHours(), user);
	}

	@Transactional
	public void changePassword(AppUserPrincipal principal, ChangePasswordRequest request) {
		AppUser user = appUserRepository.findById(principal.getId())
				.orElseThrow(() -> new ResourceNotFoundException("User not found"));
		if (!passwordEncoder.matches(request.currentPassword(), user.getPasswordHash())) {
			throw new BadCredentialsException("Current password is incorrect");
		}
		if (passwordEncoder.matches(request.newPassword(), user.getPasswordHash())) {
			throw new IllegalArgumentException("New password must be different from the current password");
		}
		user.setPasswordHash(passwordEncoder.encode(request.newPassword()));
		user.setMustChangePassword(false);
		user.setUpdatedAt(Instant.now());
		appUserRepository.save(user);
		auditService.record(user, "PASSWORD_CHANGED", "USER", user.getId(), null);
	}

	@Transactional
	public UserDto updateProfile(AppUserPrincipal principal, String fullName, String githubLogin) {
		AppUser user = appUserRepository.findById(principal.getId())
				.orElseThrow(() -> new ResourceNotFoundException("User not found"));
		user.setFullName(fullName);
		user.setGithubLogin(githubLogin == null || githubLogin.isBlank() ? null : githubLogin.trim());
		user.setUpdatedAt(Instant.now());
		AppUser saved = appUserRepository.save(user);
		auditService.record(user, "PROFILE_UPDATED", "USER", user.getId(), "githubLogin=" + saved.getGithubLogin());
		return toDto(saved);
	}

	public AppUser getUser(Long userId) {
		return appUserRepository.findById(userId)
				.orElseThrow(() -> new ResourceNotFoundException("User not found with id: " + userId));
	}

	public Optional<AppUserPrincipal> currentPrincipal() {
		Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
		if (authentication != null && authentication.getPrincipal() instanceof AppUserPrincipal principal) {
			return Optional.of(principal);
		}
		return Optional.empty();
	}

	public static UserDto toDto(AppUser user) {
		return new UserDto(
				user.getId(),
				user.getEmail(),
				user.getFullName(),
				user.getRole().name(),
				user.getGithubLogin(),
				user.isMustChangePassword(),
				user.isEnabled(),
				user.getCreatedAt());
	}
}
