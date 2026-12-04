package com.codeinspector.entity;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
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
		name = "projects",
		uniqueConstraints = {
			@UniqueConstraint(name = "uk_projects_name", columnNames = "name"),
			@UniqueConstraint(name = "uk_projects_repository", columnNames = "repository_id")
		},
		indexes = {
			@Index(name = "idx_projects_status", columnList = "status")
		}
)
@Getter
@Setter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Project {

	public static Project create(String name, String description, GitRepository repository, String defaultBranch,
			boolean autoAnalysis, AppUser createdBy) {
		Project project = new Project();
		project.name = name;
		project.description = description;
		project.repository = repository;
		project.defaultBranch = defaultBranch;
		project.autoAnalysis = autoAnalysis;
		project.status = ProjectStatus.ACTIVE;
		project.createdBy = createdBy;
		Instant now = Instant.now();
		project.createdAt = now;
		project.updatedAt = now;
		return project;
	}

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(name = "name", nullable = false, length = 255)
	private String name;

	@Column(name = "description", columnDefinition = "text")
	private String description;

	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "repository_id", foreignKey = @ForeignKey(name = "fk_projects_repository"))
	private GitRepository repository;

	@Column(name = "default_branch", length = 255)
	private String defaultBranch;

	@Column(name = "auto_analysis", nullable = false)
	private boolean autoAnalysis = true;

	@Enumerated(EnumType.STRING)
	@Column(name = "status", nullable = false, length = 32)
	private ProjectStatus status;

	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "created_by", foreignKey = @ForeignKey(name = "fk_projects_created_by"))
	private AppUser createdBy;

	@Column(name = "created_at", nullable = false)
	private Instant createdAt;

	@Column(name = "updated_at", nullable = false)
	private Instant updatedAt;

	@OneToMany(mappedBy = "project", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.LAZY)
	private List<ProjectTeam> assignedTeams = new ArrayList<>();
}
