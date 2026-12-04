package com.codeinspector.service;

import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.codeinspector.audit.AuditService;
import com.codeinspector.dto.CommitListItemDto;
import com.codeinspector.dto.ContributorDto;
import com.codeinspector.dto.CreateProjectRequest;
import com.codeinspector.dto.ProjectDetailDto;
import com.codeinspector.dto.ProjectDto;
import com.codeinspector.dto.ProjectStatsDto;
import com.codeinspector.dto.RepositoryResponseDto;
import com.codeinspector.dto.TeamBriefDto;
import com.codeinspector.dto.UpdateProjectRequest;
import com.codeinspector.entity.AppUser;
import com.codeinspector.entity.Commit;
import com.codeinspector.entity.GitHubInstallation;
import com.codeinspector.entity.GitRepository;
import com.codeinspector.entity.Project;
import com.codeinspector.entity.ProjectStatus;
import com.codeinspector.entity.Review;
import com.codeinspector.entity.SyncedRepository;
import com.codeinspector.entity.Team;
import com.codeinspector.exception.ResourceNotFoundException;
import com.codeinspector.notification.NotificationService;
import com.codeinspector.repository.CommitRepository;
import com.codeinspector.repository.GitRepositoryRepository;
import com.codeinspector.repository.IssueRepository;
import com.codeinspector.repository.ProjectRepository;
import com.codeinspector.repository.ProjectTeamRepository;
import com.codeinspector.repository.ReviewRepository;
import com.codeinspector.repository.SyncedRepositoryRepository;
import com.codeinspector.repository.TeamRepository;

@Service
public class ProjectService {

        private final ProjectRepository projectRepository;
        private final ProjectTeamRepository projectTeamRepository;
        private final TeamRepository teamRepository;
        private final SyncedRepositoryRepository syncedRepositoryRepository;
        private final GitRepositoryRepository gitRepositoryRepository;
        private final CommitRepository commitRepository;
        private final ReviewRepository reviewRepository;
        private final IssueRepository issueRepository;
        private final ProjectAccessService projectAccessService;
        private final AuditService auditService;
        private final NotificationService notificationService;

        public ProjectService(ProjectRepository projectRepository, ProjectTeamRepository projectTeamRepository,
                        TeamRepository teamRepository, SyncedRepositoryRepository syncedRepositoryRepository,
                        GitRepositoryRepository gitRepositoryRepository, CommitRepository commitRepository,
                        ReviewRepository reviewRepository, IssueRepository issueRepository,
                        ProjectAccessService projectAccessService, AuditService auditService,
                        NotificationService notificationService) {
                this.projectRepository = projectRepository;
                this.projectTeamRepository = projectTeamRepository;
                this.teamRepository = teamRepository;
                this.syncedRepositoryRepository = syncedRepositoryRepository;
                this.gitRepositoryRepository = gitRepositoryRepository;
                this.commitRepository = commitRepository;
                this.reviewRepository = reviewRepository;
                this.issueRepository = issueRepository;
                this.projectAccessService = projectAccessService;
                this.auditService = auditService;
                this.notificationService = notificationService;
        }

        @Transactional(readOnly = true)
        public Page<ProjectDto> listProjects(AppUser user, String search, ProjectStatus status, Pageable pageable) {
                String query = search == null ? "" : search.trim();
                Page<Project> projects = query.isEmpty()
                                ? projectRepository.findAll(pageable)
                                : projectRepository.searchWithRepository(query, pageable);
                if (status != null) {
                        projects = new org.springframework.data.domain.PageImpl<>(
                                        projects.filter(p -> p.getStatus() == status).toList(),
                                        pageable,
                                        projects.getTotalElements());
                }
                if (!user.isManager()) {
                        List<Long> accessible = projectAccessService.accessibleProjectIds(user);
                        projects = new org.springframework.data.domain.PageImpl<>(
                                        projects.filter(p -> accessible.contains(p.getId())).toList(),
                                        pageable,
                                        projects.getTotalElements());
                }
                return projects.map(this::toDto);
        }

        @Transactional
        public ProjectDto createProject(AppUser actor, CreateProjectRequest request) {
                if (projectRepository.findByNameIgnoreCase(request.name()).isPresent()) {
                        throw new IllegalArgumentException("A project with this name already exists");
                }

                SyncedRepository synced = syncedRepositoryRepository
                                .findByIdAndInstallationInitiatedByIdAndActiveTrue(request.repositoryId(), actor.getId())
                                .orElseThrow(() -> new ResourceNotFoundException(
                                                "Repository not found in the synchronized GitHub repository list. "
                                                                + "Refresh the repository list and make sure the GitHub App can access it."));

                GitRepository repository = linkRepository(synced);
                Project project = Project.create(
                                request.name().trim(),
                                request.description(),
                                repository,
                                request.defaultBranch() == null || request.defaultBranch().isBlank()
                                                ? repository.getDefaultBranch()
                                                : request.defaultBranch(),
                                request.autoAnalysis() == null || request.autoAnalysis(),
                                actor);
                project = projectRepository.save(project);
                applyTeams(project, request.teamIds());

                auditService.record(actor, "PROJECT_CREATED", "PROJECT", project.getId(),
                                "name=" + project.getName() + "; repository=" + repository.getGithubFullName());
                notifyAssignedTeams(project, "New project assigned",
                                "Your team was assigned to project '" + project.getName() + "'.");
                return toDto(project);
        }

        @Transactional
        public ProjectDto updateProject(AppUser actor, Long projectId, UpdateProjectRequest request) {
                Project project = getProject(projectId);
                if (request.name() != null && !request.name().isBlank()) {
                        projectRepository.findByNameIgnoreCase(request.name())
                                        .filter(existing -> !existing.getId().equals(projectId))
                                        .ifPresent(existing -> {
                                                throw new IllegalArgumentException("A project with this name already exists");
                                        });
                        project.setName(request.name().trim());
                }
                if (request.description() != null) {
                        project.setDescription(request.description());
                }
                if (request.defaultBranch() != null) {
                        project.setDefaultBranch(request.defaultBranch().isBlank() ? null : request.defaultBranch());
                }
                if (request.autoAnalysis() != null) {
                        project.setAutoAnalysis(request.autoAnalysis());
                }
                if (request.status() != null) {
                        project.setStatus(parseStatus(request.status()));
                }
                project.setUpdatedAt(Instant.now());
                project = projectRepository.save(project);
                if (request.teamIds() != null) {
                        applyTeams(project, request.teamIds());
                }
                auditService.record(actor, "PROJECT_UPDATED", "PROJECT", projectId, null);
                notifyAssignedTeams(project, "Project updated",
                                "Project '" + project.getName() + "' was updated.");
                return toDto(project);
        }

        @Transactional
        public void deleteProject(AppUser actor, Long projectId) {
                Project project = getProject(projectId);
                auditService.record(actor, "PROJECT_DELETED", "PROJECT", projectId, "name=" + project.getName());

                projectTeamRepository.deleteByProjectId(projectId);
                projectRepository.deleteById(projectId);

                if (project.getRepository() != null) {
                        project.getRepository().setActive(false);
                        gitRepositoryRepository.save(project.getRepository());
                }
        }

        @Transactional(readOnly = true)
        public ProjectDetailDto getProjectDetail(AppUser user, Long projectId) {
                Project project = projectAccessService.getAccessibleProject(user, projectId);
                return toDetailDto(project);
        }

        @Transactional(readOnly = true)
        public ProjectStatsDto getStats(Project project) {
                Long projectId = project.getId();
                long commitCount = project.getRepository() == null ? 0
                                : commitRepository.countByRepositoryId(project.getRepository().getId());
                long analyzedCommits = commitRepository.findByRepositoryIdOrderByCommittedAtDesc(
                                project.getRepository() == null ? -1 : project.getRepository().getId(),
                                org.springframework.data.domain.PageRequest.of(0, 1000))
                                .stream().filter(c -> c.getLatestReviewId() != null).count();
                long totalFindings = issueRepository.countByProjectId(projectId);
                long openFindings = issueRepository.countByProjectIdAndResolutionStatus(projectId,
                                com.codeinspector.entity.FindingResolutionStatus.OPEN)
                                + issueRepository.countByProjectIdAndResolutionStatus(projectId,
                                                com.codeinspector.entity.FindingResolutionStatus.MARKED_FIXED);
                long criticalFindings = issueRepository.countOpenByProjectIdAndSeverity(projectId,
                                com.codeinspector.entity.IssueSeverity.CRITICAL);
                long securityFindings = issueRepository.countOpenByProjectIdAndCategory(projectId,
                                com.codeinspector.entity.IssueCategory.SECURITY);
                long debtMinutes = issueRepository.sumOpenRemediationMinutesByProject(projectId);
                java.math.BigDecimal avgQuality = project.getRepository() == null ? java.math.BigDecimal.ZERO
                                : commitRepository.averageQualityScoreByRepository(project.getRepository().getId());
                Instant lastAnalyzed = reviewRepository.latestCompletedAtByProject(projectId);

                return new ProjectStatsDto(commitCount, analyzedCommits, totalFindings, openFindings, criticalFindings,
                                securityFindings, avgQuality, debtMinutes, lastAnalyzed);
        }

        @Transactional(readOnly = true)
        public List<ContributorDto> getContributors(Project project) {
                if (project.getRepository() == null) {
                        return List.of();
                }
                Map<String, Long> counts = new LinkedHashMap<>();
                Map<String, Commit> samples = new LinkedHashMap<>();
                for (Commit commit : commitRepository
                                .findByRepositoryIdOrderByCommittedAtDesc(project.getRepository().getId(), Pageable.unpaged())) {
                        String key = commit.getAuthorLogin() != null ? commit.getAuthorLogin()
                                        : (commit.getAuthorName() != null ? commit.getAuthorName() : "unknown");
                        counts.merge(key, 1L, Long::sum);
                        samples.putIfAbsent(key, commit);
                }
                return counts.entrySet().stream()
                                .map(entry -> {
                                        Commit sample = samples.get(entry.getKey());
                                        return new ContributorDto(sample.getAuthorLogin(), sample.getAuthorName(),
                                                        sample.getAuthorEmail(), entry.getValue());
                                })
                                .sorted((a, b) -> Long.compare(b.commitCount(), a.commitCount()))
                                .toList();
        }

        public Project getProject(Long projectId) {
                return projectRepository.findById(projectId)
                                .orElseThrow(() -> new ResourceNotFoundException("Project not found with id: " + projectId));
        }

        @Transactional
        public GitRepository linkRepository(SyncedRepository synced) {
                GitRepository repository = gitRepositoryRepository.findByGithubFullName(synced.getFullName())
                                .orElseGet(() -> {
                                        GitRepository created = GitRepository.create(
                                                        synced.getOwner(),
                                                        synced.getName(),
                                                        synced.getFullName(),
                                                        synced.getHtmlUrl(),
                                                        synced.getCloneUrl(),
                                                        synced.getDefaultBranch() == null ? "main" : synced.getDefaultBranch(),
                                                        synced.isPrivateRepository());
                                        return gitRepositoryRepository.save(created);
                                });
                if (synced.getInstallation() != null) {
                        if (repository.getInstallation() != null
                                        && !repository.getInstallation().getId()
                                                        .equals(synced.getInstallation().getId())) {
                                throw new IllegalArgumentException(
                                                "This GitHub repository is already attached to another installation");
                        }
                        repository.setInstallation(synced.getInstallation());
                }
                repository.setActive(true);
                return gitRepositoryRepository.save(repository);
        }

        private void applyTeams(Project project, List<Long> teamIds) {
                projectTeamRepository.deleteByProjectId(project.getId());
                if (teamIds == null) {
                        return;
                }
                for (Long teamId : teamIds) {
                        Team team = teamRepository.findById(teamId)
                                        .orElseThrow(() -> new ResourceNotFoundException("Team not found with id: " + teamId));
                        projectTeamRepository.save(com.codeinspector.entity.ProjectTeam.create(project, team));
                }
        }

        private void notifyAssignedTeams(Project project, String title, String body) {
                projectTeamRepository.findByProjectId(project.getId()).forEach(pt ->
                                notificationService.notifyUser(pt.getTeam().getLeadUser(),
                                                com.codeinspector.entity.NotificationType.PROJECT_UPDATED, title, body, "/projects"));
        }

        private ProjectDto toDto(Project project) {
                List<TeamBriefDto> teams = projectTeamRepository.findByProjectId(project.getId()).stream()
                                .map(pt -> new TeamBriefDto(pt.getTeam().getId(), pt.getTeam().getName()))
                                .toList();
                return new ProjectDto(
                                project.getId(),
                                project.getName(),
                                project.getDescription(),
                                project.getStatus().name(),
                                toRepositoryDto(project.getRepository()),
                                project.getDefaultBranch(),
                                project.isAutoAnalysis(),
                                teams.size(),
                                teams,
                                project.getCreatedBy() == null ? null : AuthService.toDto(project.getCreatedBy()),
                                project.getCreatedAt(),
                                project.getUpdatedAt(),
                                getStats(project));
        }

        private ProjectDetailDto toDetailDto(Project project) {
                List<TeamBriefDto> teams = projectTeamRepository.findByProjectId(project.getId()).stream()
                                .map(pt -> new TeamBriefDto(pt.getTeam().getId(), pt.getTeam().getName()))
                                .toList();

                List<CommitListItemDto> recentCommits = project.getRepository() == null ? List.of()
                                : commitRepository.findTop5ByRepositoryIdOrderByCommittedAtDesc(project.getRepository().getId())
                                                .stream().map(commit -> toCommitListItem(commit, project)).toList();

                List<ProjectDetailDto.AnalysisRunDto> history = reviewRepository
                                .findByProjectIdOrderByTriggeredAtDesc(project.getId(),
                                                org.springframework.data.domain.PageRequest.of(0, 10))
                                .stream()
                                .map(review -> new ProjectDetailDto.AnalysisRunDto(
                                                review.getId(),
                                                review.getStatus().name(),
                                                review.getTriggeredSource().name(),
                                                review.getPusherLogin(),
                                                review.getTriggeredAt(),
                                                review.getCompletedAt(),
                                                review.getSummary() == null ? null : review.getSummary().getQualityScore(),
                                                review.getSummary() == null ? null : review.getSummary().getTotalIssues(),
                                                review.getSummary() == null ? null : review.getSummary().getCriticalIssues(),
                                                review.getAnalysisDurationMs()))
                                .toList();

                return new ProjectDetailDto(
                                project.getId(),
                                project.getName(),
                                project.getDescription(),
                                project.getStatus().name(),
                                toRepositoryDto(project.getRepository()),
                                project.getDefaultBranch(),
                                project.isAutoAnalysis(),
                                teams,
                                getContributors(project),
                                getStats(project),
                                recentCommits,
                                history);
        }

        private CommitListItemDto toCommitListItem(Commit commit, Project project) {
                return new CommitListItemDto(
                                commit.getId(),
                                commit.getCommitSha(),
                                commit.getCommitMessage(),
                                commit.getAuthorName(),
                                commit.getAuthorLogin(),
                                project == null ? null : project.getId(),
                                project == null ? null : project.getName(),
                                commit.getRepository().getGithubFullName(),
                                commit.getBranchName(),
                                commit.getCommittedAt(),
                                commit.getFirstSeenAt(),
                                commit.getLatestStatus(),
                                commit.getLatestQualityScore(),
                                commit.getLatestCriticality(),
                                commit.getLatestTotalIssues(),
                                commit.getCommitUrl());
        }

        private RepositoryResponseDto toRepositoryDto(GitRepository repository) {
                if (repository == null) {
                        return null;
                }
                return new RepositoryResponseDto(
                                repository.getId(),
                                repository.getGithubOwner(),
                                repository.getGithubRepositoryName(),
                                repository.getGithubFullName(),
                                repository.getGithubHtmlUrl(),
                                repository.getGithubCloneUrl(),
                                repository.getDefaultBranch(),
                                repository.isPrivateRepository(),
                                repository.isActive(),
                                0,
                                null);
        }

        private ProjectStatus parseStatus(String status) {
                try {
                        return ProjectStatus.valueOf(status.toUpperCase());
                } catch (IllegalArgumentException exception) {
                        throw new IllegalArgumentException("Invalid project status: " + status);
                }
        }
}
