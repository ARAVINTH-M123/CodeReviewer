package com.codeinspector.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.codeinspector.entity.Review;
import com.codeinspector.entity.ReviewAnalyzerStatus;

public interface ReviewAnalyzerStatusRepository extends JpaRepository<ReviewAnalyzerStatus, Long> {

	List<ReviewAnalyzerStatus> findByReviewId(Long reviewId);
}
