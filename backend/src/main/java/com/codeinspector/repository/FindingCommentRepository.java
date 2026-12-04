package com.codeinspector.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.codeinspector.entity.FindingComment;

public interface FindingCommentRepository extends JpaRepository<FindingComment, Long> {

	List<FindingComment> findByIssueIdOrderByCreatedAtAsc(Long issueId);
}
