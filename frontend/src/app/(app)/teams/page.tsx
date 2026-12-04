"use client";

import { useCallback, useEffect, useMemo, useState } from "react";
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
import { ScrollArea } from "@/components/ui/scroll-area";
import {
  Select,
  SelectContent,
  SelectItem,
  SelectTrigger,
  SelectValue,
} from "@/components/ui/select";
import { Badge } from "@/components/ui/badge";
import { ScoreBadge } from "@/components/score-badge";
import { SeverityBadge } from "@/components/severity-badge";
import { LoadingSpinner, ErrorState, EmptyState, LoadingRows } from "@/components/states";
import { api } from "@/lib/api";
import { formatDateTime, formatRelative } from "@/lib/format";
import type { PagedResponse, TeamDetailDto, TeamDto, UserDto } from "@/lib/types";
import {
  Check,
  ChevronsUpDown,
  Pencil,
  Plus,
  Search,
  Settings2,
  Trash2,
  UserPlus,
  UserRound,
  Users,
} from "lucide-react";

export default function TeamsPage() {
  const [data, setData] = useState<PagedResponse<TeamDto> | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [search, setSearch] = useState("");
  const [statusFilter, setStatusFilter] = useState<string>("ALL");
  const [page, setPage] = useState(0);
  const [pageInput, setPageInput] = useState(0);

  const [createOpen, setCreateOpen] = useState(false);
  const [createName, setCreateName] = useState("");
  const [createDescription, setCreateDescription] = useState("");
  const [createError, setCreateError] = useState<string | null>(null);
  const [creating, setCreating] = useState(false);

  const [selectedTeamId, setSelectedTeamId] = useState<number | null>(null);
  const [detailTeam, setDetailTeam] = useState<TeamDetailDto | null>(null);
  const [deleteTeam, setDeleteTeam] = useState<TeamDto | null>(null);

  const load = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const result = await api.get<PagedResponse<TeamDto>>("/api/teams", {
        search,
        status: statusFilter === "ALL" ? undefined : statusFilter,
        page: pageInput,
        size: 12,
      });
      setData(result);
      setPage(result.page);
    } catch (exception) {
      setError(exception instanceof Error ? exception.message : "Failed to load teams");
    } finally {
      setLoading(false);
    }
  }, [search, statusFilter, pageInput]);

  useEffect(() => {
    load();
  }, [load]);

  const handleCreate = async () => {
    setCreating(true);
    setCreateError(null);
    try {
      await api.post("/api/teams", {
        name: createName.trim(),
        description: createDescription.trim() || null,
      });
      setCreateOpen(false);
      setCreateName("");
      setCreateDescription("");
      load();
    } catch (exception) {
      setCreateError(exception instanceof Error ? exception.message : "Failed to create the team");
    } finally {
      setCreating(false);
    }
  };

  const handleDelete = async () => {
    if (!deleteTeam) return;
    try {
      await api.delete(`/api/teams/${deleteTeam.id}`);
    } catch (exception) {
      setError(exception instanceof Error ? exception.message : "Failed to delete the team");
    } finally {
      setDeleteTeam(null);
      load();
    }
  };

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <h1 className="text-2xl font-semibold tracking-tight">Teams</h1>
          <p className="text-sm text-muted-foreground">
            Organize employees into teams and assign them to projects.
          </p>
        </div>
        <Button onClick={() => setCreateOpen(true)}>
          <Plus className="mr-2 h-4 w-4" />
          Create team
        </Button>
      </div>

      <div className="flex flex-wrap items-center gap-3">
        <div className="relative min-w-56 flex-1">
          <Search className="absolute left-2.5 top-2.5 h-4 w-4 text-muted-foreground" />
          <Input
            value={search}
            onChange={(e) => {
              setSearch(e.target.value);
              setPageInput(0);
            }}
            placeholder="Search teams…"
            className="pl-8"
          />
        </div>
        <Select
          value={statusFilter}
          onValueChange={(value) => {
            setStatusFilter(value);
            setPageInput(0);
          }}
        >
          <SelectTrigger className="w-36">
            <SelectValue />
          </SelectTrigger>
          <SelectContent>
            <SelectItem value="ALL">All statuses</SelectItem>
            <SelectItem value="ACTIVE">Active</SelectItem>
            <SelectItem value="INACTIVE">Inactive</SelectItem>
            <SelectItem value="ARCHIVED">Archived</SelectItem>
          </SelectContent>
        </Select>
      </div>

      {loading ? <LoadingRows rows={4} /> : null}
      {!loading && error ? <ErrorState description={error} onRetry={load} /> : null}
      {!loading && !error && data ? (
        data.content.length === 0 ? (
          <EmptyState
            icon={Users}
            title="No teams found"
            description="Create your first team to group employees and assign projects."
            action={
              <Button size="sm" onClick={() => setCreateOpen(true)}>
                <Plus className="mr-2 h-4 w-4" />
                Create team
              </Button>
            }
          />
        ) : (
          <>
            <div className="grid gap-4 sm:grid-cols-2 xl:grid-cols-3">
              {data.content.map((team) => (
                <Card
                  key={team.id}
                  className="cursor-pointer transition-colors hover:border-zinc-600"
                  onClick={() => setSelectedTeamId(team.id)}
                >
                  <CardContent className="space-y-3 p-5">
                    <div className="flex items-start justify-between gap-2">
                      <div className="min-w-0">
                        <p className="truncate font-semibold">{team.name}</p>
                        <p className="line-clamp-2 min-h-8 text-sm text-muted-foreground">
                          {team.description ?? "No description"}
                        </p>
                      </div>
                      <div className="flex shrink-0 items-center gap-1">
                        <Badge
                          variant="outline"
                          className={
                            team.status === "ACTIVE"
                              ? "bg-emerald-500/10 text-emerald-400"
                              : "bg-zinc-500/10 text-zinc-400"
                          }
                        >
                          {team.status}
                        </Badge>
                        <button
                          className="rounded p-1 text-muted-foreground hover:bg-zinc-800 hover:text-red-400"
                          onClick={(event) => {
                            event.stopPropagation();
                            setDeleteTeam(team);
                          }}
                          aria-label={`Delete ${team.name}`}
                        >
                          <Trash2 className="h-3.5 w-3.5" />
                        </button>
                      </div>
                    </div>
                    <div className="grid grid-cols-2 gap-2 text-sm">
                      <div>
                        <p className="text-xs text-muted-foreground">Team lead</p>
                        <p className="truncate">{team.leadName ?? "—"}</p>
                      </div>
                      <div>
                        <p className="text-xs text-muted-foreground">Members</p>
                        <p className="tabular-nums">{team.memberCount}</p>
                      </div>
                      <div>
                        <p className="text-xs text-muted-foreground">Projects</p>
                        <p className="tabular-nums">{team.projectCount}</p>
                      </div>
                      <div>
                        <p className="text-xs text-muted-foreground">Avg quality</p>
                        <ScoreBadge score={team.avgQualityScore} />
                      </div>
                    </div>
                  </CardContent>
                </Card>
              ))}
            </div>
            <div className="flex items-center justify-between text-sm text-muted-foreground">
              <span>
                Page {data.page + 1} of {Math.max(1, data.totalPages)} · {data.totalElements} teams
              </span>
              <div className="flex gap-2">
                <Button variant="outline" size="sm" disabled={data.page <= 0} onClick={() => setPageInput(data.page - 1)}>
                  Previous
                </Button>
                <Button
                  variant="outline"
                  size="sm"
                  disabled={data.page >= data.totalPages - 1}
                  onClick={() => setPageInput(data.page + 1)}
                >
                  Next
                </Button>
              </div>
            </div>
          </>
        )
      ) : null}

      {/* Create team dialog */}
      <Dialog open={createOpen} onOpenChange={setCreateOpen}>
        <DialogContent className="sm:max-w-md">
          <DialogHeader>
            <DialogTitle>Create team</DialogTitle>
            <DialogDescription>
              Teams group employees; projects are assigned to one or more teams.
            </DialogDescription>
          </DialogHeader>
          <div className="space-y-4">
            <div className="space-y-2">
              <Label htmlFor="team-name">Team name</Label>
              <Input
                id="team-name"
                value={createName}
                onChange={(e) => setCreateName(e.target.value)}
                placeholder="e.g. Platform"
              />
            </div>
            <div className="space-y-2">
              <Label htmlFor="team-description">Description (optional)</Label>
              <Input
                id="team-description"
                value={createDescription}
                onChange={(e) => setCreateDescription(e.target.value)}
                placeholder="What does this team work on?"
              />
            </div>
            {createError ? <p className="text-sm text-red-400">{createError}</p> : null}
            <div className="flex justify-end gap-2">
              <Button variant="outline" onClick={() => setCreateOpen(false)}>
                Cancel
              </Button>
              <Button onClick={handleCreate} disabled={creating || !createName.trim()}>
                Create
              </Button>
            </div>
          </div>
        </DialogContent>
      </Dialog>

      {/* Team detail modal */}
      {selectedTeamId !== null ? (
        <TeamDetailModal
          teamId={selectedTeamId}
          onClose={() => {
            setSelectedTeamId(null);
            setDetailTeam(null);
            load();
          }}
          onEdit={(updated) => setDetailTeam(updated)}
        />
      ) : null}

      {/* Delete confirmation */}
      <AlertDialog open={Boolean(deleteTeam)} onOpenChange={(open) => !open && setDeleteTeam(null)}>
        <AlertDialogContent>
          <AlertDialogHeader>
            <AlertDialogTitle>Delete team “{deleteTeam?.name}”?</AlertDialogTitle>
            <AlertDialogDescription>
              The team, its memberships and its project assignments are removed. Analyses and
              commits are not affected.
            </AlertDialogDescription>
          </AlertDialogHeader>
          <AlertDialogFooter>
            <AlertDialogCancel>Cancel</AlertDialogCancel>
            <AlertDialogAction
              className="bg-red-600 text-white hover:bg-red-700"
              onClick={handleDelete}
            >
              Delete team
            </AlertDialogAction>
          </AlertDialogFooter>
        </AlertDialogContent>
      </AlertDialog>
    </div>
  );
}

const emptyDetail = {} as TeamDetailDto;

function TeamDetailModal({
  teamId,
  onClose,
  onEdit,
}: {
  teamId: number;
  onClose: () => void;
  onEdit: (team: TeamDetailDto) => void;
}) {
  const [detail, setDetail] = useState<TeamDetailDto | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [configure, setConfigure] = useState(false);
  const [users, setUsers] = useState<UserDto[]>([]);
  const [editName, setEditName] = useState("");
  const [editDescription, setEditDescription] = useState("");
  const [leadSearch, setLeadSearch] = useState("");
  const [leadOpen, setLeadOpen] = useState(false);

  const load = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const result = await api.get<TeamDetailDto>(`/api/teams/${teamId}`);
      setDetail(result);
      setEditName(result.name);
      setEditDescription(result.description ?? "");
    } catch (exception) {
      setError(exception instanceof Error ? exception.message : "Failed to load the team");
    } finally {
      setLoading(false);
    }
  }, [teamId]);

  useEffect(() => {
    load();
  }, [load]);

  const loadUsers = useCallback(async () => {
    try {
      const result = await api.get<PagedResponse<UserDto>>("/api/users", { size: 100 });
      setUsers(result.content);
    } catch {
      setUsers([]);
    }
  }, []);

  useEffect(() => {
    if (configure) {
      loadUsers();
    }
  }, [configure, loadUsers]);

  const memberIds = useMemo(() => new Set(detail?.members.map((m) => m.userId) ?? []), [detail]);
  const addableUsers = users.filter((user) => !memberIds.has(user.id));
  const leadCandidates = detail?.members ?? [];

  const addToTeam = async (userId: number) => {
    try {
      await api.post(`/api/teams/${teamId}/members/${userId}`);
      load();
    } catch (exception) {
      setError(exception instanceof Error ? exception.message : "Failed to add the member");
    }
  };

  const removeFromTeam = async (userId: number) => {
    try {
      await api.delete(`/api/teams/${teamId}/members/${userId}`);
      load();
    } catch (exception) {
      setError(exception instanceof Error ? exception.message : "Failed to remove the member");
    }
  };

  const setLead = async (userId: number) => {
    try {
      await api.put(`/api/teams/${teamId}/lead`, { userId });
      setLeadOpen(false);
      load();
    } catch (exception) {
      setError(exception instanceof Error ? exception.message : "Failed to set the team lead");
    }
  };

  const updateTeam = async () => {
    try {
      await api.patch(`/api/teams/${teamId}`, {
        name: editName.trim(),
        description: editDescription,
      });
      load();
    } catch (exception) {
      setError(exception instanceof Error ? exception.message : "Failed to update the team");
    }
  };

  return (
    <Dialog open onOpenChange={(open) => !open && onClose()}>
      <DialogContent className="max-w-3xl overflow-hidden p-0 sm:max-w-4xl">
        <ScrollArea className="max-h-[85vh]">
          <div className="space-y-6 p-6">
            <DialogHeader className="space-y-1 text-left">
              <DialogTitle className="flex flex-wrap items-center gap-3 text-xl">
                <Users className="h-5 w-5 text-emerald-400" />
                {detail?.name ?? "Team"}
                {detail ? (
                  <Badge variant="outline" className="bg-zinc-800">
                    {detail.status}
                  </Badge>
                ) : null}
                <Button
                  variant="outline"
                  size="sm"
                  className="ml-auto"
                  onClick={() => setConfigure(!configure)}
                >
                  <Settings2 className="mr-2 h-3.5 w-3.5" />
                  {configure ? "Done" : "Configure"}
                </Button>
              </DialogTitle>
              {detail?.description ? (
                <DialogDescription className="text-left">
                  {detail.description}
                </DialogDescription>
              ) : null}
            </DialogHeader>

            {loading ? <LoadingSpinner label="Loading team…" /> : null}
            {error ? <ErrorState description={error} onRetry={load} /> : null}

            {detail ? (
              <>
                {configure ? (
                  <section className="space-y-4 rounded-lg border border-emerald-500/30 bg-emerald-500/5 p-4">
                    <h3 className="flex items-center gap-2 text-sm font-medium">
                      <Pencil className="h-4 w-4" />
                      Team configuration
                    </h3>
                    <div className="grid gap-3 sm:grid-cols-2">
                      <div className="space-y-1">
                        <Label className="text-xs">Team name</Label>
                        <Input value={editName} onChange={(e) => setEditName(e.target.value)} />
                      </div>
                      <div className="space-y-1">
                        <Label className="text-xs">Description</Label>
                        <Input
                          value={editDescription}
                          onChange={(e) => setEditDescription(e.target.value)}
                        />
                      </div>
                    </div>
                    <Button size="sm" onClick={updateTeam} disabled={!editName.trim()}>
                      Save changes
                    </Button>

                    <Separator />

                    {/* Add employees */}
                    <div className="space-y-2">
                      <h4 className="flex items-center gap-2 text-sm font-medium">
                        <UserPlus className="h-4 w-4" />
                        Add employees
                      </h4>
                      {addableUsers.length === 0 ? (
                        <p className="text-xs text-muted-foreground">
                          All users are already members of this team.
                        </p>
                      ) : (
                        <div className="max-h-44 space-y-1 overflow-y-auto rounded-md border p-2">
                          {addableUsers.map((user) => (
                            <div
                              key={user.id}
                              className="flex items-center justify-between gap-2 rounded px-2 py-1.5 text-sm hover:bg-muted/40"
                            >
                              <span className="min-w-0 truncate">
                                {user.fullName}
                                <span className="ml-2 text-xs text-muted-foreground">{user.email}</span>
                              </span>
                              <Button size="sm" variant="outline" onClick={() => addToTeam(user.id)}>
                                Add
                              </Button>
                            </div>
                          ))}
                        </div>
                      )}
                    </div>

                    {/* Team lead selector */}
                    <div className="space-y-2">
                      <h4 className="text-sm font-medium">Team lead</h4>
                      <Popover open={leadOpen} onOpenChange={setLeadOpen}>
                        <PopoverTrigger asChild>
                          <Button variant="outline" size="sm" className="w-64 justify-between">
                            {detail.lead ? detail.lead.fullName : "Select a lead"}
                            <ChevronsUpDown className="ml-2 h-3.5 w-3.5 opacity-50" />
                          </Button>
                        </PopoverTrigger>
                        <PopoverContent className="w-64 p-0" align="start">
                          <Command>
                            <CommandInput
                              value={leadSearch}
                              onValueChange={setLeadSearch}
                              placeholder="Search members…"
                            />
                            <CommandList>
                              <CommandEmpty>No member found.</CommandEmpty>
                              <CommandGroup>
                                {leadCandidates
                                  .filter((member) =>
                                    member.fullName.toLowerCase().includes(leadSearch.toLowerCase()),
                                  )
                                  .map((member) => (
                                    <CommandItem key={member.userId} onSelect={() => setLead(member.userId)}>
                                      <Check className="mr-2 h-3.5 w-3.5" />
                                      {member.fullName}
                                      {member.isLead ? (
                                        <Badge className="ml-auto" variant="outline">
                                          current
                                        </Badge>
                                      ) : null}
                                    </CommandItem>
                                  ))}
                              </CommandGroup>
                            </CommandList>
                          </Command>
                        </PopoverContent>
                      </Popover>
                    </div>
                  </section>
                ) : null}

                {/* Team overview */}
                <section className="grid grid-cols-2 gap-3 sm:grid-cols-4">
                  <Stat label="Members" value={detail.stats.memberCount} />
                  <Stat label="Projects" value={detail.stats.projectCount} />
                  <Stat label="Total commits" value={detail.stats.totalCommits} />
                  <div>
                    <p className="text-xs text-muted-foreground">Avg quality</p>
                    <ScoreBadge score={detail.stats.avgQualityScore} className="text-lg" />
                  </div>
                </section>

                <section className="grid grid-cols-2 gap-3">
                  <Stat label="Open findings" value={detail.stats.openFindings} />
                  <div>
                    <p className="text-xs text-muted-foreground">Critical findings</p>
                    <p
                      className={`text-xl font-semibold tabular-nums ${
                        detail.stats.criticalFindings > 0 ? "text-red-400" : ""
                      }`}
                    >
                      {detail.stats.criticalFindings}
                    </p>
                  </div>
                </section>

                {/* Members */}
                <section>
                  <h3 className="mb-2 text-sm font-medium text-muted-foreground">
                    Members ({detail.members.length})
                  </h3>
                  <div className="overflow-hidden rounded-md border">
                    <table className="w-full text-sm">
                      <tbody className="divide-y divide-border">
                        {detail.members.map((member) => (
                          <tr key={member.userId} className="hover:bg-muted/30">
                            <td className="px-3 py-2">
                              <div className="flex items-center gap-2">
                                <UserRound className="h-4 w-4 text-muted-foreground" />
                                <div className="min-w-0">
                                  <p className="truncate">
                                    {member.fullName}
                                    {member.isLead ? (
                                      <Badge className="ml-2" variant="outline">
                                        lead
                                      </Badge>
                                    ) : null}
                                  </p>
                                  <p className="truncate text-xs text-muted-foreground">
                                    {member.email}
                                    {member.githubLogin ? ` · @${member.githubLogin}` : ""}
                                  </p>
                                </div>
                              </div>
                            </td>
                            <td className="px-3 py-2 text-right text-xs text-muted-foreground">
                              {formatRelative(member.joinedAt)}
                            </td>
                            {configure && !member.isLead ? (
                              <td className="px-3 py-2 text-right">
                                <Button
                                  size="sm"
                                  variant="ghost"
                                  className="text-red-400 hover:text-red-300"
                                  onClick={() => removeFromTeam(member.userId)}
                                >
                                  <Trash2 className="h-3.5 w-3.5" />
                                </Button>
                              </td>
                            ) : (
                              <td className="w-0" />
                            )}
                          </tr>
                        ))}
                      </tbody>
                    </table>
                  </div>
                </section>

                {/* Assigned projects */}
                <section>
                  <h3 className="mb-2 text-sm font-medium text-muted-foreground">
                    Assigned projects ({detail.projects.length})
                  </h3>
                  {detail.projects.length === 0 ? (
                    <p className="text-sm text-muted-foreground">
                      No projects are assigned to this team yet.
                    </p>
                  ) : (
                    <div className="grid gap-2 sm:grid-cols-2">
                      {detail.projects.map((project) => (
                        <div
                          key={project.projectId}
                          className="flex items-center justify-between gap-2 rounded-md border px-3 py-2"
                        >
                          <div className="min-w-0">
                            <p className="truncate text-sm font-medium">{project.name}</p>
                            <p className="truncate text-xs text-muted-foreground">
                              {project.repositoryFullName ?? "no repository"}
                            </p>
                          </div>
                          <ScoreBadge score={project.avgQualityScore} />
                        </div>
                      ))}
                    </div>
                  )}
                </section>

                {/* Recent activities */}
                <section>
                  <h3 className="mb-2 text-sm font-medium text-muted-foreground">
                    Recent activities
                  </h3>
                  {detail.recentActivities.length === 0 ? (
                    <p className="text-sm text-muted-foreground">No recent activity.</p>
                  ) : (
                    <div className="max-h-64 space-y-1 overflow-y-auto">
                      {detail.recentActivities.map((activity, index) => (
                        <div key={index} className="rounded-md border px-3 py-2 text-sm">
                          <div className="flex items-center justify-between gap-2">
                            <p className="truncate">{activity.title}</p>
                            <span className="shrink-0 text-xs text-muted-foreground">
                              {formatDateTime(activity.timestamp)}
                            </span>
                          </div>
                          <p className="truncate text-xs text-muted-foreground">
                            {activity.description}
                          </p>
                        </div>
                      ))}
                    </div>
                  )}
                </section>

                <div className="flex items-center justify-between text-xs text-muted-foreground">
                  <span>Created {formatDateTime(detail.createdAt)}</span>
                  <span>Updated {formatDateTime(detail.updatedAt)}</span>
                </div>
              </>
            ) : null}
          </div>
        </ScrollArea>
      </DialogContent>
    </Dialog>
  );
}

function Stat({ label, value }: { label: string; value: number }) {
  return (
    <div>
      <p className="text-xs text-muted-foreground">{label}</p>
      <p className="text-xl font-semibold tabular-nums">{value}</p>
    </div>
  );
}

function Separator() {
  return <div className="border-t" />;
}
