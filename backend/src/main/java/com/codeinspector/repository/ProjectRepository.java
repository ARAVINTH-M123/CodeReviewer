package com.codeinspector.repository;

import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.codeinspector.entity.GitRepository;
import com.codeinspector.entity.Project;
import com.codeinspector.entity.ProjectStatus;

public interface ProjectRepository extends JpaRepository<Project, Long> {

	Optional<Project> findByNameIgnoreCase(String name);

	Optional<Project> findByRepositoryId(Long repositoryId);

	Page<Project> findByNameContainingIgnoreCase(String name, Pageable pageable);

	@EntityGraph(attributePaths = {"repository", "createdBy"})
	Optional<Project> findWithDetailsById(Long id);

	@Query("select p from Project p left join fetch p.repository where lower(p.name) like lower(concat('%', :q, '%'))")
	Page<Project> searchWithRepository(@Param("q") String q, Pageable pageable);

	@EntityGraph(attributePaths = {"repository"})
	Page<Project> findByStatus(ProjectStatus status, Pageable pageable);

	long countByStatus(ProjectStatus status);
}
