"use client";

import { useCallback, useEffect, useState } from "react";
import { useParams } from "next/navigation";
import Link from "next/link";
import { Card, CardContent, CardHeader, CardTitle } from "@/components/ui/card";
import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import { ScoreBadge } from "@/components/score-badge";
import { SeverityBadge } from "@/components/severity-badge";
import { CommitsTable } from "@/components/commits-table";
import { LoadingSpinner, ErrorState, EmptyState } from "@/components/states";
import { api } from "@/lib/api";
import { formatDateTime, formatMinutes, formatRelative, shortSha } from "@/lib/format";
import type { ProjectDetailDto } from "@/lib/types";
import { Pencil, ExternalLink, ShieldAlert, Timer, Users } from "lucide-react";

export default function ProjectDetailPage() {
  const params = useParams<{ id: string }>();
  const projectId = Number(params.id);
  const [detail, setDetail] = useState<ProjectDetailDto | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  const load = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const result = await api.get<ProjectDetailDto>(`/api/projects/${projectId}`);
      setDetail(result);
    } catch (exception) {
      setError(exception instanceof Error ? exception.message : "Failed to load the project");
    } finally {
      setLoading(false);
    }
  }, [projectId]);

  useEffect(() => {
    load();
  }, [load]);

  if (loading && !detail) return <LoadingSpinner label="Loading project…" />;
  if (error && !detail) return <ErrorState description={error} onRetry={load} />;
  if (!detail) return null;

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-start justify-between gap-3">
        <div>
          <div className="flex items-center gap-2 text-sm text-muted-foreground">
            <Link href="/projects" className="hover:text-foreground">
              Projects
            </Link>
            <span>/</span>
          </div>
          <h1 className="text-2xl font-semibold tracking-tight">{detail.name}</h1>
          <p className="max-w-3xl text-sm text-muted-foreground">
            {detail.description ?? "No description"}
          </p>
        </div>
        <div className="flex items-center gap-2">
          <Badge variant="outline">{detail.status}</Badge>
          {detail.autoAnalysis ? (
            <Badge variant="outline" className="bg-emerald-500/10 text-emerald-400">
              auto-analysis on
            </Badge>
          ) : (
            <Badge variant="outline">auto-analysis off</Badge>
          )}
          <Button variant="outline" size="sm" onClick={() => window.history.back()}>
            <Pencil className="mr-2 h-3.5 w-3.5" />
            Back
          </Button>
        </div>
      </div>

      {/* Repository configuration */}
      <Card>
        <CardHeader className="pb-2">
          <CardTitle className="text-sm font-medium text-muted-foreground">
            Repository configuration
          </CardTitle>
        </CardHeader>
        <CardContent className="grid gap-3 sm:grid-cols-3">
          <div>
            <p className="text-xs text-muted-foreground">Repository</p>
            {detail.repository ? (
              <a
                href={detail.repository.githubHtmlUrl}
                target="_blank"
                rel="noreferrer"
                className="flex items-center gap-1 text-sm text-emerald-400 hover:underline"
              >
                {detail.repository.githubFullName}
                <ExternalLink className="h-3 w-3" />
              </a>
            ) : (
              <p className="text-sm text-muted-foreground">Not linked</p>
            )}
          </div>
          <div>
            <p className="text-xs text-muted-foreground">Default branch</p>
            <p className="text-sm">{detail.defaultBranch ?? detail.repository?.defaultBranch ?? "—"}</p>
          </div>
          <div>
            <p className="text-xs text-muted-foreground">Assigned teams</p>
            <p className="text-sm">
              {detail.teams.length > 0
                ? detail.teams.map((team) => team.name).join(", ")
                : "Unassigned"}
            </p>
          </div>
        </CardContent>
      </Card>

      {/* Quality metrics */}
      <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-4">
        <Card>
          <CardContent className="p-5">
            <p className="text-sm text-muted-foreground">Avg quality score</p>
            <ScoreBadge score={detail.stats.avgQualityScore} className="text-2xl" />
          </CardContent>
        </Card>
        <Card>
          <CardContent className="p-5">
            <p className="text-sm text-muted-foreground">Technical debt</p>
            <p className="flex items-center gap-2 text-2xl font-semibold tabular-nums">
              <Timer className="h-5 w-5 text-muted-foreground" />
              {formatMinutes(detail.stats.technicalDebtMinutes)}
            </p>
          </CardContent>
        </Card>
        <Card>
          <CardContent className="p-5">
            <p className="text-sm text-muted-foreground">Security findings</p>
            <p className="flex items-center gap-2 text-2xl font-semibold tabular-nums">
              <ShieldAlert className="h-5 w-5 text-amber-400" />
              {detail.stats.securityFindings}
            </p>
          </CardContent>
        </Card>
        <Card>
          <CardContent className="p-5">
            <p className="text-sm text-muted-foreground">Last analyzed</p>
            <p className="text-sm font-medium">
              {detail.stats.lastAnalyzedAt ? formatRelative(detail.stats.lastAnalyzedAt) : "—"}
            </p>
            <p className="mt-1 text-xs text-muted-foreground">
              {detail.stats.analyzedCommits} of {detail.stats.commitCount} commits analyzed
            </p>
          </CardContent>
        </Card>
      </div>

      <div className="grid gap-4 lg:grid-cols-2">
        {/* Contributors */}
        <Card>
          <CardHeader className="pb-2">
            <CardTitle className="flex items-center gap-2 text-sm font-medium text-muted-foreground">
              <Users className="h-4 w-4" />
              Contributors
            </CardTitle>
          </CardHeader>
          <CardContent className="max-h-64 space-y-1 overflow-y-auto">
            {detail.contributors.length === 0 ? (
              <p className="py-4 text-center text-sm text-muted-foreground">No commits yet.</p>
            ) : (
              detail.contributors.map((contributor) => (
                <div
                  key={contributor.login ?? contributor.name ?? "unknown"}
                  className="flex items-center justify-between gap-2 rounded-md px-2 py-1.5 text-sm hover:bg-muted/40"
                >
                  <span className="truncate">{contributor.login ?? contributor.name ?? "unknown"}</span>
                  <span className="text-xs text-muted-foreground">
                    {contributor.commitCount} commit{contributor.commitCount === 1 ? "" : "s"}
                  </span>
                </div>
              ))
            )}
          </CardContent>
        </Card>

        {/* Analysis history */}
        <Card>
          <CardHeader className="pb-2">
            <CardTitle className="text-sm font-medium text-muted-foreground">
              Analysis history
            </CardTitle>
          </CardHeader>
          <CardContent className="max-h-64 space-y-1 overflow-y-auto">
            {detail.analysisHistory.length === 0 ? (
              <p className="py-4 text-center text-sm text-muted-foreground">
                No analysis runs yet.
              </p>
            ) : (
              detail.analysisHistory.map((run) => (
                <div
                  key={run.reviewId}
                  className="flex flex-wrap items-center justify-between gap-2 rounded-md px-2 py-1.5 text-sm hover:bg-muted/40"
                >
                  <span className="text-xs text-muted-foreground">
                    {formatDateTime(run.triggeredAt)}
                  </span>
                  <span className="text-xs">
                    {run.triggeredBy} · {run.triggeredSource.toLowerCase()}
                  </span>
                  <Badge variant="outline">{run.status}</Badge>
                  {run.qualityScore != null ? (
                    <span className="font-mono text-xs">{Number(run.qualityScore).toFixed(1)}</span>
                  ) : null}
                  <span className="text-xs text-muted-foreground">
                    {run.totalIssues ?? 0} findings
                  </span>
                </div>
              ))
            )}
          </CardContent>
        </Card>
      </div>

      {/* Recent commits */}
      <Card>
        <CardHeader className="pb-2">
          <CardTitle className="text-sm font-medium text-muted-foreground">
            Recent commits
          </CardTitle>
        </CardHeader>
        <CardContent>
          {detail.recentCommits.length === 0 ? (
            <EmptyState
              icon={ShieldAlert}
              title="No commits yet"
              description="Commits appear once GitHub sends a push or pull request webhook for this repository."
            />
          ) : (
            <div className="space-y-1">
              {detail.recentCommits.map((commit) => (
                <Link
                  key={commit.id}
                  href="/commits"
                  className="flex flex-wrap items-center gap-3 rounded-md px-2 py-2 text-sm hover:bg-muted/40"
                >
                  <span className="font-mono text-xs text-muted-foreground">
                    {shortSha(commit.commitSha)}
                  </span>
                  <span className="min-w-0 flex-1 truncate">{commit.commitMessage ?? "—"}</span>
                  <SeverityBadge severity={commit.criticality ?? "NONE"} />
                  <ScoreBadge score={commit.qualityScore} />
                </Link>
              ))}
            </div>
          )}
        </CardContent>
      </Card>

      {/* Full commit history with filters */}
      <div>
        <h2 className="mb-2 text-sm font-medium text-muted-foreground">Commit history</h2>
        <CommitsTable
          fetchPage={(page) =>
            api.get(`/api/commits`, { projectId, page, size: 10 })
          }
          onRefresh={load}
        />
      </div>
    </div>
  );
}
