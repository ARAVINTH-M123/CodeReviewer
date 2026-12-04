package com.codeinspector.service;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.codeinspector.entity.AppUser;
import com.codeinspector.entity.Project;
import com.codeinspector.exception.ResourceNotFoundException;
import com.codeinspector.repository.ProjectTeamRepository;
import com.codeinspector.repository.TeamMemberRepository;
import com.codeinspector.repository.ProjectRepository;

/**
 * Central authorization logic for project visibility. Managers can access all
 * projects. Employees can only access projects assigned to one of their teams.
 */
@Service
public class ProjectAccessService {

	private final ProjectRepository projectRepository;
	private final TeamMemberRepository teamMemberRepository;
	private final ProjectTeamRepository projectTeamRepository;

	public ProjectAccessService(ProjectRepository projectRepository, TeamMemberRepository teamMemberRepository,
			ProjectTeamRepository projectTeamRepository) {
		this.projectRepository = projectRepository;
		this.teamMemberRepository = teamMemberRepository;
		this.projectTeamRepository = projectTeamRepository;
	}

	@Transactional(readOnly = true)
	public boolean canAccess(AppUser user, Project project) {
		if (user.isManager()) {
			return true;
		}
		if (project == null) {
			return false;
		}
		return projectTeamRepository.findByProjectId(project.getId()).stream()
				.anyMatch(pt -> pt.getTeam().getMembers().stream()
						.anyMatch(member -> member.getUser().getId().equals(user.getId())));
	}

	@Transactional(readOnly = true)
	public void assertAccess(AppUser user, Project project) {
		if (!canAccess(user, project)) {
			throw new org.springframework.security.access.AccessDeniedException(
					"You do not have access to this project");
		}
	}

	@Transactional(readOnly = true)
	public List<Long> accessibleProjectIds(AppUser user) {
		if (user.isManager()) {
			return projectRepository.findAll().stream().map(Project::getId).toList();
		}
		return teamMemberRepository.findByUserId(user.getId()).stream()
				.flatMap(member -> projectTeamRepository.findByTeamId(member.getTeam().getId()).stream())
				.map(pt -> pt.getProject().getId())
				.distinct()
				.toList();
	}

	@Transactional(readOnly = true)
	public boolean isProjectAccessible(AppUser user, Long projectId) {
		if (user.isManager()) {
			return true;
		}
		return accessibleProjectIds(user).contains(projectId);
	}

	@Transactional(readOnly = true)
	public Project getAccessibleProject(AppUser user, Long projectId) {
		Project project = projectRepository.findById(projectId)
				.orElseThrow(() -> new ResourceNotFoundException("Project not found with id: " + projectId));
		assertAccess(user, project);
		return project;
	}
}
