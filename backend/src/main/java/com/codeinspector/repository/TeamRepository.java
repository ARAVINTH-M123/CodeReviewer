package com.codeinspector.repository;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.codeinspector.entity.Team;
import com.codeinspector.entity.TeamStatus;

public interface TeamRepository extends JpaRepository<Team, Long> {

	Optional<Team> findByNameIgnoreCase(String name);

	Page<Team> findByNameContainingIgnoreCase(String name, Pageable pageable);

	@Query("select t from Team t where lower(t.name) like lower(concat('%', :q, '%'))"
			+ " or lower(coalesce(t.description, '')) like lower(concat('%', :q, '%'))")
	Page<Team> search(@Param("q") String q, Pageable pageable);

	@EntityGraph(attributePaths = {"leadUser"})
	Optional<Team> findWithLeadById(Long id);

	long countByLeadUserId(Long leadUserId);

	List<Team> findByLeadUserId(Long leadUserId);

	List<Team> findByStatusOrderByNameAsc(TeamStatus status);

	@Query("""
			select coalesce(avg(c.latestQualityScore), 0) from Commit c, ProjectTeam pt
			where c.repository = pt.project.repository and pt.team.id = :teamId
			and c.latestQualityScore is not null
			""")
	BigDecimal averageQualityScoreByTeam(@Param("teamId") Long teamId);

	@Query("""
			select count(c) from Commit c, ProjectTeam pt
			where c.repository = pt.project.repository and pt.team.id = :teamId
			""")
	long countCommitsByTeam(@Param("teamId") Long teamId);

	@Query("""
			select count(i) from Issue i, ProjectTeam pt
			where i.review.project = pt.project and pt.team.id = :teamId
			and i.resolutionStatus in ('OPEN', 'MARKED_FIXED')
			""")
	long countOpenFindingsByTeam(@Param("teamId") Long teamId);

	@Query("""
			select count(i) from Issue i, ProjectTeam pt
			where i.review.project = pt.project and pt.team.id = :teamId
			and i.severity = 'CRITICAL'
			and i.resolutionStatus in ('OPEN', 'MARKED_FIXED')
			""")
	long countCriticalOpenFindingsByTeam(@Param("teamId") Long teamId);
}
