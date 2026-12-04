package com.codeinspector.entity;

import java.util.ArrayList;
import java.util.List;

import jakarta.persistence.CascadeType;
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
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(
		name = "repositories",
		uniqueConstraints = {
				@UniqueConstraint(name = "uk_repositories_github_full_name", columnNames = "github_full_name")
		},
		indexes = {
				@Index(name = "idx_repositories_github_owner_name", columnList = "github_owner,github_repository_name")
		}
)
@Getter
@Setter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class GitRepository {

	public static GitRepository create(
			String githubOwner,
			String githubRepositoryName,
			String githubFullName,
			String githubHtmlUrl,
			String githubCloneUrl,
			String defaultBranch,
			boolean privateRepository
	) {
		GitRepository repository = new GitRepository();
		repository.setGithubOwner(githubOwner);
		repository.setGithubRepositoryName(githubRepositoryName);
		repository.setGithubFullName(githubFullName);
		repository.setGithubHtmlUrl(githubHtmlUrl);
		repository.setGithubCloneUrl(githubCloneUrl);
		repository.setDefaultBranch(defaultBranch);
		repository.setPrivateRepository(privateRepository);
		repository.setActive(true);
		return repository;
	}

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(name = "github_owner", nullable = false, length = 255)
	private String githubOwner;

	@Column(name = "github_repository_name", nullable = false, length = 255)
	private String githubRepositoryName;

	@Column(name = "github_full_name", nullable = false, length = 511)
	private String githubFullName;

	@Column(name = "github_html_url", nullable = false, length = 1024)
	private String githubHtmlUrl;

	@Column(name = "github_clone_url", nullable = false, length = 1024)
	private String githubCloneUrl;

	@Column(name = "default_branch", nullable = false, length = 255)
	private String defaultBranch;

	@Column(name = "is_private", nullable = false)
	private boolean privateRepository;

	@Column(name = "is_active", nullable = false)
	private boolean active = true;

	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "installation_id", foreignKey = @ForeignKey(name = "fk_repositories_installation"))
	private GitHubInstallation installation;

	@OneToMany(mappedBy = "repository", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.LAZY)
	private List<Review> reviews = new ArrayList<>();
}