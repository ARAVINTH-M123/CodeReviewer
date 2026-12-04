package com.codeinspector.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.codeinspector.entity.AnalysisJob;
import com.codeinspector.entity.AnalysisJobStatus;

public interface AnalysisJobRepository extends JpaRepository<AnalysisJob, Long> {

	Optional<AnalysisJob> findById(Long id);

	List<AnalysisJob> findByStatusIn(List<AnalysisJobStatus> statuses);

	List<AnalysisJob> findTop10ByStatusOrderByQueuedAtDesc(AnalysisJobStatus status);

	long countByStatus(AnalysisJobStatus status);

	List<AnalysisJob> findByReviewIdOrderByQueuedAtDesc(Long reviewId);
}
