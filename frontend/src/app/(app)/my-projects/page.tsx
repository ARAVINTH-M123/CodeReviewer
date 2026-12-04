"use client";

import { useEffect, useState } from "react";
import Link from "next/link";
import { Card, CardContent } from "@/components/ui/card";
import { Badge } from "@/components/ui/badge";
import { ScoreBadge } from "@/components/score-badge";
import { CommitsTable } from "@/components/commits-table";
import { LoadingRows, EmptyState, ErrorState } from "@/components/states";
import { api } from "@/lib/api";
import { formatMinutes } from "@/lib/format";
import type { PagedResponse, ProjectDto } from "@/lib/types";
import { FolderGit2, GitBranch, Users } from "lucide-react";

export default function MyProjectsPage() {
  const [data, setData] = useState<PagedResponse<ProjectDto> | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    (async () => {
      setLoading(true);
      setError(null);
      try {
        const result = await api.get<PagedResponse<ProjectDto>>("/api/projects", { size: 24 });
        setData(result);
      } catch (exception) {
        setError(exception instanceof Error ? exception.message : "Failed to load projects");
      } finally {
        setLoading(false);
      }
    })();
  }, []);

  return (
    <div className="space-y-6">
      <div>
        <h1 className="text-2xl font-semibold tracking-tight">My Projects</h1>
        <p className="text-sm text-muted-foreground">
          Projects assigned to your teams.
        </p>
      </div>

      {loading ? <LoadingRows rows={4} /> : null}
      {error ? <ErrorState description={error} onRetry={() => window.location.reload()} /> : null}
      {!loading && !error && data ? (
        data.content.length === 0 ? (
          <EmptyState
            icon={FolderGit2}
            title="No assigned projects"
            description="Your teams have not been assigned to any projects yet. Ask your manager for access."
          />
        ) : (
          <div className="grid gap-4 sm:grid-cols-2 xl:grid-cols-3">
            {data.content.map((project) => (
              <Card key={project.id}>
                <CardContent className="space-y-3 p-5">
                  <div className="flex items-start justify-between gap-2">
                    <div className="min-w-0">
                      <p className="truncate font-semibold">{project.name}</p>
                      <p className="line-clamp-2 min-h-8 text-sm text-muted-foreground">
                        {project.description ?? "No description"}
                      </p>
                    </div>
                    <Badge
                      variant="outline"
                      className={
                        project.status === "ACTIVE"
                          ? "bg-emerald-500/10 text-emerald-400"
                          : "bg-zinc-500/10 text-zinc-400"
                      }
                    >
                      {project.status}
                    </Badge>
                  </div>
                  <div className="flex items-center gap-2 text-xs text-muted-foreground">
                    <GitBranch className="h-3.5 w-3.5" />
                    <span className="truncate">
                      {project.repository?.githubFullName ?? "no repository"}
                    </span>
                  </div>
                  <div className="flex items-center gap-2 text-xs text-muted-foreground">
                    <Users className="h-3.5 w-3.5" />
                    <span className="truncate">
                      {project.teams.length > 0
                        ? project.teams.map((team) => team.name).join(", ")
                        : "Unassigned"}
                    </span>
                  </div>
                  <div className="flex items-center justify-between">
                    <ScoreBadge score={project.stats.avgQualityScore} />
                    <span className="text-xs text-muted-foreground">
                      {project.stats.commitCount} commits ·{" "}
                      {formatMinutes(project.stats.technicalDebtMinutes)} debt
                    </span>
                  </div>
                </CardContent>
              </Card>
            ))}
          </div>
        )
      ) : null}

      <div>
        <h2 className="mb-2 text-sm font-medium text-muted-foreground">
          Commits in my projects
        </h2>
        <CommitsTable
          fetchPage={(page) => api.get("/api/commits/my-projects", { page, size: 10 })}
          emptyTitle="No commits in your projects yet"
        />
      </div>
    </div>
  );
}
