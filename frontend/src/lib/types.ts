/**
 * TypeScript types mirroring the Spring Boot API response structures.
 */

export type Role = "MANAGER" | "EMPLOYEE";

export interface UserDto {
  id: number;
  email: string;
  fullName: string;
  role: Role;
  githubLogin: string | null;
  mustChangePassword: boolean;
  enabled: boolean;
  createdAt: string;
}

export interface LoginResponse {
  token: string;
  tokenType: string;
  expiresInHours: number;
  user: UserDto;
}

export interface PagedResponse<T> {
  content: T[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
  last: boolean;
}

export type Severity = "CRITICAL" | "HIGH" | "MEDIUM" | "LOW";
export type Criticality = Severity | "NONE";
export type IssueCategory =
  | "SECURITY"
  | "BUG"
  | "PERFORMANCE"
  | "MAINTAINABILITY"
  | "STYLE"
  | "CODE_SMELL";
export type ResolutionStatus = "OPEN" | "MARKED_FIXED" | "RESOLVED" | "DISMISSED";
export type ReviewStatus = "PENDING" | "IN_PROGRESS" | "COMPLETED" | "FAILED";

export interface RepositoryResponseDto {
  id: number;
  githubOwner: string;
  githubRepositoryName: string;
  githubFullName: string;
  githubHtmlUrl: string;
  githubCloneUrl: string;
  defaultBranch: string;
  privateRepository: boolean;
  active: boolean;
  reviewCount: number;
  lastReviewedAt: string | null;
}

export interface TeamBriefDto {
  id: number;
  name: string;
}

export interface ProjectStatsDto {
  commitCount: number;
  analyzedCommits: number;
  totalFindings: number;
  openFindings: number;
  criticalFindings: number;
  securityFindings: number;
  avgQualityScore: number;
  technicalDebtMinutes: number;
  lastAnalyzedAt: string | null;
}

export interface ProjectDto {
  id: number;
  name: string;
  description: string | null;
  status: "ACTIVE" | "ARCHIVED";
  repository: RepositoryResponseDto | null;
  defaultBranch: string | null;
  autoAnalysis: boolean;
  teamCount: number;
  teams: TeamBriefDto[];
  createdBy: UserDto | null;
  createdAt: string;
  updatedAt: string;
  stats: ProjectStatsDto;
}

export interface ContributorDto {
  login: string | null;
  name: string | null;
  email: string | null;
  commitCount: number;
}

export interface AnalyzerStatusDto {
  reviewId: number;
  analyzer: string;
  status: "COMPLETED" | "SKIPPED_NO_FILES" | "SKIPPED_UNAVAILABLE" | "SKIPPED_DISABLED" | "FAILED";
  durationMs: number | null;
  message: string | null;
}

export interface RunSummaryDto {
  reviewId: number;
  status: ReviewStatus;
  triggeredSource: string;
  triggeredBy: string;
  triggeredAt: string;
  completedAt: string | null;
  qualityScore: number | null;
  totalIssues: number | null;
  criticalIssues: number | null;
  durationMs: number | null;
}

export interface CommitListItemDto {
  id: number;
  commitSha: string;
  commitMessage: string | null;
  authorName: string | null;
  authorLogin: string | null;
  projectId: number | null;
  projectName: string | null;
  repositoryFullName: string | null;
  branchName: string | null;
  committedAt: string | null;
  firstSeenAt: string;
  reviewStatus: ReviewStatus | null;
  qualityScore: number | null;
  criticality: Criticality | null;
  totalIssues: number | null;
  commitUrl: string | null;
}

export interface FindingListItemDto {
  id: number;
  title: string;
  severity: Severity;
  category: IssueCategory;
  resolutionStatus: ResolutionStatus;
  filePath: string;
  lineNumber: number;
  analyzer: string | null;
  ruleKey: string | null;
  projectId: number | null;
  projectName: string | null;
  commitId: number | null;
  commitSha: string | null;
  authorLogin: string | null;
  remediationMinutes: number | null;
  detectedAt: string;
}

export interface CommitDetailDto {
  id: number;
  commitSha: string;
  commitMessage: string | null;
  authorName: string | null;
  authorLogin: string | null;
  authorEmail: string | null;
  committedAt: string | null;
  firstSeenAt: string;
  branchName: string | null;
  commitUrl: string | null;
  projectId: number | null;
  projectName: string | null;
  repositoryFullName: string;
  repositoryUrl: string;
  latestReviewId: number | null;
  reviewStatus: ReviewStatus | null;
  triggeredSource: string | null;
  qualityScore: number | null;
  criticality: Criticality | null;
  totalIssues: number | null;
  criticalIssues: number | null;
  highIssues: number | null;
  mediumIssues: number | null;
  lowIssues: number | null;
  filesScanned: number | null;
  technicalDebtMinutes: number | null;
  analysisDurationMs: number | null;
  analyzerStatuses: AnalyzerStatusDto[];
  runs: RunSummaryDto[];
  findings: FindingListItemDto[];
}

export interface FindingCommentDto {
  id: number;
  author: UserDto;
  comment: string;
  createdAt: string;
}

export interface ResolutionHistoryDto {
  id: number;
  action: string;
  actor: UserDto | null;
  note: string | null;
  fixCommitSha: string | null;
  createdAt: string;
}

export interface FindingDetailDto extends Omit<FindingListItemDto, "detectedAt"> {
  confidence: string | null;
  endLineNumber: number | null;
  description: string;
  recommendation: string | null;
  codeSnippet: string | null;
  commitUrl: string | null;
  detectedAt: string;
  dismissedReason: string | null;
  fixCommitSha: string | null;
  resolvedBy: UserDto | null;
  resolvedAt: string | null;
  comments: FindingCommentDto[];
  resolutionHistory: ResolutionHistoryDto[];
}

export interface TeamMemberDto {
  userId: number;
  email: string;
  fullName: string;
  githubLogin: string | null;
  role: Role;
  joinedAt: string;
  isLead: boolean;
}

export interface TeamStatsDto {
  memberCount: number;
  projectCount: number;
  totalCommits: number;
  avgQualityScore: number;
  openFindings: number;
  criticalFindings: number;
}

export interface TeamDto {
  id: number;
  name: string;
  description: string | null;
  status: "ACTIVE" | "INACTIVE" | "ARCHIVED";
  leadUserId: number | null;
  leadName: string | null;
  memberCount: number;
  projectCount: number;
  avgQualityScore: number;
  createdAt: string;
}

export interface ActivityDto {
  timestamp: string;
  title: string;
  description: string;
  type: string;
}

export interface TeamProjectDto {
  projectId: number;
  name: string;
  status: string;
  repositoryFullName: string | null;
  avgQualityScore: number | null;
}

export interface TeamDetailDto {
  id: number;
  name: string;
  description: string | null;
  status: string;
  lead: UserDto | null;
  members: TeamMemberDto[];
  projects: TeamProjectDto[];
  stats: TeamStatsDto;
  recentActivities: ActivityDto[];
  createdAt: string;
  updatedAt: string;
}

export interface ProjectDetailDto {
  id: number;
  name: string;
  description: string | null;
  status: string;
  repository: RepositoryResponseDto | null;
  defaultBranch: string | null;
  autoAnalysis: boolean;
  teams: TeamBriefDto[];
  contributors: ContributorDto[];
  stats: ProjectStatsDto;
  recentCommits: CommitListItemDto[];
  analysisHistory: RunSummaryDto[];
}

export interface NotificationDto {
  id: number;
  type: string;
  title: string;
  body: string | null;
  link: string | null;
  readAt: string | null;
  createdAt: string;
}

export interface DashboardResponseDto {
  recentReviews: {
    id: number;
    repositoryName: string;
    repositoryFullName: string;
    branchName: string;
    commitSha: string;
    pusherName: string;
    status: string;
    triggeredAt: string;
    completedAt: string | null;
    qualityScore: number | null;
    issueCount: number;
  }[];
  averageQualityScore: number;
  connectedRepositoryCount: number;
  connectedRepositories: RepositoryResponseDto[];
  pendingReviewCount: number;
  recentActivity: ActivityDto[];
  totalTeams: number;
  totalEmployees: number;
  activeProjects: number;
  totalCommits: number;
  openCriticalFindings: number;
  technicalDebtMinutes: number;
  queuedJobs: number;
  runningJobs: number;
  failedJobs: number;
  recentCommits: CommitListItemDto[];
  teamQuality: {
    teamId: number;
    teamName: string;
    avgQualityScore: number;
    openFindings: number;
    criticalFindings: number;
  }[];
  projectsWithMostCriticalIssues: {
    projectId: number;
    projectName: string;
    criticalIssues: number;
    openIssues: number;
    avgQualityScore: number;
  }[];
}

export interface EmployeeDashboardDto {
  assignedProjectCount: number;
  myCommits: number;
  analyzedCommits: number;
  openIssues: number;
  criticalIssues: number;
  resolvedIssues: number;
  avgQualityScore: number;
  recentCommits: CommitListItemDto[];
  recentFindings: FindingListItemDto[];
  issuesRequiringAttention: FindingListItemDto[];
  unreadNotifications: number;
}

export interface SyncedRepositoryDto {
  id: number;
  installationId: number | null;
  fullName: string;
  owner: string;
  name: string;
  privateRepository: boolean;
  defaultBranch: string | null;
  htmlUrl: string;
  language: string | null;
  active: boolean;
  linkedProjectId: number | null;
  linkedProjectName: string | null;
  syncedAt: string;
}

export interface InstallationDto {
  id: number;
  accountGithubId: number | null;
  accountLogin: string;
  accountName: string | null;
  accountType: string | null;
  status: string;
  installedAt: string;
  lastSyncedAt: string | null;
  repositoryCount: number;
}

export interface GitHubStatusDto {
  mode: "GITHUB_APP" | "NONE";
  appConfigured: boolean;
  installationConfigured: boolean;
  installationCount: number;
  repositoryCount: number;
  appConfigurationUrl: string | null;
  installations: InstallationDto[];
}

export interface GitHubInstallationUrlDto {
  url: string;
  expiresAt: string;
}

export interface TrendPointDto {
  date: string;
  avgQualityScore: number | null;
  commits: number;
  findings: number;
}

export interface DebtTrendPointDto {
  date: string;
  debtMinutes: number;
}

export interface SecurityTrendPointDto {
  date: string;
  securityFindings: number;
}

export interface SeverityCountDto {
  severity: string;
  count: number;
}

export interface CategoryCountDto {
  category: string;
  count: number;
}

export interface ProjectComparisonDto {
  projectId: number;
  projectName: string;
  commitCount: number;
  analyzedCommits: number;
  avgQualityScore: number;
  totalFindings: number;
  criticalFindings: number;
  technicalDebtMinutes: number;
}

export interface TeamPerformanceDto {
  teamId: number;
  teamName: string;
  memberCount: number;
  projectCount: number;
  totalCommits: number;
  avgQualityScore: number;
  openFindings: number;
  criticalFindings: number;
}

export interface EmployeeContributionDto {
  userId: number;
  fullName: string;
  githubLogin: string | null;
  commitCount: number;
  findingsInOwnCommits: number;
  findingsMarkedFixed: number;
}

export interface ProblemFileDto {
  filePath: string;
  total: number;
  critical: number;
  high: number;
}

export interface ResolvedUnresolvedDto {
  open: number;
  markedFixed: number;
  resolved: number;
  dismissed: number;
  total: number;
}

export interface AuditLogDto {
  id: number;
  actor: string | null;
  action: string;
  entityType: string | null;
  entityId: number | null;
  details: string | null;
  createdAt: string;
}

export interface ApiErrorResponse {
  timestamp: string;
  status: number;
  error: string;
  message: string;
  path: string | null;
  details: string[] | null;
}
