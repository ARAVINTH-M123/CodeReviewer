"use client";

import { useCallback, useEffect, useState } from "react";
import { useRouter } from "next/navigation";
import {
  Dialog,
  DialogContent,
  DialogDescription,
  DialogHeader,
  DialogTitle,
} from "@/components/ui/dialog";
import {
  AlertDialog,
  AlertDialogAction,
  AlertDialogCancel,
  AlertDialogContent,
  AlertDialogDescription,
  AlertDialogFooter,
  AlertDialogHeader,
  AlertDialogTitle,
} from "@/components/ui/alert-dialog";
import { Button } from "@/components/ui/button";
import { Card, CardContent } from "@/components/ui/card";
import {
  Command,
  CommandEmpty,
  CommandGroup,
  CommandInput,
  CommandItem,
  CommandList,
} from "@/components/ui/command";
import { Input } from "@/components/ui/input";
import { Label } from "@/components/ui/label";
import { Popover, PopoverContent, PopoverTrigger } from "@/components/ui/popover";
import {
  Select,
  SelectContent,
  SelectItem,
  SelectTrigger,
  SelectValue,
} from "@/components/ui/select";
import { Switch } from "@/components/ui/switch";
import { Textarea } from "@/components/ui/textarea";
import { Badge } from "@/components/ui/badge";
import { ScoreBadge } from "@/components/score-badge";
import { LoadingRows, EmptyState, ErrorState } from "@/components/states";
import { api } from "@/lib/api";
import { formatRelative, formatMinutes } from "@/lib/format";
import type {
  PagedResponse,
  ProjectDto,
  SyncedRepositoryDto,
  TeamBriefDto,
} from "@/lib/types";
import {
  AlertTriangle,
  ChevronsUpDown,
  Check,
  FolderGit2,
  GitBranch,
  Plus,
  RefreshCw,
  Search,
  Trash2,
} from "lucide-react";

export default function ProjectsPage() {
  const router = useRouter();
  const [data, setData] = useState<PagedResponse<ProjectDto> | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [search, setSearch] = useState("");
  const [statusFilter, setStatusFilter] = useState("ALL");
  const [page, setPage] = useState(0);
  const [createOpen, setCreateOpen] = useState(false);
  const [deleteProject, setDeleteProject] = useState<ProjectDto | null>(null);
  const [editProject, setEditProject] = useState<ProjectDto | null>(null);

  const load = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const result = await api.get<PagedResponse<ProjectDto>>("/api/projects", {
        search,
        status: statusFilter === "ALL" ? undefined : statusFilter,
        page,
        size: 12,
      });
      setData(result);
    } catch (exception) {
      setError(exception instanceof Error ? exception.message : "Failed to load projects");
    } finally {
      setLoading(false);
    }
  }, [search, statusFilter, page]);

  useEffect(() => {
    load();
  }, [load]);

  const handleDelete = async () => {
    if (!deleteProject) return;
    try {
      await api.delete(`/api/projects/${deleteProject.id}`);
    } catch (exception) {
      setError(exception instanceof Error ? exception.message : "Failed to delete the project");
    } finally {
      setDeleteProject(null);
      load();
    }
  };

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <h1 className="text-2xl font-semibold tracking-tight">Projects</h1>
          <p className="text-sm text-muted-foreground">
            Connected repositories, analysis status and technical debt.
          </p>
        </div>
        <Button onClick={() => setCreateOpen(true)}>
          <Plus className="mr-2 h-4 w-4" />
          Create project
        </Button>
      </div>

      <div className="flex flex-wrap items-center gap-3">
        <div className="relative min-w-56 flex-1">
          <Search className="absolute left-2.5 top-2.5 h-4 w-4 text-muted-foreground" />
          <Input
            value={search}
            onChange={(e) => {
              setSearch(e.target.value);
              setPage(0);
            }}
            placeholder="Search projects…"
            className="pl-8"
          />
        </div>
        <Select
          value={statusFilter}
          onValueChange={(value) => {
            setStatusFilter(value);
            setPage(0);
          }}
        >
          <SelectTrigger className="w-36">
            <SelectValue />
          </SelectTrigger>
          <SelectContent>
            <SelectItem value="ALL">All statuses</SelectItem>
            <SelectItem value="ACTIVE">Active</SelectItem>
            <SelectItem value="ARCHIVED">Archived</SelectItem>
          </SelectContent>
        </Select>
      </div>

      {loading ? <LoadingRows rows={4} /> : null}
      {!loading && error ? <ErrorState description={error} onRetry={load} /> : null}
      {!loading && !error && data ? (
        data.content.length === 0 ? (
          <EmptyState
            icon={FolderGit2}
            title="No projects found"
            description="Create a project and link a GitHub repository to start analyzing commits."
            action={
              <Button size="sm" onClick={() => setCreateOpen(true)}>
                <Plus className="mr-2 h-4 w-4" />
                Create project
              </Button>
            }
          />
        ) : (
          <>
            <div className="grid gap-4 sm:grid-cols-2 xl:grid-cols-3">
              {data.content.map((project) => (
                <Card
                  key={project.id}
                  className="cursor-pointer transition-colors hover:border-zinc-600"
                  onClick={() => router.push(`/projects/${project.id}`)}
                >
                  <CardContent className="space-y-3 p-5">
                    <div className="flex items-start justify-between gap-2">
                      <div className="min-w-0">
                        <p className="truncate font-semibold">{project.name}</p>
                        <p className="line-clamp-2 min-h-8 text-sm text-muted-foreground">
                          {project.description ?? "No description"}
                        </p>
                      </div>
                      <div className="flex shrink-0 items-center gap-1">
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
                        <button
                          className="rounded p-1 text-muted-foreground hover:bg-zinc-800 hover:text-red-400"
                          onClick={(event) => {
                            event.stopPropagation();
                            setDeleteProject(project);
                          }}
                          aria-label={`Delete ${project.name}`}
                        >
                          <Trash2 className="h-3.5 w-3.5" />
                        </button>
                      </div>
                    </div>
                    <div className="flex items-center gap-2 text-xs text-muted-foreground">
                      <GitBranch className="h-3.5 w-3.5" />
                      <span className="truncate">{project.repository?.githubFullName ?? "no repository"}</span>
                    </div>
                    <div className="grid grid-cols-2 gap-2 text-sm">
                      <div>
                        <p className="text-xs text-muted-foreground">Team(s)</p>
                        <p className="truncate">
                          {project.teams.length > 0
                            ? project.teams.map((t) => t.name).join(", ")
                            : "Unassigned"}
                        </p>
                      </div>
                      <div>
                        <p className="text-xs text-muted-foreground">Commits</p>
                        <p className="tabular-nums">{project.stats.commitCount}</p>
                      </div>
                      <div>
                        <p className="text-xs text-muted-foreground">Open findings</p>
                        <p className="tabular-nums">{project.stats.openFindings}</p>
                      </div>
                      <div>
                        <p className="text-xs text-muted-foreground">Critical</p>
                        <p
                          className={`tabular-nums ${
                            project.stats.criticalFindings > 0 ? "text-red-400" : ""
                          }`}
                        >
                          {project.stats.criticalFindings}
                        </p>
                      </div>
                    </div>
                    <div className="flex items-center justify-between gap-2">
                      <ScoreBadge score={project.stats.avgQualityScore} />
                      <span className="text-xs text-muted-foreground">
                        {formatMinutes(project.stats.technicalDebtMinutes)} debt
                      </span>
                    </div>
                  </CardContent>
                </Card>
              ))}
            </div>
            <div className="flex items-center justify-between text-sm text-muted-foreground">
              <span>
                Page {data.page + 1} of {Math.max(1, data.totalPages)} · {data.totalElements} projects
              </span>
              <div className="flex gap-2">
                <Button variant="outline" size="sm" disabled={data.page <= 0} onClick={() => setPage(data.page - 1)}>
                  Previous
                </Button>
                <Button
                  variant="outline"
                  size="sm"
                  disabled={data.page >= data.totalPages - 1}
                  onClick={() => setPage(data.page + 1)}
                >
                  Next
                </Button>
              </div>
            </div>
          </>
        )
      ) : null}

      {/* Create / edit dialog */}
      {createOpen || editProject ? (
        <ProjectDialog
          project={editProject}
          onClose={() => {
            setCreateOpen(false);
            setEditProject(null);
            load();
          }}
        />
      ) : null}

      {/* Delete confirmation */}
      <AlertDialog open={Boolean(deleteProject)} onOpenChange={(open) => !open && setDeleteProject(null)}>
        <AlertDialogContent>
          <AlertDialogHeader>
            <AlertDialogTitle>Delete project “{deleteProject?.name}”?</AlertDialogTitle>
            <AlertDialogDescription>
              The project and its analyses are removed. Historical commits remain in the global
              commit list. This cannot be undone.
            </AlertDialogDescription>
          </AlertDialogHeader>
          <AlertDialogFooter>
            <AlertDialogCancel>Cancel</AlertDialogCancel>
            <AlertDialogAction className="bg-red-600 text-white hover:bg-red-700" onClick={handleDelete}>
              Delete project
            </AlertDialogAction>
          </AlertDialogFooter>
        </AlertDialogContent>
      </AlertDialog>
    </div>
  );
}

function ProjectDialog({
  project,
  onClose,
}: {
  project: ProjectDto | null;
  onClose: () => void;
}) {
  const [name, setName] = useState(project?.name ?? "");
  const [description, setDescription] = useState(project?.description ?? "");
  const [repositoryId, setRepositoryId] = useState<number | null>(null);
  const [repositories, setRepositories] = useState<SyncedRepositoryDto[]>([]);
  const [repositoriesLoading, setRepositoriesLoading] = useState(false);
  const [repoPickerOpen, setRepoPickerOpen] = useState(false);
  const [teams, setTeams] = useState<TeamBriefDto[]>([]);
  const [selectedTeams, setSelectedTeams] = useState<number[]>(
    project?.teams.map((t) => t.id) ?? [],
  );
  const [defaultBranch, setDefaultBranch] = useState(project?.defaultBranch ?? "");
  const [autoAnalysis, setAutoAnalysis] = useState(project?.autoAnalysis ?? true);
  const [saving, setSaving] = useState(false);
  const [formError, setFormError] = useState<string | null>(null);
  const [githubUrl, setGithubUrl] = useState<string | null>(null);

  const loadRepositories = useCallback(async () => {
    setRepositoriesLoading(true);
    try {
      const [repos, status] = await Promise.all([
        api.get<SyncedRepositoryDto[]>("/api/github/repositories"),
        api.get<{ appConfigurationUrl: string | null }>("/api/github/status"),
      ]);
      setRepositories(repos);
      setGithubUrl(status.appConfigurationUrl);
    } catch (exception) {
      setFormError(exception instanceof Error ? exception.message : "Failed to load repositories");
    } finally {
      setRepositoriesLoading(false);
    }
  }, []);

  useEffect(() => {
    loadRepositories();
    api
      .get<PagedResponse<TeamBriefDto>>("/api/teams", { size: 100 })
      .then((result) => setTeams(result.content))
      .catch(() => setTeams([]));
  }, [loadRepositories]);

  const selectedRepository = repositories.find((r) => r.id === repositoryId) ?? null;

  const save = async () => {
    setFormError(null);
    if (!name.trim()) {
      setFormError("A project name is required.");
      return;
    }
    if (!project && !repositoryId) {
      setFormError("Select a GitHub repository for the project.");
      return;
    }
    setSaving(true);
    try {
      if (project) {
        await api.patch(`/api/projects/${project.id}`, {
          name: name.trim(),
          description: description.trim() || null,
          defaultBranch: defaultBranch.trim() || null,
          autoAnalysis,
          teamIds: selectedTeams,
        });
      } else {
        await api.post("/api/projects", {
          name: name.trim(),
          description: description.trim() || null,
          repositoryId,
          defaultBranch: defaultBranch.trim() || null,
          autoAnalysis,
          teamIds: selectedTeams,
        });
      }
      onClose();
    } catch (exception) {
      setFormError(exception instanceof Error ? exception.message : "Failed to save the project");
    } finally {
      setSaving(false);
    }
  };

  return (
    <Dialog open onOpenChange={(open) => !open && onClose()}>
      <DialogContent className="max-h-[85vh] overflow-y-auto sm:max-w-lg">
        <DialogHeader>
          <DialogTitle>{project ? "Edit project" : "Create project"}</DialogTitle>
          <DialogDescription>
            Link a GitHub repository from the GitHub App installation and assign teams.
          </DialogDescription>
        </DialogHeader>
        <div className="space-y-4">
          <div className="space-y-2">
            <Label htmlFor="project-name">Project name</Label>
            <Input
              id="project-name"
              value={name}
              onChange={(e) => setName(e.target.value)}
              placeholder="e.g. Payments Service"
            />
          </div>
          <div className="space-y-2">
            <Label htmlFor="project-description">Description</Label>
            <Textarea
              id="project-description"
              value={description}
              onChange={(e) => setDescription(e.target.value)}
              rows={2}
              placeholder="What is this project about?"
            />
          </div>
          {project ? null : (
            <div className="space-y-2">
              <div className="flex items-center justify-between">
                <Label>GitHub repository</Label>
                <button
                  className="flex items-center gap-1 text-xs text-emerald-400 hover:underline"
                  onClick={() => loadRepositories()}
                >
                  <RefreshCw className="h-3 w-3" />
                  Resync
                </button>
              </div>
              <Popover open={repoPickerOpen} onOpenChange={setRepoPickerOpen}>
                <PopoverTrigger asChild>
                  <Button variant="outline" className="w-full justify-between font-normal">
                    {repositoriesLoading
                      ? "Loading repositories…"
                      : selectedRepository
                        ? selectedRepository.fullName
                        : "Select a repository…"}
                    <ChevronsUpDown className="ml-2 h-3.5 w-3.5 opacity-50" />
                  </Button>
                </PopoverTrigger>
                <PopoverContent className="w-[380px] p-0" align="start">
                  <Command>
                    <CommandInput placeholder="Search repositories…" />
                    <CommandList>
                      <CommandEmpty>
                        No repositories found. Install the GitHub App on more repositories or
                        synchronize from Settings.
                      </CommandEmpty>
                      <CommandGroup>
                        {repositories.map((repository) => (
                          <CommandItem
                            key={repository.id}
                            value={repository.fullName}
                            onSelect={() => {
                              if (repository.linkedProjectId) return;
                              setRepositoryId(repository.id);
                              if (!defaultBranch && repository.defaultBranch) {
                                setDefaultBranch(repository.defaultBranch);
                              }
                              setRepoPickerOpen(false);
                            }}
                            className={repository.linkedProjectId ? "opacity-50" : ""}
                          >
                            <Check
                              className={`mr-2 h-3.5 w-3.5 ${repositoryId === repository.id ? "" : "invisible"}`}
                            />
                            <span className="truncate">{repository.fullName}</span>
                            {repository.linkedProjectId ? (
                              <Badge variant="outline" className="ml-auto">
                                in use
                              </Badge>
                            ) : repository.privateRepository ? (
                              <Badge variant="outline" className="ml-auto">
                                private
                              </Badge>
                            ) : null}
                          </CommandItem>
                        ))}
                      </CommandGroup>
                    </CommandList>
                  </Command>
                </PopoverContent>
              </Popover>
              {repositories.length === 0 && !repositoriesLoading ? (
                <div className="rounded-md border border-amber-500/30 bg-amber-500/5 p-3 text-xs">
                  <p className="flex items-center gap-1 text-amber-400">
                    <AlertTriangle className="h-3.5 w-3.5" />
                    No synchronized repositories
                  </p>
                  <p className="mt-1 text-muted-foreground">
                    Install the GitHub App and synchronize repositories from Settings → GitHub.{" "}
                    {githubUrl ? (
                      <a href={githubUrl} target="_blank" rel="noreferrer" className="text-emerald-400 hover:underline">
                        Update GitHub App permissions
                      </a>
                    ) : null}
                  </p>
                </div>
              ) : null}
            </div>
          )}
          <div className="space-y-2">
            <Label htmlFor="project-branch">Default branch (optional)</Label>
            <Input
              id="project-branch"
              value={defaultBranch}
              onChange={(e) => setDefaultBranch(e.target.value)}
              placeholder={selectedRepository?.defaultBranch ?? "main"}
            />
          </div>
          <div className="space-y-2">
            <Label>Assigned teams</Label>
            {teams.length === 0 ? (
              <p className="text-xs text-muted-foreground">
                No teams exist yet. Create a team first to assign it here.
              </p>
            ) : (
              <div className="grid max-h-40 gap-2 overflow-y-auto rounded-md border p-2">
                {teams.map((team) => (
                  <label
                    key={team.id}
                    className="flex cursor-pointer items-center gap-2 rounded px-2 py-1 text-sm hover:bg-muted/40"
                  >
                    <input
                      type="checkbox"
                      className="h-4 w-4 accent-emerald-500"
                      checked={selectedTeams.includes(team.id)}
                      onChange={(event) => {
                        setSelectedTeams((current) =>
                          event.target.checked
                            ? [...current, team.id]
                            : current.filter((id) => id !== team.id),
                        );
                      }}
                    />
                    {team.name}
                  </label>
                ))}
              </div>
            )}
          </div>
          <div className="flex items-center justify-between rounded-md border p-3">
            <div>
              <p className="text-sm font-medium">Automatic analysis</p>
              <p className="text-xs text-muted-foreground">
                Analyze every push and pull request automatically.
              </p>
            </div>
            <Switch checked={autoAnalysis} onCheckedChange={setAutoAnalysis} />
          </div>
          {formError ? <p className="text-sm text-red-400">{formError}</p> : null}
          <div className="flex justify-end gap-2">
            <Button variant="outline" onClick={onClose}>
              Cancel
            </Button>
            <Button onClick={save} disabled={saving}>
              {saving ? "Saving…" : project ? "Save changes" : "Create project"}
            </Button>
          </div>
        </div>
      </DialogContent>
    </Dialog>
  );
}
