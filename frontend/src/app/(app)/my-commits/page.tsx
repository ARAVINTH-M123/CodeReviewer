"use client";

import { useCallback, useState } from "react";
import { Select, SelectContent, SelectItem, SelectTrigger, SelectValue } from "@/components/ui/select";
import { CommitsTable } from "@/components/commits-table";
import { api } from "@/lib/api";
import type { ProjectDto } from "@/lib/types";
import { useEffect } from "react";

export default function MyCommitsPage() {
  const [reviewStatus, setReviewStatus] = useState("ALL");
  const [projectId, setProjectId] = useState("ALL");
  const [projects, setProjects] = useState<ProjectDto[]>([]);

  useEffect(() => {
    api
      .get<{ content: ProjectDto[] }>("/api/projects", { size: 100 })
      .then((result) => setProjects(result.content))
      .catch(() => setProjects([]));
  }, []);

  const fetchPage = useCallback(
    (page: number) =>
      api.get("/api/commits/mine", {
        page,
        size: 10,
        reviewStatus: reviewStatus !== "ALL" ? reviewStatus : undefined,
        projectId: projectId !== "ALL" ? projectId : undefined,
      }),
    [reviewStatus, projectId],
  );

  return (
    <div className="space-y-6">
      <div>
        <h1 className="text-2xl font-semibold tracking-tight">My Commits</h1>
        <p className="text-sm text-muted-foreground">
          Commits attributed to your GitHub identity. Click a row for the detailed analysis.
        </p>
      </div>

      <div className="flex flex-wrap items-center gap-3">
        <Select value={reviewStatus} onValueChange={setReviewStatus}>
          <SelectTrigger className="w-40">
            <SelectValue />
          </SelectTrigger>
          <SelectContent>
            <SelectItem value="ALL">All statuses</SelectItem>
            <SelectItem value="PENDING">Pending</SelectItem>
            <SelectItem value="IN_PROGRESS">In progress</SelectItem>
            <SelectItem value="COMPLETED">Completed</SelectItem>
            <SelectItem value="FAILED">Failed</SelectItem>
          </SelectContent>
        </Select>
        <Select value={projectId} onValueChange={setProjectId}>
          <SelectTrigger className="w-48">
            <SelectValue />
          </SelectTrigger>
          <SelectContent>
            <SelectItem value="ALL">All my projects</SelectItem>
            {projects.map((project) => (
              <SelectItem key={project.id} value={String(project.id)}>
                {project.name}
              </SelectItem>
            ))}
          </SelectContent>
        </Select>
      </div>

      <CommitsTable
        fetchPage={fetchPage}
        emptyTitle="No commits yet"
        emptyDescription="Commits you push to assigned repositories appear here automatically after analysis."
      />
    </div>
  );
}
