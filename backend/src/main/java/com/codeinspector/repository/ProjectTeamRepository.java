package com.codeinspector.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.codeinspector.entity.ProjectTeam;

public interface ProjectTeamRepository extends JpaRepository<ProjectTeam, Long> {

	List<ProjectTeam> findByProjectId(Long projectId);

	List<ProjectTeam> findByTeamId(Long teamId);

	boolean existsByProjectIdAndTeamId(Long projectId, Long teamId);

	void deleteByProjectId(Long projectId);

	void deleteByTeamId(Long teamId);
}
