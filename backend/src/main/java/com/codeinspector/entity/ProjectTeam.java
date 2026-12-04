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

@Entity
@Table(
		name = "project_teams",
		uniqueConstraints = {
			@UniqueConstraint(name = "uk_project_teams_project_team", columnNames = {"project_id", "team_id"})
		},
		indexes = {
			@Index(name = "idx_project_teams_team_id", columnList = "team_id")
		}
)
@Getter
@Setter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ProjectTeam {

	public static ProjectTeam create(Project project, Team team) {
		ProjectTeam assignment = new ProjectTeam();
		assignment.project = project;
		assignment.team = team;
		assignment.createdAt = Instant.now();
		return assignment;
	}

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "project_id", nullable = false, foreignKey = @ForeignKey(name = "fk_project_teams_project"))
	private Project project;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "team_id", nullable = false, foreignKey = @ForeignKey(name = "fk_project_teams_team"))
	private Team team;

	@Column(name = "created_at", nullable = false)
	private Instant createdAt;
}
