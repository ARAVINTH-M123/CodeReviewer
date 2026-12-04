package com.codeinspector.service;

import java.time.Instant;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.codeinspector.audit.AuditService;
import com.codeinspector.dto.CreateUserRequest;
import com.codeinspector.dto.UpdateUserRequest;
import com.codeinspector.dto.UserDto;
import com.codeinspector.entity.AppRole;
import com.codeinspector.entity.AppUser;
import com.codeinspector.exception.ResourceNotFoundException;
import com.codeinspector.repository.AppUserRepository;

@Service
public class UserManagementService {

	private final AppUserRepository appUserRepository;
	private final PasswordEncoder passwordEncoder;
	private final AuditService auditService;

	public UserManagementService(AppUserRepository appUserRepository, PasswordEncoder passwordEncoder,
			AuditService auditService) {
		this.appUserRepository = appUserRepository;
		this.passwordEncoder = passwordEncoder;
		this.auditService = auditService;
	}

	@Transactional(readOnly = true)
	public Page<UserDto> listUsers(String search, AppRole role, Pageable pageable) {
		Page<AppUser> users;
		String query = search == null ? "" : search.trim();
		if (!query.isEmpty()) {
			users = appUserRepository.search(query, pageable);
		} else {
			users = appUserRepository.findAll(pageable);
		}
		if (role != null) {
			users = new org.springframework.data.domain.PageImpl<>(
					users.stream().filter(u -> u.getRole() == role).toList(),
					pageable,
					users.getTotalElements());
		}
		return users.map(AuthService::toDto);
	}

	@Transactional
	public UserDto createUser(AppUser actor, CreateUserRequest request) {
		AppRole role = parseRole(request.role());
		if (appUserRepository.existsByEmailIgnoreCase(request.email())) {
			throw new IllegalArgumentException("A user with this email already exists");
		}
		AppUser user = AppUser.create(
				request.email(),
				passwordEncoder.encode(request.password()),
				request.fullName(),
				role,
				request.githubLogin(),
				true);
		AppUser saved = appUserRepository.save(user);
		auditService.record(actor, "USER_CREATED", "USER", saved.getId(),
				"email=" + saved.getEmail() + "; role=" + saved.getRole());
		return AuthService.toDto(saved);
	}

	@Transactional
	public UserDto updateUser(AppUser actor, Long userId, UpdateUserRequest request) {
		AppUser user = getUser(userId);
		if (request.fullName() != null && !request.fullName().isBlank()) {
			user.setFullName(request.fullName());
		}
		if (request.githubLogin() != null) {
			user.setGithubLogin(request.githubLogin().isBlank() ? null : request.githubLogin().trim());
		}
		if (request.role() != null) {
			AppRole role = parseRole(request.role());
			if (actor.getId().equals(userId) && role != AppRole.MANAGER) {
				throw new IllegalArgumentException("Managers cannot demote their own account");
			}
			user.setRole(role);
		}
		if (request.enabled() != null) {
			if (!request.enabled() && actor.getId().equals(userId)) {
				throw new IllegalArgumentException("Managers cannot disable their own account");
			}
			user.setEnabled(request.enabled());
		}
		user.setUpdatedAt(Instant.now());
		AppUser saved = appUserRepository.save(user);
		auditService.record(actor, "USER_UPDATED", "USER", saved.getId(), null);
		return AuthService.toDto(saved);
	}

	@Transactional
	public void resetPassword(AppUser actor, Long userId, String newPassword) {
		AppUser user = getUser(userId);
		user.setPasswordHash(passwordEncoder.encode(newPassword));
		user.setMustChangePassword(true);
		user.setUpdatedAt(Instant.now());
		appUserRepository.save(user);
		auditService.record(actor, "USER_PASSWORD_RESET", "USER", userId, null);
	}

	@Transactional
	public void deleteUser(AppUser actor, Long userId) {
		AppUser user = getUser(userId);
		if (actor.getId().equals(userId)) {
			throw new IllegalArgumentException("Managers cannot delete their own account");
		}
		auditService.record(actor, "USER_DELETED", "USER", userId, "email=" + user.getEmail());
		appUserRepository.delete(user);
	}

	public AppUser getUser(Long userId) {
		return appUserRepository.findById(userId)
				.orElseThrow(() -> new ResourceNotFoundException("User not found with id: " + userId));
	}

	private AppRole parseRole(String role) {
		try {
			return AppRole.valueOf(role.toUpperCase());
		} catch (IllegalArgumentException exception) {
			throw new IllegalArgumentException("Invalid role: " + role + " (allowed: MANAGER, EMPLOYEE)");
		}
	}
}
