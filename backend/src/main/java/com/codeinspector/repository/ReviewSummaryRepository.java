package com.codeinspector.repository;

import java.math.BigDecimal;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import com.codeinspector.entity.ReviewSummary;

public interface ReviewSummaryRepository extends JpaRepository<ReviewSummary, Long> {
	@Query("select coalesce(avg(rs.qualityScore), 0) from ReviewSummary rs")
	BigDecimal averageQualityScore();
}