package com.codeinspector.repository;

import java.util.Collection;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.codeinspector.entity.GitHubInstallation;
import com.codeinspector.entity.InstallationStatus;

public interface GitHubInstallationRepository extends JpaRepository<GitHubInstallation, Long> {

	List<GitHubInstallation> findByStatusOrderByIdAsc(InstallationStatus status);

	List<GitHubInstallation> findByInitiatedByIdAndStatusInOrderByIdAsc(Long managerId,
			Collection<InstallationStatus> statuses);

	long countByStatus(InstallationStatus status);
}
