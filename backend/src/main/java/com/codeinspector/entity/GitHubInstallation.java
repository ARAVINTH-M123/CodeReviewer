package com.codeinspector.entity;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.ForeignKey;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * A GitHub App installation on a GitHub account or organization. The primary
 * key is the installation id assigned by GitHub.
 */
@Entity
@Table(name = "github_installations")
@Getter
@Setter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class GitHubInstallation {

	public static GitHubInstallation create(long installationId, String accountLogin, String accountType) {
		return create(installationId, null, accountLogin, null, accountType, InstallationStatus.PENDING);
	}

	public static GitHubInstallation create(long installationId, Long accountGithubId, String accountLogin,
			String accountName, String accountType, InstallationStatus status) {
		GitHubInstallation installation = new GitHubInstallation();
		installation.id = installationId;
		installation.accountGithubId = accountGithubId;
		installation.accountLogin = accountLogin;
		installation.accountName = accountName;
		installation.accountType = accountType;
		installation.status = status;
		installation.installedAt = Instant.now();
		return installation;
	}

	@Id
	@Column(name = "id", nullable = false)
	private Long id;

	@Column(name = "account_github_id")
	private Long accountGithubId;

	@Column(name = "account_login", nullable = false, length = 255)
	private String accountLogin;

	@Column(name = "account_name", length = 255)
	private String accountName;

	@Column(name = "account_type", length = 64)
	private String accountType;

	@Enumerated(EnumType.STRING)
	@Column(name = "status", nullable = false, length = 32)
	private InstallationStatus status;

	@Column(name = "installed_at", nullable = false)
	private Instant installedAt;

	@Column(name = "last_synced_at")
	private Instant lastSyncedAt;

	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "initiated_by_user_id", foreignKey = @ForeignKey(name = "fk_github_installations_manager"))
	private AppUser initiatedBy;
}
