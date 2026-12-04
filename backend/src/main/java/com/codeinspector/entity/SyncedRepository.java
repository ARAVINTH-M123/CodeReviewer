package com.codeinspector.entity;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.ForeignKey;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * A repository visible through a GitHub App installation, synchronized into
 * the database so managers can select repositories from a dropdown when
 * creating projects.
 */
@Entity
@Table(
		name = "github_installation_repositories",
		uniqueConstraints = {
			@UniqueConstraint(name = "uk_gir_installation_github_repo", columnNames = { "installation_id", "repository_github_id" })
		},
		indexes = {
			@Index(name = "idx_github_installation_repositories_installation", columnList = "installation_id")
		}
)
@Getter
@Setter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class SyncedRepository {

	public static SyncedRepository create(GitHubInstallation installation, Long githubId, String fullName,
			String owner, String name, boolean privateRepository, String defaultBranch, String htmlUrl, String cloneUrl) {
		SyncedRepository repository = new SyncedRepository();
		repository.installation = installation;
		repository.githubId = githubId;
		repository.fullName = fullName;
		repository.owner = owner;
		repository.name = name;
		repository.privateRepository = privateRepository;
		repository.defaultBranch = defaultBranch;
		repository.htmlUrl = htmlUrl;
		repository.cloneUrl = cloneUrl;
		repository.syncedAt = Instant.now();
		repository.active = true;
		return repository;
	}

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "installation_id", nullable = false, foreignKey = @ForeignKey(name = "fk_gir_installation"))
	private GitHubInstallation installation;

	@Column(name = "repository_github_id")
	private Long githubId;

	@Column(name = "full_name", nullable = false, length = 511)
	private String fullName;

	@Column(name = "owner", nullable = false, length = 255)
	private String owner;

	@Column(name = "name", nullable = false, length = 255)
	private String name;

	@Column(name = "is_private", nullable = false)
	private boolean privateRepository;

	@Column(name = "default_branch", length = 255)
	private String defaultBranch;

	@Column(name = "html_url", nullable = false, length = 1024)
	private String htmlUrl;

	@Column(name = "clone_url", nullable = false, length = 1024)
	private String cloneUrl;

	@Column(name = "language", length = 128)
	private String language;

	@Column(name = "active", nullable = false)
	private boolean active = true;

	@Column(name = "synced_at", nullable = false)
	private Instant syncedAt;
}
