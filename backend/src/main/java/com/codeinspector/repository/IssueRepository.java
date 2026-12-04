package com.codeinspector.repository;

import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.codeinspector.entity.Issue;
import com.codeinspector.entity.IssueSeverity;

public interface IssueRepository extends JpaRepository<Issue, Long> {

        List<Issue> findByReviewId(Long reviewId);

        long countByReviewId(Long reviewId);

        long countByReviewIdAndSeverity(Long reviewId, IssueSeverity severity);

        void deleteByReviewId(Long reviewId);

        /**
         * Paginated finding search across projects. All filters are optional.
         */
        @Query("""
                        select distinct i from Issue i
                        join i.review r
                        left join r.project p
                        left join r.commit c
                        where (:projectId is null or p.id = :projectId)
                        and (:severity is null or i.severity = :severity)
                        and (:category is null or i.category = :category)
                        and (:resolutionStatus is null or i.resolutionStatus = :resolutionStatus)
                        and (:search = '' or lower(i.title) like lower(concat('%', :search, '%'))
                                or lower(i.filePath) like lower(concat('%', :search, '%'))
                                or lower(i.ruleKey) like lower(concat('%', :search, '%')))
                        and (:authorLogin = '' or lower(c.authorLogin) = lower(:authorLogin)
                                or lower(c.authorName) = lower(:authorLogin)
                                or lower(coalesce(c.authorEmail, '')) = lower(:authorLogin))
                        """)
        Page<Issue> searchFindings(
                        @Param("projectId") Long projectId,
                        @Param("severity") IssueSeverity severity,
                        @Param("category") com.codeinspector.entity.IssueCategory category,
                        @Param("resolutionStatus") com.codeinspector.entity.FindingResolutionStatus resolutionStatus,
                        @Param("search") String search,
                        @Param("authorLogin") String authorLogin,
                        Pageable pageable);

        /**
         * Findings visible to an employee: findings on commits authored by the
         * user's GitHub identity, restricted to projects the user's teams are
         * assigned to.
         */
        @Query("""
                        select distinct i from Issue i
                        join i.review r
                        join r.project p
                        join r.commit c
                        where (:projectId is null or p.id = :projectId)
                        and (:severity is null or i.severity = :severity)
                        and (:category is null or i.category = :category)
                        and (:resolutionStatus is null or i.resolutionStatus = :resolutionStatus)
                        and (:search = '' or lower(i.title) like lower(concat('%', :search, '%'))
                                or lower(i.filePath) like lower(concat('%', :search, '%'))
                                or lower(i.ruleKey) like lower(concat('%', :search, '%')))
                        and (lower(coalesce(c.authorLogin, '')) = lower(:identityLogin)
                                or lower(coalesce(c.authorName, '')) = lower(:identityLogin)
                                or lower(coalesce(c.authorEmail, '')) = lower(:identityEmail))
                        and exists (
                                select 1 from ProjectTeam pt
                                join TeamMember tm on tm.team = pt.team
                                where pt.project = p and tm.user.id = :userId
                        )
                        """)
        Page<Issue> searchFindingsForEmployee(
                        @Param("userId") Long userId,
                        @Param("identityLogin") String identityLogin,
                        @Param("identityEmail") String identityEmail,
                        @Param("projectId") Long projectId,
                        @Param("severity") IssueSeverity severity,
                        @Param("category") com.codeinspector.entity.IssueCategory category,
                        @Param("resolutionStatus") com.codeinspector.entity.FindingResolutionStatus resolutionStatus,
                        @Param("search") String search,
                        Pageable pageable);

        @EntityGraph(attributePaths = {"review", "review.repository", "review.commit", "resolvedBy"})
        java.util.Optional<Issue> findWithDetailsById(Long id);

        long countByResolutionStatus(com.codeinspector.entity.FindingResolutionStatus resolutionStatus);

        @Query("""
                        select count(i) from Issue i
                        join i.review r
                        where r.project.id = :projectId and i.resolutionStatus <> 'DISMISSED'
                        """)
        long countByProjectId(@Param("projectId") Long projectId);

        @Query("""
                        select count(i) from Issue i
                        join i.review r
                        where r.project.id = :projectId and i.severity = :severity
                        and i.resolutionStatus in ('OPEN', 'MARKED_FIXED')
                        """)
        long countOpenByProjectIdAndSeverity(@Param("projectId") Long projectId, @Param("severity") IssueSeverity severity);

        @Query("""
                        select count(i) from Issue i
                        join i.review r
                        where r.project.id = :projectId and i.category = :category
                        and i.resolutionStatus in ('OPEN', 'MARKED_FIXED')
                        """)
        long countOpenByProjectIdAndCategory(@Param("projectId") Long projectId,
                        @Param("category") com.codeinspector.entity.IssueCategory category);

        @Query("""
                        select count(i) from Issue i
                        join i.review r
                        where r.project.id = :projectId and i.resolutionStatus = :resolutionStatus
                        """)
        long countByProjectIdAndResolutionStatus(@Param("projectId") Long projectId,
                        @Param("resolutionStatus") com.codeinspector.entity.FindingResolutionStatus resolutionStatus);

        @Query("""
                        select i.filePath as filePath, count(i) as total,
                                sum(case when i.severity = 'CRITICAL' then 1 else 0 end) as critical,
                                sum(case when i.severity = 'HIGH' then 1 else 0 end) as high
                        from Issue i
                        join i.review r
                        where (:projectId is null or r.project.id = :projectId)
                        and i.resolutionStatus in ('OPEN', 'MARKED_FIXED')
                        group by i.filePath
                        order by count(i) desc
                        """)
        List<Object[]> findMostProblematicFiles(@Param("projectId") Long projectId, Pageable pageable);

        @Query("""
                        select i.severity, count(i) from Issue i
                        join i.review r
                        where (:projectId is null or r.project.id = :projectId)
                        group by i.severity
                        """)
        List<Object[]> countGroupBySeverity(@Param("projectId") Long projectId);

        @Query("""
                        select i.category, count(i) from Issue i
                        join i.review r
                        where (:projectId is null or r.project.id = :projectId)
                        group by i.category
                        """)
        List<Object[]> countGroupByCategory(@Param("projectId") Long projectId);

        @Query("""
                        select coalesce(sum(i.remediationMinutes), 0) from Issue i
                        join i.review r
                        where r.project.id = :projectId
                        and i.resolutionStatus in ('OPEN', 'MARKED_FIXED')
                        """)
        long sumOpenRemediationMinutesByProject(@Param("projectId") Long projectId);

        @Query("""
                        select coalesce(sum(i.remediationMinutes), 0) from Issue i
                        join i.review r
                        where i.resolutionStatus in ('OPEN', 'MARKED_FIXED')
                        """)
        long sumOpenRemediationMinutes();

        /**
         * Findings of previous analysis runs for the same repository, file and
         * rule that are still waiting for verification.
         */
        @Query("""
                        select i from Issue i
                        join fetch i.review r
                        where r.repository.id = :repositoryId
                        and r.id <> :currentReviewId
                        and i.filePath in :filePaths
                        and i.resolutionStatus = 'MARKED_FIXED'
                        """)
        List<Issue> findMarkedFixedByRepositoryAndFiles(@Param("repositoryId") Long repositoryId,
                        @Param("currentReviewId") Long currentReviewId,
                        @Param("filePaths") java.util.Collection<String> filePaths);

        @Query("""
                        select i from Issue i
                        join i.review r
                        where r.repository.id = :repositoryId
                        and r.commit.id is not null
                        and r.id <> :currentReviewId
                        and i.filePath = :filePath
                        and i.ruleKey = :ruleKey
                        and i.resolutionStatus = 'MARKED_FIXED'
                        """)
        List<Issue> findMarkedFixedForRule(@Param("repositoryId") Long repositoryId,
                        @Param("currentReviewId") Long currentReviewId,
                        @Param("filePath") String filePath,
                        @Param("ruleKey") String ruleKey);

        @Query("""
                        select count(i) from Issue i
                        join i.review r
                        where i.severity in ('CRITICAL')
                        and r.project.id = :projectId
                        and i.resolutionStatus in ('OPEN', 'MARKED_FIXED')
                        """)
        long countCriticalOpenByProjectId(@Param("projectId") Long projectId);

	@Query("""
			select distinct i from Issue i
			join fetch i.review r
			where i.category = 'SECURITY'
			and (:projectId is null or r.project.id = :projectId)
			and r.triggeredAt >= :from
			""")
	List<Issue> findSecuritySince(@Param("projectId") Long projectId, @Param("from") java.time.Instant from);

	@Query("""
			select count(i) from Issue i
			join i.review r
			left join r.commit c
			where lower(coalesce(c.authorLogin, c.authorName, '')) = lower(:login)
			or lower(coalesce(c.authorEmail, '')) = lower(:email)
			or lower(coalesce(c.authorName, '')) = lower(:name)
			""")
	long countFindingsByAuthor(@Param("login") String login, @Param("email") String email, @Param("name") String name);
}
