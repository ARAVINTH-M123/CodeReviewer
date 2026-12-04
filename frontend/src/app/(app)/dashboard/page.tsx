"use client";

import { useCallback, useEffect, useState } from "react";
import Link from "next/link";
import { Card, CardContent, CardHeader, CardTitle } from "@/components/ui/card";
import { Badge } from "@/components/ui/badge";
import { StatCard } from "@/components/stat-card";
import { ScoreBadge } from "@/components/score-badge";
import { SeverityBadge } from "@/components/severity-badge";
import { CommitsTable } from "@/components/commits-table";
import { LoadingSpinner, ErrorState, EmptyState } from "@/components/states";
import { api } from "@/lib/api";
import { formatRelative, formatMinutes } from "@/lib/format";
import type { DashboardResponseDto } from "@/lib/types";
import {
  Activity,
  AlertOctagon,
  Cpu,
  FolderGit2,
  GitCommitHorizontal,
  Gauge,
  Timer,
  TrendingUp,
  Users,
  UsersRound,
  ListChecks,
} from "lucide-react";

export default function ManagerDashboardPage() {
  const [data, setData] = useState<DashboardResponseDto | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  const load = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const result = await api.get<DashboardResponseDto>("/api/dashboard");
      setData(result);
    } catch (exception) {
      setError(exception instanceof Error ? exception.message : "Failed to load the dashboard");
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    load();
  }, [load]);

  if (loading && !data) return <LoadingSpinner label="Loading overview…" />;
  if (error && !data) return <ErrorState description={error} onRetry={load} />;
  if (!data) return null;

  return (
    <div className="space-y-6">
      <div>
        <h1 className="text-2xl font-semibold tracking-tight">Overview</h1>
        <p className="text-sm text-muted-foreground">
          Organization-wide code quality and analysis status.
        </p>
      </div>

      {/* Summary cards */}
      <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-3 xl:grid-cols-6">
        <StatCard title="Teams" value={data.totalTeams} icon={UsersRound} />
        <StatCard title="Employees" value={data.totalEmployees} icon={Users} />
        <StatCard title="Active Projects" value={data.activeProjects} icon={FolderGit2} />
        <StatCard title="Commits Analyzed" value={data.totalCommits} icon={GitCommitHorizontal} />
        <StatCard
          title="Critical Issues"
          value={data.openCriticalFindings}
          icon={AlertOctagon}
          tone={data.openCriticalFindings > 0 ? "danger" : "default"}
        />
        <StatCard
          title="Avg Quality Score"
          value={Number(data.averageQualityScore).toFixed(1)}
          icon={Gauge}
          hint={`Technical debt: ${formatMinutes(data.technicalDebtMinutes)}`}
        />
      </div>

      {/* Analysis processing status */}
      <Card>
        <CardHeader className="pb-2">
          <CardTitle className="flex items-center gap-2 text-sm font-medium text-muted-foreground">
            <Cpu className="h-4 w-4" />
            Analysis processing status
          </CardTitle>
        </CardHeader>
        <CardContent className="flex flex-wrap gap-6">
          <div>
            <p className="text-xs text-muted-foreground">Queued</p>
            <p className="text-xl font-semibold tabular-nums">{data.queuedJobs}</p>
          </div>
          <div>
            <p className="text-xs text-muted-foreground">Running</p>
            <p className="text-xl font-semibold tabular-nums">{data.runningJobs}</p>
          </div>
          <div>
            <p className="text-xs text-muted-foreground">Failed</p>
            <p className={`text-xl font-semibold tabular-nums ${data.failedJobs > 0 ? "text-red-400" : ""}`}>
              {data.failedJobs}
            </p>
          </div>
          <div>
            <p className="text-xs text-muted-foreground">Pending reviews</p>
            <p className="text-xl font-semibold tabular-nums">{data.pendingReviewCount}</p>
          </div>
        </CardContent>
      </Card>

      <div className="grid gap-4 lg:grid-cols-2">
        {/* Recent commits */}
        <Card>
          <CardHeader className="pb-2">
            <CardTitle className="text-sm font-medium text-muted-foreground">
              Recent commits
            </CardTitle>
          </CardHeader>
          <CardContent className="space-y-1">
            {data.recentCommits.length === 0 ? (
              <p className="py-6 text-center text-sm text-muted-foreground">
                No commits have been analyzed yet.
              </p>
            ) : (
              data.recentCommits.map((commit) => (
                <Link
                  key={commit.id}
                  href="/commits"
                  className="flex flex-wrap items-center gap-3 rounded-md px-2 py-2 text-sm hover:bg-muted/40"
                >
                  <span className="font-mono text-xs text-muted-foreground">
                    {commit.commitSha?.substring(0, 7)}
                  </span>
                  <span className="min-w-0 flex-1 truncate">{commit.commitMessage ?? "—"}</span>
                  <SeverityBadge severity={commit.criticality ?? "NONE"} />
                  <ScoreBadge score={commit.qualityScore} />
                </Link>
              ))
            )}
          </CardContent>
        </Card>

        {/* Projects with most critical issues */}
        <Card>
          <CardHeader className="pb-2">
            <CardTitle className="flex items-center gap-2 text-sm font-medium text-muted-foreground">
              <AlertOctagon className="h-4 w-4" />
              Projects with the most critical issues
            </CardTitle>
          </CardHeader>
          <CardContent className="space-y-1">
            {data.projectsWithMostCriticalIssues.length === 0 ? (
              <p className="py-6 text-center text-sm text-muted-foreground">
                No open critical issues. Nice.
              </p>
            ) : (
              data.projectsWithMostCriticalIssues.map((project) => (
                <Link
                  key={project.projectId}
                  href={`/projects/${project.projectId}`}
                  className="flex flex-wrap items-center gap-3 rounded-md px-2 py-2 text-sm hover:bg-muted/40"
                >
                  <span className="min-w-0 flex-1 truncate">{project.projectName}</span>
                  <Badge variant="destructive" className="tabular-nums">
                    {project.criticalIssues} critical
                  </Badge>
                  <span className="text-xs text-muted-foreground">
                    {project.openIssues} open
                  </span>
                  <ScoreBadge score={project.avgQualityScore} />
                </Link>
              ))
            )}
          </CardContent>
        </Card>

        {/* Team-wise quality */}
        <Card>
          <CardHeader className="pb-2">
            <CardTitle className="flex items-center gap-2 text-sm font-medium text-muted-foreground">
              <TrendingUp className="h-4 w-4" />
              Team-wise code quality
            </CardTitle>
          </CardHeader>
          <CardContent className="space-y-1">
            {data.teamQuality.length === 0 ? (
              <p className="py-6 text-center text-sm text-muted-foreground">No teams yet.</p>
            ) : (
              data.teamQuality.map((team) => (
                <Link
                  key={team.teamId}
                  href="/teams"
                  className="flex flex-wrap items-center gap-3 rounded-md px-2 py-2 text-sm hover:bg-muted/40"
                >
                  <span className="min-w-0 flex-1 truncate">{team.teamName}</span>
                  <span className="text-xs text-muted-foreground">
                    {team.openFindings} open · {team.criticalFindings} critical
                  </span>
                  <ScoreBadge score={team.avgQualityScore} />
                </Link>
              ))
            )}
          </CardContent>
        </Card>

        {/* Recent system activity */}
        <Card>
          <CardHeader className="pb-2">
            <CardTitle className="flex items-center gap-2 text-sm font-medium text-muted-foreground">
              <Activity className="h-4 w-4" />
              Recent activity
            </CardTitle>
          </CardHeader>
          <CardContent className="max-h-72 space-y-1 overflow-y-auto">
            {data.recentActivity.length === 0 ? (
              <EmptyState icon={ListChecks} title="No activity yet" />
            ) : (
              data.recentActivity.map((activity, index) => (
                <div key={index} className="rounded-md px-2 py-2 text-sm hover:bg-muted/40">
                  <div className="flex items-center justify-between gap-2">
                    <p className="truncate">{activity.title}</p>
                    <span className="shrink-0 text-xs text-muted-foreground">
                      {formatRelative(activity.timestamp)}
                    </span>
                  </div>
                  <p className="truncate text-xs text-muted-foreground">{activity.description}</p>
                </div>
              ))
            )}
          </CardContent>
        </Card>
      </div>

      {/* Recently analyzed repositories */}
      <Card>
        <CardHeader className="pb-2">
          <CardTitle className="text-sm font-medium text-muted-foreground">
            Recently analyzed repositories
          </CardTitle>
        </CardHeader>
        <CardContent>
          {data.connectedRepositories.length === 0 ? (
            <p className="py-6 text-center text-sm text-muted-foreground">
              No repositories are connected yet. Create a project and link a repository.
            </p>
          ) : (
            <div className="grid gap-2 sm:grid-cols-2 lg:grid-cols-3">
              {data.connectedRepositories.slice(0, 9).map((repository) => (
                <div
                  key={repository.id}
                  className="flex items-center justify-between gap-2 rounded-md border px-3 py-2"
                >
                  <div className="min-w-0">
                    <p className="truncate text-sm font-medium">{repository.githubFullName}</p>
                    <p className="text-xs text-muted-foreground">
                      {repository.reviewCount} commit{repository.reviewCount === 1 ? "" : "s"}
                    </p>
                  </div>
                  <Badge variant="outline">{repository.active ? "active" : "inactive"}</Badge>
                </div>
              ))}
            </div>
          )}
        </CardContent>
      </Card>

      {/* Full recent commit list */}
      <div>
        <h2 className="mb-2 text-sm font-medium text-muted-foreground">Latest commits</h2>
        <CommitsTable
          fetchPage={(page) => api.get("/api/commits", { page, size: 10 })}
          onRefresh={load}
        />
      </div>
    </div>
  );
}
