package com.codeinspector.service;

import java.time.Instant;
import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.codeinspector.audit.AuditService;
import com.codeinspector.dto.ActivityDto;
import com.codeinspector.dto.CreateTeamRequest;
import com.codeinspector.dto.TeamDetailDto;
import com.codeinspector.dto.TeamDto;
import com.codeinspector.dto.TeamMemberDto;
import com.codeinspector.dto.TeamProjectDto;
import com.codeinspector.dto.TeamStatsDto;
import com.codeinspector.dto.UpdateTeamRequest;
import com.codeinspector.dto.UserDto;
import com.codeinspector.entity.AppUser;
import com.codeinspector.entity.Review;
import com.codeinspector.entity.Team;
import com.codeinspector.entity.TeamMember;
import com.codeinspector.entity.TeamStatus;
import com.codeinspector.exception.ResourceNotFoundException;
import com.codeinspector.notification.NotificationService;
import com.codeinspector.repository.AppUserRepository;
import com.codeinspector.repository.ProjectRepository;
import com.codeinspector.repository.ProjectTeamRepository;
import com.codeinspector.repository.ReviewRepository;
import com.codeinspector.repository.TeamMemberRepository;
import com.codeinspector.repository.TeamRepository;

@Service
public class TeamService {

        private final TeamRepository teamRepository;
        private final TeamMemberRepository teamMemberRepository;
        private final ProjectTeamRepository projectTeamRepository;
        private final ProjectRepository projectRepository;
        private final ReviewRepository reviewRepository;
        private final AppUserRepository appUserRepository;
        private final AuditService auditService;
        private final NotificationService notificationService;

        public TeamService(TeamRepository teamRepository, TeamMemberRepository teamMemberRepository,
                        ProjectTeamRepository projectTeamRepository, ProjectRepository projectRepository,
                        ReviewRepository reviewRepository, AppUserRepository appUserRepository, AuditService auditService,
                        NotificationService notificationService) {
                this.teamRepository = teamRepository;
                this.teamMemberRepository = teamMemberRepository;
                this.projectTeamRepository = projectTeamRepository;
                this.projectRepository = projectRepository;
                this.reviewRepository = reviewRepository;
                this.appUserRepository = appUserRepository;
                this.auditService = auditService;
                this.notificationService = notificationService;
        }

        @Transactional(readOnly = true)
        public Page<TeamDto> listTeams(String search, TeamStatus status, Pageable pageable) {
                String query = search == null ? "" : search.trim();
                Page<Team> teams = query.isEmpty()
                                ? teamRepository.findAll(pageable)
                                : teamRepository.search(query, pageable);
                if (status != null) {
                        teams = new org.springframework.data.domain.PageImpl<>(
                                        teams.filter(t -> t.getStatus() == status).toList(),
                                        pageable,
                                        teams.getTotalElements());
                }
                return teams.map(this::toDto);
        }

        @Transactional
        public TeamDto createTeam(AppUser actor, CreateTeamRequest request) {
                if (teamRepository.findByNameIgnoreCase(request.name()).isPresent()) {
                        throw new IllegalArgumentException("A team with this name already exists");
                }
                Team team = Team.create(request.name().trim(), request.description());
                Team saved = teamRepository.save(team);
                auditService.record(actor, "TEAM_CREATED", "TEAM", saved.getId(), "name=" + saved.getName());
                return toDto(saved);
        }

        @Transactional
        public TeamDto updateTeam(AppUser actor, Long teamId, UpdateTeamRequest request) {
                Team team = getTeam(teamId);
                if (request.name() != null && !request.name().isBlank()) {
                        teamRepository.findByNameIgnoreCase(request.name())
                                        .filter(existing -> !existing.getId().equals(teamId))
                                        .ifPresent(existing -> {
                                                throw new IllegalArgumentException("A team with this name already exists");
                                        });
                        team.setName(request.name().trim());
                }
                if (request.description() != null) {
                        team.setDescription(request.description());
                }
                if (request.status() != null) {
                        team.setStatus(parseStatus(request.status()));
                }
                team.setUpdatedAt(Instant.now());
                Team saved = teamRepository.save(team);
                auditService.record(actor, "TEAM_UPDATED", "TEAM", teamId, null);
                notifyTeamMembers(team, "Team updated",
                                "Team '" + saved.getName() + "' information was updated.");
                return toDto(saved);
        }

        @Transactional
        public void deleteTeam(AppUser actor, Long teamId) {
                Team team = getTeam(teamId);
                auditService.record(actor, "TEAM_DELETED", "TEAM", teamId, "name=" + team.getName());
                projectTeamRepository.deleteByTeamId(teamId);
                teamMemberRepository.deleteAll(teamMemberRepository.findByTeamId(teamId));
                teamRepository.delete(team);
        }

        @Transactional(readOnly = true)
        public TeamDetailDto getTeamDetail(Long teamId) {
                Team team = teamRepository.findWithLeadById(teamId)
                                .orElseThrow(() -> new ResourceNotFoundException("Team not found with id: " + teamId));

                List<TeamMemberDto> members = teamMemberRepository.findByTeamId(teamId).stream()
                                .map(member -> toMemberDto(member, team))
                                .toList();

                List<TeamProjectDto> projects = projectTeamRepository.findByTeamId(teamId).stream()
                                .map(pt -> projectRepository.findById(pt.getProject().getId()).orElse(null))
                                .filter(java.util.Objects::nonNull)
                                .map(project -> new TeamProjectDto(
                                                project.getId(),
                                                project.getName(),
                                                project.getStatus().name(),
                                                project.getRepository() == null ? null : project.getRepository().getGithubFullName(),
                                                null))
                                .toList();

                return new TeamDetailDto(
                                team.getId(),
                                team.getName(),
                                team.getDescription(),
                                team.getStatus().name(),
                                team.getLeadUser() == null ? null : AuthService.toDto(team.getLeadUser()),
                                members,
                                projects,
                                getStats(teamId),
                                getRecentActivities(teamId),
                                team.getCreatedAt(),
                                team.getUpdatedAt());
        }

        @Transactional(readOnly = true)
        public TeamStatsDto getStats(Long teamId) {
                long memberCount = teamMemberRepository.countByTeamId(teamId);
                long projectCount = projectTeamRepository.findByTeamId(teamId).size();
                return new TeamStatsDto(
                                memberCount,
                                projectCount,
                                teamRepository.countCommitsByTeam(teamId),
                                teamRepository.averageQualityScoreByTeam(teamId),
                                teamRepository.countOpenFindingsByTeam(teamId),
                                teamRepository.countCriticalOpenFindingsByTeam(teamId));
        }

        @Transactional
        public TeamDto addMember(AppUser actor, Long teamId, Long userId) {
                Team team = getTeam(teamId);
                AppUser user = getUser(userId);
                if (teamMemberRepository.existsByTeamIdAndUserId(teamId, userId)) {
                        throw new IllegalArgumentException("User is already a member of this team");
                }
                teamMemberRepository.save(TeamMember.create(team, user));
                auditService.record(actor, "TEAM_MEMBER_ADDED", "TEAM", teamId, "userId=" + userId);
                notificationService.notifyUser(user, com.codeinspector.entity.NotificationType.TEAM_MEMBERSHIP_CHANGED,
                                "Added to team", "You were added to team '" + team.getName() + "'.", "/teams");
                return toDto(team);
        }

        @Transactional
        public TeamDto removeMember(AppUser actor, Long teamId, Long userId) {
                Team team = getTeam(teamId);
                if (team.getLeadUser() != null && team.getLeadUser().getId().equals(userId)) {
                        throw new IllegalArgumentException("Remove the team lead assignment before removing this member");
                }
                if (!teamMemberRepository.existsByTeamIdAndUserId(teamId, userId)) {
                        throw new IllegalArgumentException("User is not a member of this team");
                }
                teamMemberRepository.deleteByTeamIdAndUserId(teamId, userId);
                auditService.record(actor, "TEAM_MEMBER_REMOVED", "TEAM", teamId, "userId=" + userId);
                notificationService.notifyUser(getUser(userId), com.codeinspector.entity.NotificationType.TEAM_MEMBERSHIP_CHANGED,
                                "Removed from team", "You were removed from team '" + team.getName() + "'.", "/teams");
                return toDto(team);
        }

        @Transactional
        public TeamDto setLead(AppUser actor, Long teamId, Long userId) {
                Team team = getTeam(teamId);
                AppUser user = getUser(userId);
                if (!teamMemberRepository.existsByTeamIdAndUserId(teamId, userId)) {
                        throw new IllegalArgumentException("Team lead must be a member of the team");
                }
                team.setLeadUser(user);
                team.setUpdatedAt(Instant.now());
                Team saved = teamRepository.save(team);
                auditService.record(actor, "TEAM_LEAD_SET", "TEAM", teamId, "leadUserId=" + userId);
                return toDto(saved);
        }

        @Transactional(readOnly = true)
        public List<Team> teamsForUser(AppUser user) {
                return teamMemberRepository.findByUserId(user.getId()).stream()
                                .map(TeamMember::getTeam)
                                .toList();
        }

        private List<ActivityDto> getRecentActivities(Long teamId) {
                List<Long> projectIds = projectTeamRepository.findByTeamId(teamId).stream()
                                .map(pt -> pt.getProject().getId())
                                .toList();
                if (projectIds.isEmpty()) {
                        return List.of();
                }
                return reviewRepository
                                .findTop10ByProjectIdInOrderByTriggeredAtDesc(projectIds, PageRequest.of(0, 10)).stream()
                                .map(review -> new ActivityDto(
                                                review.getTriggeredAt(),
                                                "Commit analyzed in " + (review.getProject() == null ? "unknown project"
                                                                : review.getProject().getName()),
                                                "Commit " + review.getCommitSha().substring(0, Math.min(7, review.getCommitSha().length()))
                                                                + " by " + review.getPusherLogin(),
                                                review.getStatus().name()))
                                .toList();
        }

        private TeamDto toDto(Team team) {
                return new TeamDto(
                                team.getId(),
                                team.getName(),
                                team.getDescription(),
                                team.getStatus().name(),
                                team.getLeadUser() == null ? null : team.getLeadUser().getId(),
                                team.getLeadUser() == null ? null : team.getLeadUser().getFullName(),
                                teamMemberRepository.countByTeamId(team.getId()),
                                projectTeamRepository.findByTeamId(team.getId()).size(),
                                teamRepository.averageQualityScoreByTeam(team.getId()),
                                team.getCreatedAt());
        }

        private TeamMemberDto toMemberDto(TeamMember member, Team team) {
                AppUser user = member.getUser();
                return new TeamMemberDto(
                                user.getId(),
                                user.getEmail(),
                                user.getFullName(),
                                user.getGithubLogin(),
                                user.getRole().name(),
                                member.getCreatedAt(),
                                team.getLeadUser() != null && team.getLeadUser().getId().equals(user.getId()));
        }

        private Team getTeam(Long teamId) {
                return teamRepository.findById(teamId)
                                .orElseThrow(() -> new ResourceNotFoundException("Team not found with id: " + teamId));
        }

        private AppUser getUser(Long userId) {
                return appUserRepository.findById(userId)
                                .orElseThrow(() -> new ResourceNotFoundException("User not found with id: " + userId));
        }

        private void notifyTeamMembers(Team team, String title, String body) {
                teamMemberRepository.findByTeamId(team.getId()).forEach(member ->
                                notificationService.notifyUser(member.getUser(),
                                                com.codeinspector.entity.NotificationType.TEAM_MEMBERSHIP_CHANGED, title, body, "/teams"));
        }

        private TeamStatus parseStatus(String status) {
                try {
                        return TeamStatus.valueOf(status.toUpperCase());
                } catch (IllegalArgumentException exception) {
                        throw new IllegalArgumentException("Invalid team status: " + status);
                }
        }
}
