package com.codeinspector.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.codeinspector.entity.FindingResolution;

public interface FindingResolutionRepository extends JpaRepository<FindingResolution, Long> {

	List<FindingResolution> findByIssueIdOrderByCreatedAtAsc(Long issueId);

	long countByActorIdAndActionIn(Long actorId, List<com.codeinspector.entity.ResolutionAction> actions);
}
