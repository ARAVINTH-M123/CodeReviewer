"use client";

import { useCallback, useEffect, useState } from "react";
import Link from "next/link";
import { Card, CardContent, CardHeader, CardTitle } from "@/components/ui/card";
import { StatCard } from "@/components/stat-card";
import { SeverityBadge } from "@/components/severity-badge";
import { CommitsTable } from "@/components/commits-table";
import { LoadingSpinner, ErrorState, EmptyState } from "@/components/states";
import { api } from "@/lib/api";
import { formatRelative } from "@/lib/format";
import type { EmployeeDashboardDto } from "@/lib/types";
import {
  AlertOctagon,
  CheckCircle2,
  FolderGit2,
  Gauge,
  GitCommitHorizontal,
  ListChecks,
} from "lucide-react";

export default function EmployeeDashboardPage() {
  const [data, setData] = useState<EmployeeDashboardDto | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  const load = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const result = await api.get<EmployeeDashboardDto>("/api/dashboard/my");
      setData(result);
    } catch (exception) {
      setError(exception instanceof Error ? exception.message : "Failed to load the overview");
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    load();
  }, [load]);

  if (loading && !data) return <LoadingSpinner label="Loading your overview…" />;
  if (error && !data) return <ErrorState description={error} onRetry={load} />;
  if (!data) return null;

  return (
    <div className="space-y-6">
      <div>
        <h1 className="text-2xl font-semibold tracking-tight">My Overview</h1>
        <p className="text-sm text-muted-foreground">
          Your commits, review findings and assigned projects.
        </p>
      </div>

      <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-3 xl:grid-cols-6">
        <StatCard title="Assigned Projects" value={data.assignedProjectCount} icon={FolderGit2} />
        <StatCard title="My Commits" value={data.myCommits} icon={GitCommitHorizontal} />
        <StatCard title="Analyzed" value={data.analyzedCommits} icon={Gauge} />
        <StatCard title="Open Issues" value={data.openIssues} icon={ListChecks} />
        <StatCard
          title="Critical Issues"
          value={data.criticalIssues}
          icon={AlertOctagon}
          tone={data.criticalIssues > 0 ? "danger" : "default"}
        />
        <StatCard title="Resolved" value={data.resolvedIssues} icon={CheckCircle2} tone="success" />
      </div>

      <div className="grid gap-4 lg:grid-cols-2">
        <Card>
          <CardHeader className="pb-2">
            <CardTitle className="text-sm font-medium text-muted-foreground">
              Issues requiring attention
            </CardTitle>
          </CardHeader>
          <CardContent className="max-h-80 space-y-1 overflow-y-auto">
            {data.issuesRequiringAttention.length === 0 ? (
              <EmptyState
                icon={CheckCircle2}
                title="No critical findings"
                description="None of your commits have unresolved critical findings."
              />
            ) : (
              data.issuesRequiringAttention.map((finding) => (
                <Link
                  key={finding.id}
                  href="/findings"
                  className="flex flex-wrap items-center gap-3 rounded-md px-2 py-2 text-sm hover:bg-muted/40"
                >
                  <SeverityBadge severity={finding.severity} />
                  <span className="min-w-0 flex-1 truncate">{finding.title}</span>
                  <span className="truncate text-xs text-muted-foreground">{finding.filePath}</span>
                </Link>
              ))
            )}
          </CardContent>
        </Card>

        <Card>
          <CardHeader className="pb-2">
            <CardTitle className="text-sm font-medium text-muted-foreground">
              Recent review findings
            </CardTitle>
          </CardHeader>
          <CardContent className="max-h-80 space-y-1 overflow-y-auto">
            {data.recentFindings.length === 0 ? (
              <p className="py-6 text-center text-sm text-muted-foreground">
                No findings yet — your future commits will be analyzed automatically.
              </p>
            ) : (
              data.recentFindings.map((finding) => (
                <Link
                  key={finding.id}
                  href="/findings"
                  className="flex flex-wrap items-center gap-3 rounded-md px-2 py-2 text-sm hover:bg-muted/40"
                >
                  <SeverityBadge severity={finding.severity} />
                  <span className="min-w-0 flex-1 truncate">{finding.title}</span>
                  <span className="text-xs text-muted-foreground">
                    {formatRelative(finding.detectedAt)}
                  </span>
                </Link>
              ))
            )}
          </CardContent>
        </Card>
      </div>

      <div>
        <h2 className="mb-2 text-sm font-medium text-muted-foreground">My recent commits</h2>
        <CommitsTable
          fetchPage={(page) => api.get("/api/commits/mine", { page, size: 10 })}
          onRefresh={load}
          emptyTitle="You have no analyzed commits yet"
          emptyDescription="Commits you push to assigned repositories appear here automatically."
        />
      </div>
    </div>
  );
}
