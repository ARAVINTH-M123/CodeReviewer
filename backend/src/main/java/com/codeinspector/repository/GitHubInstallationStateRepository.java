package com.codeinspector.repository;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.codeinspector.entity.GitHubInstallationState;

import jakarta.persistence.LockModeType;

public interface GitHubInstallationStateRepository extends JpaRepository<GitHubInstallationState, Long> {

	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("select state from GitHubInstallationState state where state.stateHash = :stateHash")
	Optional<GitHubInstallationState> findByStateHashForUpdate(@Param("stateHash") String stateHash);
}
