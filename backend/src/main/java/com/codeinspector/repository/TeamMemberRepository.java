package com.codeinspector.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.codeinspector.entity.TeamMember;

public interface TeamMemberRepository extends JpaRepository<TeamMember, Long> {

	Optional<TeamMember> findByTeamIdAndUserId(Long teamId, Long userId);

	boolean existsByTeamIdAndUserId(Long teamId, Long userId);

	List<TeamMember> findByTeamId(Long teamId);

	List<TeamMember> findByUserId(Long userId);

	void deleteByTeamIdAndUserId(Long teamId, Long userId);

	@Query("select distinct tm.team.id from TeamMember tm where tm.user.id = :userId")
	List<Long> findTeamIdsByUserId(@Param("userId") Long userId);

	long countByTeamId(Long teamId);
}
