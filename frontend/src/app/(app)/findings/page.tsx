"use client";

import { useCallback, useEffect, useState } from "react";
import {
  Table,
  TableBody,
  TableCell,
  TableHead,
  TableHeader,
  TableRow,
} from "@/components/ui/table";
import {
  Select,
  SelectContent,
  SelectItem,
  SelectTrigger,
  SelectValue,
} from "@/components/ui/select";
import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";
import { Badge } from "@/components/ui/badge";
import { SeverityBadge } from "@/components/severity-badge";
import { FindingDetailModal } from "@/components/finding-detail-modal";
import { PaginationControls } from "@/components/pagination-controls";
import { LoadingRows, EmptyState, ErrorState } from "@/components/states";
import { api } from "@/lib/api";
import { useAuth } from "@/lib/auth";
import { formatMinutes, shortSha } from "@/lib/format";
import type { FindingListItemDto, PagedResponse, ProjectDto } from "@/lib/types";
import { ListChecks, Search } from "lucide-react";

const resolutionBadge: Record<string, string> = {
  OPEN: "bg-zinc-500/10 text-zinc-400 border-zinc-600/30",
  MARKED_FIXED: "bg-amber-500/10 text-amber-400 border-amber-500/30",
  RESOLVED: "bg-emerald-500/10 text-emerald-400 border-emerald-500/30",
  DISMISSED: "bg-zinc-500/10 text-zinc-500 border-zinc-600/30",
};

export default function FindingsPage() {
  const { user } = useAuth();
  const [data, setData] = useState<PagedResponse<FindingListItemDto> | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [page, setPage] = useState(0);
  const [severity, setSeverity] = useState("ALL");
  const [category, setCategory] = useState("ALL");
  const [status, setStatus] = useState("ALL");
  const [projectId, setProjectId] = useState("ALL");
  const [search, setSearch] = useState("");
  const [query, setQuery] = useState("");
  const [selectedFinding, setSelectedFinding] = useState<number | null>(null);
  const [projects, setProjects] = useState<ProjectDto[]>([]);

  useEffect(() => {
    api
      .get<PagedResponse<ProjectDto>>("/api/projects", { size: 100 })
      .then((result) => setProjects(result.content))
      .catch(() => setProjects([]));
  }, []);

  const load = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const result = await api.get<PagedResponse<FindingListItemDto>>("/api/findings", {
        page,
        size: 15,
        severity: severity !== "ALL" ? severity : undefined,
        category: category !== "ALL" ? category : undefined,
        resolutionStatus: status !== "ALL" ? status : undefined,
        projectId: projectId !== "ALL" ? projectId : undefined,
        search: query || undefined,
      });
      setData(result);
    } catch (exception) {
      setError(exception instanceof Error ? exception.message : "Failed to load findings");
    } finally {
      setLoading(false);
    }
  }, [page, severity, category, status, projectId, query]);

  useEffect(() => {
    load();
  }, [load]);

  const changeFilter = (setter: (value: string) => void) => (value: string) => {
    setter(value);
    setPage(0);
  };

  return (
    <div className="space-y-6">
      <div>
        <h1 className="text-2xl font-semibold tracking-tight">Review Findings</h1>
        <p className="text-sm text-muted-foreground">
          {user?.role === "MANAGER"
            ? "All findings across projects. Dismiss, resolve or reopen findings."
            : "Findings from your commits. Mark issues as fixed and track their verification."}
        </p>
      </div>

      <div className="flex flex-wrap items-center gap-3">
        <form
          className="relative min-w-56 flex-1"
          onSubmit={(event) => {
            event.preventDefault();
            setPage(0);
            setQuery(search);
          }}
        >
          <Search className="absolute left-2.5 top-2.5 h-4 w-4 text-muted-foreground" />
          <Input
            value={search}
            onChange={(e) => setSearch(e.target.value)}
            placeholder="Search title, file or rule…"
            className="pl-8 pr-16"
          />
          <Button type="submit" size="sm" variant="ghost" className="absolute right-1 top-1 h-7">
            Search
          </Button>
        </form>
        <Select value={severity} onValueChange={changeFilter(setSeverity)}>
          <SelectTrigger className="w-32">
            <SelectValue />
          </SelectTrigger>
          <SelectContent>
            <SelectItem value="ALL">All severities</SelectItem>
            <SelectItem value="CRITICAL">Critical</SelectItem>
            <SelectItem value="HIGH">High</SelectItem>
            <SelectItem value="MEDIUM">Medium</SelectItem>
            <SelectItem value="LOW">Low</SelectItem>
          </SelectContent>
        </Select>
        <Select value={category} onValueChange={changeFilter(setCategory)}>
          <SelectTrigger className="w-36">
            <SelectValue />
          </SelectTrigger>
          <SelectContent>
            <SelectItem value="ALL">All categories</SelectItem>
            <SelectItem value="SECURITY">Security</SelectItem>
            <SelectItem value="BUG">Bug</SelectItem>
            <SelectItem value="PERFORMANCE">Performance</SelectItem>
            <SelectItem value="MAINTAINABILITY">Maintainability</SelectItem>
            <SelectItem value="STYLE">Style</SelectItem>
            <SelectItem value="CODE_SMELL">Code smell</SelectItem>
          </SelectContent>
        </Select>
        <Select value={status} onValueChange={changeFilter(setStatus)}>
          <SelectTrigger className="w-36">
            <SelectValue />
          </SelectTrigger>
          <SelectContent>
            <SelectItem value="ALL">All statuses</SelectItem>
            <SelectItem value="OPEN">Open</SelectItem>
            <SelectItem value="MARKED_FIXED">Marked fixed</SelectItem>
            <SelectItem value="RESOLVED">Resolved</SelectItem>
            <SelectItem value="DISMISSED">Dismissed</SelectItem>
          </SelectContent>
        </Select>
        {user?.role === "MANAGER" ? (
          <Select value={projectId} onValueChange={changeFilter(setProjectId)}>
            <SelectTrigger className="w-44">
              <SelectValue />
            </SelectTrigger>
            <SelectContent>
              <SelectItem value="ALL">All projects</SelectItem>
              {projects.map((project) => (
                <SelectItem key={project.id} value={String(project.id)}>
                  {project.name}
                </SelectItem>
              ))}
            </SelectContent>
          </Select>
        ) : null}
      </div>

      {loading ? <LoadingRows rows={6} /> : null}
      {!loading && error ? <ErrorState description={error} onRetry={load} /> : null}
      {!loading && !error && data ? (
        data.content.length === 0 ? (
          <EmptyState
            icon={ListChecks}
            title="No findings match the filters"
            description="Findings appear here as soon as analyses detect issues in your commits."
          />
        ) : (
          <>
            <div className="overflow-hidden rounded-lg border">
              <Table>
                <TableHeader>
                  <TableRow className="bg-muted/50 hover:bg-muted/50">
                    <TableHead className="w-24">Severity</TableHead>
                    <TableHead>Finding</TableHead>
                    <TableHead className="hidden md:table-cell">Project</TableHead>
                    <TableHead className="hidden lg:table-cell">File</TableHead>
                    <TableHead className="hidden xl:table-cell">Rule</TableHead>
                    <TableHead>Status</TableHead>
                    <TableHead className="hidden sm:table-cell text-right">Effort</TableHead>
                  </TableRow>
                </TableHeader>
                <TableBody>
                  {data.content.map((finding) => (
                    <TableRow
                      key={finding.id}
                      className="cursor-pointer"
                      onClick={() => setSelectedFinding(finding.id)}
                    >
                      <TableCell>
                        <SeverityBadge severity={finding.severity} />
                      </TableCell>
                      <TableCell>
                        <p className="max-w-64 truncate font-medium">{finding.title}</p>
                        <p className="text-xs text-muted-foreground">
                          commit {shortSha(finding.commitSha)} · {finding.analyzer ?? "—"}
                        </p>
                      </TableCell>
                      <TableCell className="hidden max-w-40 truncate text-muted-foreground md:table-cell">
                        {finding.projectName ?? "—"}
                      </TableCell>
                      <TableCell className="hidden max-w-52 truncate text-xs text-muted-foreground lg:table-cell">
                        {finding.filePath}:{finding.lineNumber}
                      </TableCell>
                      <TableCell className="hidden max-w-40 truncate font-mono text-xs text-muted-foreground xl:table-cell">
                        {finding.ruleKey ?? "—"}
                      </TableCell>
                      <TableCell>
                        <Badge variant="outline" className={resolutionBadge[finding.resolutionStatus]}>
                          {finding.resolutionStatus === "MARKED_FIXED"
                            ? "FIX PENDING"
                            : finding.resolutionStatus}
                        </Badge>
                      </TableCell>
                      <TableCell className="hidden text-right text-xs text-muted-foreground sm:table-cell">
                        {formatMinutes(finding.remediationMinutes)}
                      </TableCell>
                    </TableRow>
                  ))}
                </TableBody>
              </Table>
            </div>
            <PaginationControls
              page={data.page}
              totalPages={data.totalPages}
              totalElements={data.totalElements}
              onChange={setPage}
            />
          </>
        )
      ) : null}

      <FindingDetailModal
        findingId={selectedFinding}
        onClose={() => {
          setSelectedFinding(null);
          load();
        }}
      />
    </div>
  );
}
