package com.codeinspector.entity;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(
		name = "users",
		uniqueConstraints = {
			@UniqueConstraint(name = "uk_users_email", columnNames = "email")
		},
		indexes = {
			@Index(name = "idx_users_github_login", columnList = "github_login"),
			@Index(name = "idx_users_role", columnList = "role")
		}
)
@Getter
@Setter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class AppUser {

	public static AppUser create(String email, String passwordHash, String fullName, AppRole role, String githubLogin, boolean mustChangePassword) {
		AppUser user = new AppUser();
		user.email = email.toLowerCase();
		user.passwordHash = passwordHash;
		user.fullName = fullName;
		user.role = role;
		user.githubLogin = githubLogin == null || githubLogin.isBlank() ? null : githubLogin.trim();
		user.mustChangePassword = mustChangePassword;
		user.enabled = true;
		Instant now = Instant.now();
		user.createdAt = now;
		user.updatedAt = now;
		return user;
	}

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(name = "email", nullable = false, length = 255)
	private String email;

	@Column(name = "password_hash", nullable = false, length = 255)
	private String passwordHash;

	@Column(name = "full_name", nullable = false, length = 255)
	private String fullName;

	@Enumerated(EnumType.STRING)
	@Column(name = "role", nullable = false, length = 32)
	private AppRole role;

	@Column(name = "github_login", length = 255)
	private String githubLogin;

	@Column(name = "must_change_password", nullable = false)
	private boolean mustChangePassword;

	@Column(name = "enabled", nullable = false)
	private boolean enabled = true;

	@Column(name = "created_at", nullable = false)
	private Instant createdAt;

	@Column(name = "updated_at", nullable = false)
	private Instant updatedAt;

	public boolean isManager() {
		return role == AppRole.MANAGER;
	}
}
