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

import com.codeinspector.entity.Commit;
import com.codeinspector.entity.GitRepository;

public interface CommitRepository extends JpaRepository<Commit, Long> {

	Optional<Commit> findByRepositoryIdAndCommitSha(Long repositoryId, String commitSha);

	@EntityGraph(attributePaths = {"repository"})
	Optional<Commit> findWithRepositoryById(Long id);

	Page<Commit> findAllByOrderByCommittedAtDesc(Pageable pageable);

	@Query("""
			select distinct c from Commit c
			join c.repository r
			join Project p on p.repository = r
			join ProjectTeam pt on pt.project = p
			join TeamMember tm on tm.team = pt.team
			where tm.user.id = :userId
			""")
	Page<Commit> findByUserProjects(@Param("userId") Long userId, Pageable pageable);

	@Query("select c from Commit c where lower(c.commitSha) like lower(concat('%', :sha, '%'))")
	List<Commit> searchBySha(@Param("sha") String sha);

	long countByRepositoryId(Long repositoryId);

	@Query("select count(c) from Commit c where c.repository in :repositories")
	long countByRepositories(@Param("repositories") List<GitRepository> repositories);

	@Query("""
			select count(distinct c) from Commit c
			join c.repository r
			join Project p on p.repository = r
			join ProjectTeam pt on pt.project = p
			join TeamMember tm on tm.team = pt.team
			where tm.user.id = :userId
			""")
	long countByUserProjects(@Param("userId") Long userId);

	@Query("select coalesce(avg(c.latestQualityScore), 0) from Commit c where c.repository.id = :repositoryId and c.latestQualityScore is not null")
	BigDecimal averageQualityScoreByRepository(@Param("repositoryId") Long repositoryId);

	@Query("""
			select c from Commit c
			where c.repository.id = :repositoryId
			and (lower(c.authorLogin) = lower(:login) or lower(c.authorName) = lower(:name) or lower(coalesce(c.authorEmail, '')) = lower(:email))
			""")
	List<Commit> findByRepositoryAndAuthor(@Param("repositoryId") Long repositoryId, @Param("login") String login,
			@Param("name") String name, @Param("email") String email);

	List<Commit> findTop5ByRepositoryIdOrderByCommittedAtDesc(Long repositoryId);

	long countByRepositoryIdAndLatestCriticality(Long repositoryId, String criticality);

	List<Commit> findByRepositoryIdOrderByCommittedAtDesc(Long repositoryId, Pageable pageable);

	@Query("select max(c.committedAt) from Commit c where c.repository.id = :repositoryId")
	Instant latestCommittedAt(@Param("repositoryId") Long repositoryId);

	/**
	 * Global commit history with filters (managers). All filters optional.
	 */
	@Query("""
			select distinct c from Commit c
			left join c.repository r
			left join Project p on p.repository = r
			left join ProjectTeam pt on pt.project = p
			left join Team t on pt.team = t
			where (:projectId is null or p.id = :projectId)
			and (:teamId is null or t.id = :teamId)
			and (:authorLogin = '' or lower(coalesce(c.authorLogin, c.authorName, c.authorEmail, '')) like lower(concat('%', :authorLogin, '%')))
			and (:severity is null or c.latestCriticality = :severity)
			and (:reviewStatus is null or c.latestStatus = :reviewStatus)
			and (:search = '' or lower(c.commitSha) like lower(concat('%', :search, '%'))
				or lower(coalesce(c.commitMessage, '')) like lower(concat('%', :search, '%'))
				or lower(coalesce(c.authorName, '')) like lower(concat('%', :search, '%')))
			and coalesce(c.committedAt, c.firstSeenAt) >= coalesce(:from, coalesce(c.committedAt, c.firstSeenAt))
			and coalesce(c.committedAt, c.firstSeenAt) <= coalesce(:to, coalesce(c.committedAt, c.firstSeenAt))
			""")
	org.springframework.data.domain.Page<Commit> searchCommits(
			@Param("projectId") Long projectId,
			@Param("teamId") Long teamId,
			@Param("authorLogin") String authorLogin,
			@Param("severity") String severity,
			@Param("reviewStatus") String reviewStatus,
			@Param("search") String search,
			@Param("from") java.time.Instant from,
			@Param("to") java.time.Instant to,
			org.springframework.data.domain.Pageable pageable);

	/**
	 * Commits authored by the logged-in employee, matched by GitHub login,
	 * email or name.
	 */
	@Query("""
			select c from Commit c
			left join c.repository r
			left join Project p on p.repository = r
			where (:projectId is null or p.id = :projectId)
			and (:reviewStatus is null or c.latestStatus = :reviewStatus)
			and (
				lower(coalesce(c.authorLogin, '')) = lower(:login)
				or lower(coalesce(c.authorLogin, '')) = lower(:email)
				or lower(coalesce(c.authorEmail, '')) = lower(:email)
				or lower(coalesce(c.authorName, '')) = lower(:name)
			)
			""")
	org.springframework.data.domain.Page<Commit> searchMyCommits(
			@Param("login") String login,
			@Param("email") String email,
			@Param("name") String name,
			@Param("projectId") Long projectId,
			@Param("reviewStatus") String reviewStatus,
			org.springframework.data.domain.Pageable pageable);

	@Query("""
			select c from Commit c
			where c.repository.id = :repositoryId
			and (:reviewStatus is null or c.latestStatus = :reviewStatus)
			and (:severity is null or c.latestCriticality = :severity)
			and (:search = '' or lower(c.commitSha) like lower(concat('%', :search, '%'))
				or lower(coalesce(c.commitMessage, '')) like lower(concat('%', :search, '%')))
			order by coalesce(c.committedAt, c.firstSeenAt) desc
			""")
	org.springframework.data.domain.Page<Commit> searchProjectCommits(
			@Param("repositoryId") Long repositoryId,
			@Param("reviewStatus") String reviewStatus,
			@Param("severity") String severity,
			@Param("search") String search,
			org.springframework.data.domain.Pageable pageable);

	@Query("""
			select count(c) from Commit c
			where lower(coalesce(c.authorLogin, c.authorName, '')) = lower(:login)
			or lower(coalesce(c.authorEmail, '')) = lower(:email)
			or lower(coalesce(c.authorName, '')) = lower(:name)
			""")
	long countByAuthorIdentity(@Param("login") String login, @Param("email") String email, @Param("name") String name);

	@Query("""
			select count(c) from Commit c
			where c.latestReviewId is not null
			and (lower(coalesce(c.authorLogin, c.authorName, '')) = lower(:login)
			or lower(coalesce(c.authorEmail, '')) = lower(:email)
			or lower(coalesce(c.authorName, '')) = lower(:name))
			""")
	long countAnalyzedByAuthor(@Param("login") String login, @Param("email") String email, @Param("name") String name);

	@Query("""
			select coalesce(avg(c.latestQualityScore), 0) from Commit c
			where c.latestQualityScore is not null
			and (lower(coalesce(c.authorLogin, c.authorName, '')) = lower(:login)
			or lower(coalesce(c.authorEmail, '')) = lower(:email)
			or lower(coalesce(c.authorName, '')) = lower(:name))
			""")
	java.math.BigDecimal averageQualityScoreByAuthor(@Param("login") String login, @Param("email") String email, @Param("name") String name);

}