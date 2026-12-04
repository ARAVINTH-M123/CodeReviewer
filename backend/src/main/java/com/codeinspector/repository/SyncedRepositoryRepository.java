package com.codeinspector.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.codeinspector.entity.SyncedRepository;

public interface SyncedRepositoryRepository extends JpaRepository<SyncedRepository, Long> {

	Optional<SyncedRepository> findByFullNameIgnoreCase(String fullName);

	Optional<SyncedRepository> findByInstallationIdAndGithubId(Long installationId, Long githubId);

	Optional<SyncedRepository> findByInstallationIdAndFullNameIgnoreCase(Long installationId, String fullName);

	Optional<SyncedRepository> findByIdAndInstallationInitiatedByIdAndActiveTrue(Long id, Long managerId);

	List<SyncedRepository> findByInstallationIdOrderByFullNameAsc(Long installationId);

	List<SyncedRepository> findByInstallationInitiatedByIdAndActiveTrueOrderByFullNameAsc(Long managerId);

	List<SyncedRepository> findByInstallationIdAndActiveTrue(Long installationId);

	void deleteByInstallationId(Long installationId);
}
