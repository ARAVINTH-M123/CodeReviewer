package com.codeinspector.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.codeinspector.entity.GitRepository;

public interface GitRepositoryRepository extends JpaRepository<GitRepository, Long> {
	java.util.Optional<GitRepository> findByGithubFullName(String githubFullName);

	List<GitRepository> findAllByOrderByGithubOwnerAscGithubRepositoryNameAsc();

	long countByActiveTrue();

	java.util.List<GitRepository> findByInstallationId(Long installationId);
}