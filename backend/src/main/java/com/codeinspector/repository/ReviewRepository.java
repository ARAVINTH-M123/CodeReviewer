package com.codeinspector.repository;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.codeinspector.entity.Review;
import com.codeinspector.entity.ReviewStatus;

public interface ReviewRepository extends JpaRepository<Review, Long> {
	@EntityGraph(attributePaths = {"repository", "summary"})
	List<Review> findTop10ByOrderByTriggeredAtDesc();

	@EntityGraph(attributePaths = {"repository", "summary"})
	List<Review> findAllByOrderByTriggeredAtDesc();

	@EntityGraph(attributePaths = {"repository", "summary", "issues"})
	Optional<Review> findById(Long id);

	@EntityGraph(attributePaths = {"repository", "repository.installation", "summary", "project", "commit", "pullRequest"})
	Optional<Review> findWithDetailsById(Long id);

	@Query("select r from Review r where r.project.id in :projectIds order by r.triggeredAt desc")
	List<Review> findTop10ByProjectIdInOrderByTriggeredAtDesc(@Param("projectIds") List<Long> projectIds, Pageable pageable);

	List<Review> findByCommitIdOrderByTriggeredAtDesc(Long commitId);

	long countByStatus(ReviewStatus status);

	@Query("select coalesce(avg(rs.qualityScore), 0) from ReviewSummary rs")
	BigDecimal averageQualityScore();

	// ------------------------------------------------------------------
	// Paginated commit/analysis queries used by the dashboard APIs.
	// ------------------------------------------------------------------

	@Query("""
			select distinct r from Review r
			join r.repository repo
			left join fetch r.summary
			where (:projectId is null or r.project.id = :projectId)
			and (:status is null or r.status = :status)
			and (:search is null or lower(r.commitSha) like lower(concat('%', :search, '%'))
				or lower(r.pusherLogin) like lower(concat('%', :search, '%')))
			and (:from is null or r.triggeredAt >= :from)
			and (:to is null or r.triggeredAt <= :to)
			""")
	Page<Review> searchReviews(
			@Param("projectId") Long projectId,
			@Param("status") ReviewStatus status,
			@Param("search") String search,
			@Param("from") Instant from,
			@Param("to") Instant to,
			Pageable pageable);

	@Query("""
			select distinct r from Review r
			join r.repository repo
			join Project p on p = r.project
			join ProjectTeam pt on pt.project = p
			join TeamMember tm on tm.team = pt.team
			left join fetch r.summary
			where tm.user.id = :userId
			""")
	Page<Review> findByUserProjects(@Param("userId") Long userId, Pageable pageable);

	List<Review> findTop5ByProjectIdOrderByTriggeredAtDesc(Long projectId);

	List<Review> findByProjectIdOrderByTriggeredAtDesc(Long projectId, Pageable pageable);

	List<Review> findByProjectIdAndCommitIdOrderByTriggeredAtDesc(Long projectId, Long commitId);

	@Query("select max(r.completedAt) from Review r where r.project.id = :projectId and r.status = 'COMPLETED'")
	Instant latestCompletedAtByProject(@Param("projectId") Long projectId);

	@Query("""
			select r from Review r
			where r.project.id = :projectId
			and r.commit.commitSha = :sha
			order by r.id desc
			""")
	List<Review> findLatestByProjectAndSha(@Param("projectId") Long projectId, @Param("sha") String sha);

	@Query("""
			select distinct r from Review r
			left join fetch r.summary
			where r.status = 'COMPLETED'
			and (:projectId is null or r.project.id = :projectId)
			and r.triggeredAt >= :from
			order by r.triggeredAt asc
			""")
	List<Review> findCompletedSince(@Param("projectId") Long projectId, @Param("from") Instant from);
}
