"use client";

import { useCallback, useState } from "react";
import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";
import { Label } from "@/components/ui/label";
import {
  Select,
  SelectContent,
  SelectItem,
  SelectTrigger,
  SelectValue,
} from "@/components/ui/select";
import { Popover, PopoverContent, PopoverTrigger } from "@/components/ui/popover";
import { CommitsTable } from "@/components/commits-table";
import { api } from "@/lib/api";
import type { PagedResponse, ProjectDto } from "@/lib/types";
import { useEffect } from "react";
import { Filter, Search, X } from "lucide-react";
import { Badge } from "@/components/ui/badge";

export default function AllCommitsPage() {
  const [search, setSearch] = useState("");
  const [query, setQuery] = useState("");
  const [projectId, setProjectId] = useState<string>("ALL");
  const [severity, setSeverity] = useState("ALL");
  const [reviewStatus, setReviewStatus] = useState("ALL");
  const [author, setAuthor] = useState("");
  const [from, setFrom] = useState("");
  const [to, setTo] = useState("");
  const [projects, setProjects] = useState<ProjectDto[]>([]);
  const [filtersOpen, setFiltersOpen] = useState(false);

  useEffect(() => {
    api
      .get<PagedResponse<ProjectDto>>("/api/projects", { size: 100 })
      .then((result) => setProjects(result.content))
      .catch(() => setProjects([]));
  }, []);

  const fetchPage = useCallback(
    (page: number) =>
      api.get<PagedResponse<never>>("/api/commits", {
        page,
        size: 10,
        search: query || undefined,
        projectId: projectId !== "ALL" ? projectId : undefined,
        severity: severity !== "ALL" ? severity : undefined,
        reviewStatus: reviewStatus !== "ALL" ? reviewStatus : undefined,
        author: author.trim() || undefined,
        from: from || undefined,
        to: to || undefined,
      }),
    [query, projectId, severity, reviewStatus, author, from, to],
  );

  const activeFilters =
    (projectId !== "ALL" ? 1 : 0) +
    (severity !== "ALL" ? 1 : 0) +
    (reviewStatus !== "ALL" ? 1 : 0) +
    (author.trim() ? 1 : 0) +
    (from ? 1 : 0) +
    (to ? 1 : 0);

  const resetFilters = () => {
    setProjectId("ALL");
    setSeverity("ALL");
    setReviewStatus("ALL");
    setAuthor("");
    setFrom("");
    setTo("");
  };

  return (
    <div className="space-y-6">
      <div>
        <h1 className="text-2xl font-semibold tracking-tight">All Commits</h1>
        <p className="text-sm text-muted-foreground">
          Commits across all projects. Click a row for the detailed analysis.
        </p>
      </div>

      <div className="flex flex-wrap items-center gap-3">
        <form
          className="relative min-w-56 flex-1"
          onSubmit={(event) => {
            event.preventDefault();
            setQuery(search);
          }}
        >
          <Search className="absolute left-2.5 top-2.5 h-4 w-4 text-muted-foreground" />
          <Input
            value={search}
            onChange={(e) => setSearch(e.target.value)}
            placeholder="Search message, sha or author…"
            className="pl-8 pr-16"
          />
          <Button
            type="submit"
            size="sm"
            variant="ghost"
            className="absolute right-1 top-1 h-7"
          >
            Search
          </Button>
        </form>
        <Popover open={filtersOpen} onOpenChange={setFiltersOpen}>
          <PopoverTrigger asChild>
            <Button variant="outline">
              <Filter className="mr-2 h-4 w-4" />
              Filters
              {activeFilters > 0 ? (
                <Badge variant="destructive" className="ml-2">
                  {activeFilters}
                </Badge>
              ) : null}
            </Button>
          </PopoverTrigger>
          <PopoverContent className="w-80" align="start">
            <div className="space-y-3">
              <div className="space-y-1">
                <Label className="text-xs">Project</Label>
                <Select value={projectId} onValueChange={setProjectId}>
                  <SelectTrigger>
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
              </div>
              <div className="grid grid-cols-2 gap-2">
                <div className="space-y-1">
                  <Label className="text-xs">Severity</Label>
                  <Select value={severity} onValueChange={setSeverity}>
                    <SelectTrigger>
                      <SelectValue />
                    </SelectTrigger>
                    <SelectContent>
                      <SelectItem value="ALL">All</SelectItem>
                      <SelectItem value="CRITICAL">Critical</SelectItem>
                      <SelectItem value="HIGH">High</SelectItem>
                      <SelectItem value="MEDIUM">Medium</SelectItem>
                      <SelectItem value="LOW">Low</SelectItem>
                    </SelectContent>
                  </Select>
                </div>
                <div className="space-y-1">
                  <Label className="text-xs">Review status</Label>
                  <Select value={reviewStatus} onValueChange={setReviewStatus}>
                    <SelectTrigger>
                      <SelectValue />
                    </SelectTrigger>
                    <SelectContent>
                      <SelectItem value="ALL">All</SelectItem>
                      <SelectItem value="PENDING">Pending</SelectItem>
                      <SelectItem value="IN_PROGRESS">In progress</SelectItem>
                      <SelectItem value="COMPLETED">Completed</SelectItem>
                      <SelectItem value="FAILED">Failed</SelectItem>
                    </SelectContent>
                  </Select>
                </div>
              </div>
              <div className="space-y-1">
                <Label className="text-xs">Author</Label>
                <Input
                  value={author}
                  onChange={(e) => setAuthor(e.target.value)}
                  placeholder="GitHub login, name or email"
                />
              </div>
              <div className="grid grid-cols-2 gap-2">
                <div className="space-y-1">
                  <Label className="text-xs">From</Label>
                  <Input type="date" value={from} onChange={(e) => setFrom(e.target.value)} />
                </div>
                <div className="space-y-1">
                  <Label className="text-xs">To</Label>
                  <Input type="date" value={to} onChange={(e) => setTo(e.target.value)} />
                </div>
              </div>
              <div className="flex justify-between">
                <Button variant="ghost" size="sm" onClick={resetFilters}>
                  <X className="mr-1 h-3.5 w-3.5" />
                  Reset
                </Button>
                <Button size="sm" onClick={() => setFiltersOpen(false)}>
                  Apply
                </Button>
              </div>
            </div>
          </PopoverContent>
        </Popover>
      </div>

      <CommitsTable fetchPage={fetchPage} />
    </div>
  );
}
