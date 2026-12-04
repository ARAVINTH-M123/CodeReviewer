package com.codeinspector.repository;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.codeinspector.entity.PullRequest;

public interface PullRequestRepository extends JpaRepository<PullRequest, Long> {

	Optional<PullRequest> findByRepositoryIdAndPrNumber(Long repositoryId, int prNumber);
}
