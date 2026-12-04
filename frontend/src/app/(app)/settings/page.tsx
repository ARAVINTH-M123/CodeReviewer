"use client";

import { useCallback, useEffect, useState } from "react";
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from "@/components/ui/card";
import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";
import { Label } from "@/components/ui/label";
import { Badge } from "@/components/ui/badge";
import { Switch } from "@/components/ui/switch";
import {
  Select,
  SelectContent,
  SelectItem,
  SelectTrigger,
  SelectValue,
} from "@/components/ui/select";
import {
  Table,
  TableBody,
  TableCell,
  TableHead,
  TableHeader,
  TableRow,
} from "@/components/ui/table";
import {
  Dialog,
  DialogContent,
  DialogDescription,
  DialogHeader,
  DialogTitle,
} from "@/components/ui/dialog";
import { LoadingSpinner, ErrorState, EmptyState, LoadingRows } from "@/components/states";
import { api } from "@/lib/api";
import { useAuth } from "@/lib/auth";
import { formatDateTime } from "@/lib/format";
import type {
  AuditLogDto,
  GitHubInstallationUrlDto,
  GitHubStatusDto,
  PagedResponse,
  SyncedRepositoryDto,
  UserDto,
} from "@/lib/types";
import {
  Check,
  CircleAlert,
  ExternalLink,
  Github,
  Globe,
  KeyRound,
  LockKeyhole,
  Plus,
  RefreshCw,
  ScrollText,
  Users,
} from "lucide-react";

type Tab = "account" | "users" | "github" | "audit";

export default function SettingsPage() {
  const [tab, setTab] = useState<Tab>(() => {
    if (typeof window === "undefined") return "account";
    return new URLSearchParams(window.location.search).get("tab") === "github"
      ? "github"
      : "account";
  });

  return (
    <div className="space-y-6">
      <div>
        <h1 className="text-2xl font-semibold tracking-tight">Settings</h1>
        <p className="text-sm text-muted-foreground">
          Manage your account, employees, the GitHub connection and the audit trail.
        </p>
      </div>
      <div className="flex flex-wrap gap-2">
        {(
          [
            ["account", "Account"],
            ["users", "Employees"],
            ["github", "GitHub"],
            ["audit", "Audit log"],
          ] as [Tab, string][]
        ).map(([value, label]) => (
          <Button
            key={value}
            variant={tab === value ? "default" : "outline"}
            size="sm"
            onClick={() => setTab(value)}
          >
            {label}
          </Button>
        ))}
      </div>
      {tab === "account" ? <AccountPanel /> : null}
      {tab === "users" ? <UsersPanel /> : null}
      {tab === "github" ? <GitHubPanel /> : null}
      {tab === "audit" ? <AuditPanel /> : null}
    </div>
  );
}

function AccountPanel() {
  const { user, updateUser, refreshUser } = useAuth();
  const [currentPassword, setCurrentPassword] = useState("");
  const [newPassword, setNewPassword] = useState("");
  const [confirmPassword, setConfirmPassword] = useState("");
  const [message, setMessage] = useState<string | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [saving, setSaving] = useState(false);

  const changePassword = async () => {
    setError(null);
    setMessage(null);
    if (newPassword.length < 8) {
      setError("The new password must be at least 8 characters long.");
      return;
    }
    if (newPassword !== confirmPassword) {
      setError("The passwords do not match.");
      return;
    }
    setSaving(true);
    try {
      await api.post("/api/auth/change-password", { currentPassword, newPassword });
      setMessage("Password updated.");
      setCurrentPassword("");
      setNewPassword("");
      setConfirmPassword("");
    } catch (exception) {
      setError(exception instanceof Error ? exception.message : "Password change failed");
    } finally {
      setSaving(false);
    }
  };

  return (
    <div className="grid gap-4 lg:grid-cols-2">
      <Card>
        <CardHeader>
          <CardTitle className="flex items-center gap-2 text-base">
            <Users className="h-4 w-4" />
            Profile
          </CardTitle>
          <CardDescription>Your account details.</CardDescription>
        </CardHeader>
        <CardContent className="space-y-3 text-sm">
          <div className="flex justify-between gap-2">
            <span className="text-muted-foreground">Name</span>
            <span>{user?.fullName ?? "—"}</span>
          </div>
          <div className="flex justify-between gap-2">
            <span className="text-muted-foreground">Email</span>
            <span>{user?.email ?? "—"}</span>
          </div>
          <div className="flex justify-between gap-2">
            <span className="text-muted-foreground">Role</span>
            <Badge variant="outline">{user?.role}</Badge>
          </div>
          <div className="flex justify-between gap-2">
            <span className="text-muted-foreground">GitHub login</span>
            <span>{user?.githubLogin ? `@${user.githubLogin}` : "not linked"}</span>
          </div>
          <Button variant="outline" size="sm" onClick={() => refreshUser()}>
            <RefreshCw className="mr-2 h-3.5 w-3.5" />
            Refresh
          </Button>
        </CardContent>
      </Card>

      <Card>
        <CardHeader>
          <CardTitle className="flex items-center gap-2 text-base">
            <KeyRound className="h-4 w-4" />
            Change password
          </CardTitle>
          <CardDescription>Choose a new password for your account.</CardDescription>
        </CardHeader>
        <CardContent className="space-y-4">
          <div className="space-y-2">
            <Label htmlFor="current">Current password</Label>
            <Input
              id="current"
              type="password"
              value={currentPassword}
              onChange={(e) => setCurrentPassword(e.target.value)}
            />
          </div>
          <div className="space-y-2">
            <Label htmlFor="new">New password</Label>
            <Input
              id="new"
              type="password"
              value={newPassword}
              onChange={(e) => setNewPassword(e.target.value)}
            />
          </div>
          <div className="space-y-2">
            <Label htmlFor="confirm">Confirm new password</Label>
            <Input
              id="confirm"
              type="password"
              value={confirmPassword}
              onChange={(e) => setConfirmPassword(e.target.value)}
            />
          </div>
          {error ? <p className="text-sm text-red-400">{error}</p> : null}
          {message ? <p className="text-sm text-emerald-400">{message}</p> : null}
          <Button onClick={changePassword} disabled={saving || !currentPassword || !newPassword}>
            {saving ? "Saving…" : "Update password"}
          </Button>
        </CardContent>
      </Card>
    </div>
  );
}

function UsersPanel() {
  const [data, setData] = useState<PagedResponse<UserDto> | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [search, setSearch] = useState("");
  const [page, setPage] = useState(0);
  const [createOpen, setCreateOpen] = useState(false);
  const { user: currentUser } = useAuth();

  const load = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const result = await api.get<PagedResponse<UserDto>>("/api/users", {
        search,
        page,
        size: 10,
      });
      setData(result);
    } catch (exception) {
      setError(exception instanceof Error ? exception.message : "Failed to load users");
    } finally {
      setLoading(false);
    }
  }, [search, page]);

  useEffect(() => {
    load();
  }, [load]);

  return (
    <Card>
      <CardHeader>
        <CardTitle className="flex items-center justify-between text-base">
          <span className="flex items-center gap-2">
            <Users className="h-4 w-4" />
            Employees &amp; managers
          </span>
          <Button size="sm" onClick={() => setCreateOpen(true)}>
            <Plus className="mr-2 h-3.5 w-3.5" />
            Create account
          </Button>
        </CardTitle>
        <CardDescription>
          Employees are created by managers; there is no public registration.
        </CardDescription>
      </CardHeader>
      <CardContent className="space-y-4">
        <Input
          value={search}
          onChange={(e) => {
            setSearch(e.target.value);
            setPage(0);
          }}
          placeholder="Search name, email or GitHub login…"
          className="max-w-sm"
        />
        {loading ? <LoadingRows rows={5} /> : null}
        {error ? <ErrorState description={error} onRetry={load} /> : null}
        {!loading && !error && data ? (
          data.content.length === 0 ? (
            <EmptyState icon={Users} title="No users found" />
          ) : (
            <>
              <div className="overflow-hidden rounded-lg border">
                <Table>
                  <TableHeader>
                    <TableRow className="bg-muted/50 hover:bg-muted/50">
                      <TableHead>Name</TableHead>
                      <TableHead className="hidden sm:table-cell">Email</TableHead>
                      <TableHead>Role</TableHead>
                      <TableHead className="hidden md:table-cell">GitHub</TableHead>
                      <TableHead>Status</TableHead>
                      <TableHead className="hidden lg:table-cell">Created</TableHead>
                    </TableRow>
                  </TableHeader>
                  <TableBody>
                    {data.content.map((user) => (
                      <TableRow key={user.id}>
                        <TableCell>
                          {user.fullName}
                          {user.id === currentUser?.id ? (
                            <span className="ml-2 text-xs text-muted-foreground">(you)</span>
                          ) : null}
                        </TableCell>
                        <TableCell className="hidden text-muted-foreground sm:table-cell">
                          {user.email}
                        </TableCell>
                        <TableCell>
                          <Badge variant="outline">{user.role}</Badge>
                        </TableCell>
                        <TableCell className="hidden text-muted-foreground md:table-cell">
                          {user.githubLogin ? `@${user.githubLogin}` : "—"}
                        </TableCell>
                        <TableCell>
                          {user.enabled ? (
                            <Badge variant="outline" className="bg-emerald-500/10 text-emerald-400">
                              enabled
                            </Badge>
                          ) : (
                            <Badge variant="outline" className="bg-zinc-600/20 text-zinc-400">
                              disabled
                            </Badge>
                          )}
                        </TableCell>
                        <TableCell className="hidden text-xs text-muted-foreground lg:table-cell">
                          {formatDateTime(user.createdAt)}
                        </TableCell>
                      </TableRow>
                    ))}
                  </TableBody>
                </Table>
              </div>
              <div className="flex items-center justify-between text-sm text-muted-foreground">
                <span>
                  Page {data.page + 1} of {Math.max(1, data.totalPages)} · {data.totalElements} users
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
      </CardContent>

      {createOpen ? (
        <CreateUserDialog
          onClose={() => {
            setCreateOpen(false);
            load();
          }}
        />
      ) : null}
    </Card>
  );
}

function CreateUserDialog({ onClose }: { onClose: () => void }) {
  const [fullName, setFullName] = useState("");
  const [email, setEmail] = useState("");
  const [password, setPassword] = useState("");
  const [githubLogin, setGithubLogin] = useState("");
  const [role, setRole] = useState("EMPLOYEE");
  const [error, setError] = useState<string | null>(null);
  const [saving, setSaving] = useState(false);

  const create = async () => {
    setError(null);
    if (password.length < 8) {
      setError("The initial password must be at least 8 characters long.");
      return;
    }
    setSaving(true);
    try {
      await api.post("/api/users", {
        fullName: fullName.trim(),
        email: email.trim(),
        password,
        role,
        githubLogin: githubLogin.trim() || null,
      });
      onClose();
    } catch (exception) {
      setError(exception instanceof Error ? exception.message : "Failed to create the user");
    } finally {
      setSaving(false);
    }
  };

  return (
    <Dialog open onOpenChange={(open) => !open && onClose()}>
      <DialogContent className="sm:max-w-md">
        <DialogHeader>
          <DialogTitle>Create account</DialogTitle>
          <DialogDescription>
            The user must change the initial password on first sign-in.
          </DialogDescription>
        </DialogHeader>
        <div className="space-y-4">
          <div className="space-y-2">
            <Label>Full name</Label>
            <Input value={fullName} onChange={(e) => setFullName(e.target.value)} placeholder="Jane Doe" />
          </div>
          <div className="space-y-2">
            <Label>Email</Label>
            <Input
              type="email"
              value={email}
              onChange={(e) => setEmail(e.target.value)}
              placeholder="jane@company.com"
            />
          </div>
          <div className="space-y-2">
            <Label>Initial password</Label>
            <Input
              type="text"
              value={password}
              onChange={(e) => setPassword(e.target.value)}
              placeholder="At least 8 characters"
            />
          </div>
          <div className="space-y-2">
            <Label>GitHub login (optional)</Label>
            <Input
              value={githubLogin}
              onChange={(e) => setGithubLogin(e.target.value)}
              placeholder="janedoe"
            />
          </div>
          <div className="space-y-2">
            <Label>Role</Label>
            <Select value={role} onValueChange={setRole}>
              <SelectTrigger>
                <SelectValue />
              </SelectTrigger>
              <SelectContent>
                <SelectItem value="EMPLOYEE">Employee</SelectItem>
                <SelectItem value="MANAGER">Manager</SelectItem>
              </SelectContent>
            </Select>
          </div>
          {error ? <p className="text-sm text-red-400">{error}</p> : null}
          <div className="flex justify-end gap-2">
            <Button variant="outline" onClick={onClose}>
              Cancel
            </Button>
            <Button onClick={create} disabled={saving || !fullName.trim() || !email.trim()}>
              {saving ? "Creating…" : "Create account"}
            </Button>
          </div>
        </div>
      </DialogContent>
    </Dialog>
  );
}

function GitHubPanel() {
  const [status, setStatus] = useState<GitHubStatusDto | null>(null);
  const [repositories, setRepositories] = useState<SyncedRepositoryDto[]>([]);
  const [loading, setLoading] = useState(true);
  const [syncing, setSyncing] = useState(false);
  const [loadError, setLoadError] = useState<string | null>(null);
  const [syncError, setSyncError] = useState<string | null>(null);
  const [syncMessage, setSyncMessage] = useState<string | null>(null);
  const [installing, setInstalling] = useState(false);

  const load = useCallback(async (forceSync = false) => {
    setLoading(true);
    setLoadError(null);
    try {
      const result = await api.get<GitHubStatusDto>("/api/github/status");
      setStatus(result);
      if (new URLSearchParams(window.location.search).get("connected") === "1") {
        setSyncMessage("GitHub installation connected and repositories synchronized.");
        window.history.replaceState({}, "", "/settings?tab=github");
      }
      if (!result.installations.some((installation) => installation.status === "ACTIVE")) {
        setRepositories([]);
        return true;
      }
      const syncedRepositories = await api.get<SyncedRepositoryDto[]>(
        "/api/github/repositories",
        { sync: forceSync },
      );
      const activeInstallationIds = new Set(
        result.installations
          .filter((installation) => installation.status === "ACTIVE")
          .map((installation) => installation.id),
      );
      setRepositories(
        syncedRepositories.filter(
          (repository) =>
            repository.installationId !== null &&
            activeInstallationIds.has(repository.installationId),
        ),
      );
      return true;
    } catch (exception) {
      setLoadError(
        exception instanceof Error ? exception.message : "Failed to load GitHub integration",
      );
      return false;
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    void load(true);
  }, [load]);

  const synchronize = async () => {
    if (syncing) return;
    setSyncing(true);
    setSyncError(null);
    setSyncMessage(null);
    try {
      await api.post("/api/github/sync");
      const refreshed = await load();
      if (refreshed) {
        setSyncMessage("Synchronization completed. Newly granted repositories are now available.");
      } else {
        setSyncError("Synchronization completed, but repository data could not be refreshed.");
      }
    } catch (exception) {
      setSyncError(
        exception instanceof Error ? exception.message : "Repository synchronization failed",
      );
    } finally {
      setSyncing(false);
    }
  };

  const disconnect = async (installationId: number) => {
    if (!window.confirm("Uninstall Code Inspector from this GitHub account?")) return;
    setSyncing(true);
    setSyncError(null);
    setSyncMessage(null);
    try {
      await api.delete(`/api/github/installations/${installationId}`);
      const refreshed = await load();
      if (refreshed) {
        setSyncMessage("GitHub installation disconnected.");
      } else {
        setSyncError("The installation was disconnected, but its status could not be refreshed.");
      }
    } catch (exception) {
      setSyncError(
        exception instanceof Error ? exception.message : "Could not disconnect the installation",
      );
    } finally {
      setSyncing(false);
    }
  };

  const startInstallation = async () => {
    if (installing) return;
    setInstalling(true);
    setLoadError(null);
    try {
      const result = await api.post<GitHubInstallationUrlDto>("/api/github/install-url");
      window.location.assign(result.url);
    } catch (exception) {
      setLoadError(
        exception instanceof Error ? exception.message : "Could not start GitHub installation",
      );
      setInstalling(false);
    }
  };

  const activeInstallations =
    status?.installations.filter((installation) => installation.status === "ACTIVE") ?? [];
  const hasInstallations = Boolean(status && status.installations.length > 0);
  const connected = activeInstallations.length > 0;
  const pending = status?.installations.some((installation) => installation.status === "PENDING");
  const suspended = status?.installations.some((installation) => installation.status === "SUSPENDED");
  const connectionLabel = loadError
    ? "Connection Error"
    : !status
      ? "Checking connection"
      : connected
        ? "Connected"
        : pending
          ? "Pending installation"
          : suspended
            ? "Suspended"
            : "Not Connected";
  const connectionBadgeClass = loadError
    ? "border-red-500/30 bg-red-500/10 text-red-400"
    : connected
      ? "border-emerald-500/30 bg-emerald-500/10 text-emerald-400"
      : "border-zinc-500/30 bg-zinc-500/10 text-zinc-400";

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-start justify-between gap-4">
        <div>
          <h2 className="text-xl font-semibold tracking-tight">GitHub Integration</h2>
          <p className="mt-1 max-w-2xl text-sm text-muted-foreground">
            Connect your GitHub account to import repositories and automatically analyze your
            team&apos;s code.
          </p>
        </div>
        <Badge variant="outline" className={`gap-1.5 px-2.5 py-1 ${connectionBadgeClass}`}>
          {loadError ? (
            <CircleAlert className="h-3.5 w-3.5" />
          ) : connected ? (
            <Check className="h-3.5 w-3.5" />
          ) : null}
          {connectionLabel}
        </Badge>
      </div>

      {loadError ? (
        <ErrorState
          title="Unable to load GitHub integration"
          description={loadError}
          onRetry={() => load(true)}
        />
      ) : null}
      {!status && !loadError ? <LoadingSpinner label="Checking GitHub connection…" /> : null}

      {status && !loadError && !hasInstallations ? (
        <>
          {syncMessage ? (
            <div
              role="status"
              className="rounded-lg border border-emerald-500/30 bg-emerald-500/5 p-3 text-sm text-emerald-400"
            >
              {syncMessage}
            </div>
          ) : null}
          <Card className="overflow-hidden border-border/80 shadow-sm">
            <CardContent className="flex flex-col items-center px-6 py-10 text-center sm:px-10">
              <div className="mb-5 flex h-14 w-14 items-center justify-center rounded-2xl border bg-muted/50">
                <Github className="h-7 w-7" />
              </div>
              <h3 className="text-lg font-semibold">Connect your GitHub account</h3>
              <p className="mt-2 max-w-xl text-sm leading-6 text-muted-foreground">
                Install Code Inspector on your GitHub account or organization. Choose which
                repositories Code Inspector can access.
              </p>
              <Button
                className="mt-6"
                size="lg"
                onClick={startInstallation}
                disabled={!status.installationConfigured || installing}
              >
                <Github className="mr-2 h-4 w-4" />
                {installing ? "Preparing installation…" : "Install Code Inspector on GitHub"}
                {!installing ? <ExternalLink className="ml-1 h-4 w-4" /> : null}
              </Button>
              <p className="mt-3 text-xs text-muted-foreground">
                You&apos;ll be redirected to GitHub to authorize access.
              </p>
              {!status.installationConfigured ? (
                <p className="mt-3 text-xs text-amber-400">
                  The GitHub App is not configured for this environment.
                </p>
              ) : null}
            </CardContent>
          </Card>

          <div className="grid gap-4 sm:grid-cols-2">
            <Card className="shadow-sm">
              <CardContent className="flex items-center gap-4 py-5">
                <div className="rounded-lg border bg-muted/40 p-2.5">
                  <Github className="h-4 w-4 text-muted-foreground" />
                </div>
                <div>
                  <p className="text-sm text-muted-foreground">Total installations</p>
                  <p className="text-2xl font-semibold tabular-nums">
                    {status.installationCount}
                  </p>
                </div>
              </CardContent>
            </Card>
            <Card className="shadow-sm">
              <CardContent className="flex items-center gap-4 py-5">
                <div className="rounded-lg border bg-muted/40 p-2.5">
                  <LockKeyhole className="h-4 w-4 text-muted-foreground" />
                </div>
                <div>
                  <p className="text-sm text-muted-foreground">Synchronized repositories</p>
                  <p className="text-2xl font-semibold tabular-nums">
                    {status.installationCount === 0 ? 0 : status.repositoryCount}
                  </p>
                </div>
              </CardContent>
            </Card>
          </div>

          <Card className="shadow-sm">
            <CardHeader>
              <CardTitle className="text-base">How GitHub integration works</CardTitle>
              <CardDescription>
                Your repositories stay under your control; access is managed through the GitHub
                App installation.
              </CardDescription>
            </CardHeader>
            <CardContent>
              <ol className="grid gap-5 md:grid-cols-3">
                {[
                  {
                    title: "Connect GitHub",
                    description: "Authorize Code Inspector through GitHub.",
                  },
                  {
                    title: "Choose repositories",
                    description: "Select the repositories you want to analyze.",
                  },
                  {
                    title: "Start analyzing",
                    description:
                      "Your repositories synchronize and Code Inspector receives repository events automatically.",
                  },
                ].map((step, index) => (
                  <li key={step.title} className="flex gap-3">
                    <span className="flex h-7 w-7 shrink-0 items-center justify-center rounded-full border bg-muted/50 text-xs font-semibold">
                      {index + 1}
                    </span>
                    <div>
                      <p className="text-sm font-medium">{step.title}</p>
                      <p className="mt-1 text-sm leading-5 text-muted-foreground">
                        {step.description}
                      </p>
                    </div>
                  </li>
                ))}
              </ol>
            </CardContent>
          </Card>
        </>
      ) : null}

      {status && !loadError && hasInstallations ? (
        <>
          {syncError ? (
            <div
              role="alert"
              className="flex items-start gap-2 rounded-lg border border-red-500/30 bg-red-500/5 p-3 text-sm text-red-400"
            >
              <CircleAlert className="mt-0.5 h-4 w-4 shrink-0" />
              <span>{syncError}</span>
            </div>
          ) : null}
          {syncMessage ? (
            <div
              role="status"
              className="flex items-start gap-2 rounded-lg border border-emerald-500/30 bg-emerald-500/5 p-3 text-sm text-emerald-400"
            >
              <Check className="mt-0.5 h-4 w-4 shrink-0" />
              <span>{syncMessage}</span>
            </div>
          ) : null}

          <div className="grid gap-4 sm:grid-cols-2">
            <Card className="shadow-sm">
              <CardContent className="flex items-center gap-4 py-5">
                <div className="rounded-lg border bg-muted/40 p-2.5">
                  <Github className="h-4 w-4 text-muted-foreground" />
                </div>
                <div>
                  <p className="text-sm text-muted-foreground">Total installations</p>
                  <p className="text-2xl font-semibold tabular-nums">
                    {status.installationCount}
                  </p>
                </div>
              </CardContent>
            </Card>
            <Card className="shadow-sm">
              <CardContent className="flex items-center gap-4 py-5">
                <div className="rounded-lg border bg-muted/40 p-2.5">
                  <LockKeyhole className="h-4 w-4 text-muted-foreground" />
                </div>
                <div>
                  <p className="text-sm text-muted-foreground">Synchronized repositories</p>
                  <p className="text-2xl font-semibold tabular-nums">
                    {status.repositoryCount}
                  </p>
                </div>
              </CardContent>
            </Card>
          </div>

          <Card className="shadow-sm">
            <CardHeader className="flex flex-col gap-3 sm:flex-row sm:items-center sm:justify-between">
              <div>
                <CardTitle className="text-base">Connected GitHub accounts</CardTitle>
                <CardDescription className="mt-1">
                  Installation access and synchronization details.
                </CardDescription>
              </div>
              <div className="flex flex-wrap gap-2">
                {status.appConfigurationUrl ? (
                  <Button variant="outline" asChild>
                    <a
                      href={status.appConfigurationUrl}
                      target="_blank"
                      rel="noreferrer"
                    >
                      <ExternalLink className="mr-2 h-4 w-4" />
                      Manage repositories
                    </a>
                  </Button>
                ) : null}
                <Button onClick={synchronize} disabled={syncing || loading || !connected}>
                  <RefreshCw
                    className={`mr-2 h-4 w-4 ${syncing ? "animate-spin" : ""}`}
                  />
                  {syncing ? "Synchronizing…" : "Synchronize"}
                </Button>
              </div>
            </CardHeader>
            <CardContent className="grid gap-3 md:grid-cols-2">
              {status.installations.map((installation) => (
                <div
                  key={installation.id}
                  className="rounded-lg border bg-card p-4"
                >
                  <div className="flex flex-wrap items-start justify-between gap-3">
                    <div className="flex min-w-0 items-center gap-3">
                      <div className="rounded-lg border bg-muted/40 p-2">
                        {installation.accountType?.toUpperCase() === "ORGANIZATION" ? (
                          <Users className="h-4 w-4 text-muted-foreground" />
                        ) : (
                          <Github className="h-4 w-4 text-muted-foreground" />
                        )}
                      </div>
                      <div className="min-w-0">
                        <p className="truncate font-medium">
                          {installation.accountName || installation.accountLogin}
                        </p>
                        {installation.accountName ? (
                          <p className="text-xs text-muted-foreground">@{installation.accountLogin}</p>
                        ) : null}
                        <p className="text-xs text-muted-foreground">
                          {installation.accountType ?? "GitHub account"}
                        </p>
                      </div>
                    </div>
                    <Badge
                      variant="outline"
                      className={
                        installation.status === "ACTIVE"
                          ? "border-emerald-500/30 bg-emerald-500/10 text-emerald-400"
                          : installation.status === "SUSPENDED"
                            ? "border-amber-500/30 bg-amber-500/10 text-amber-400"
                            : "border-zinc-500/30 bg-zinc-500/10 text-zinc-400"
                      }
                    >
                      {installation.status === "ACTIVE"
                        ? "Active"
                        : installation.status === "SUSPENDED"
                          ? "Suspended"
                          : "Pending"}
                    </Badge>
                  </div>
                  <dl className="mt-4 grid grid-cols-2 gap-3 border-t pt-3 text-sm">
                    <div>
                      <dt className="text-xs text-muted-foreground">Repositories</dt>
                      <dd className="mt-1 font-medium tabular-nums">
                        {installation.repositoryCount}
                      </dd>
                    </div>
                    <div>
                      <dt className="text-xs text-muted-foreground">Installed</dt>
                      <dd className="mt-1 font-medium">
                        {formatDateTime(installation.installedAt)}
                      </dd>
                    </div>
                    <div className="col-span-2">
                      <dt className="text-xs text-muted-foreground">Last synchronized</dt>
                      <dd className="mt-1 font-medium">
                        {formatDateTime(installation.lastSyncedAt)}
                      </dd>
                    </div>
                  </dl>
                  <Button
                    className="mt-4"
                    variant="outline"
                    size="sm"
                    disabled={syncing}
                    onClick={() => disconnect(installation.id)}
                  >
                    Disconnect
                  </Button>
                </div>
              ))}
            </CardContent>
          </Card>

          <Card className="shadow-sm">
            <CardHeader>
              <CardTitle className="text-base">Synchronized repositories</CardTitle>
              <CardDescription>
                Repositories this GitHub App installation can access. Newly granted
                repositories can be imported after synchronization.
              </CardDescription>
            </CardHeader>
            <CardContent>
              {loading ? (
                <LoadingRows rows={3} />
              ) : repositories.length === 0 ? (
                <div className="rounded-lg border border-dashed px-5 py-10 text-center">
                  <Github className="mx-auto h-6 w-6 text-muted-foreground" />
                  <p className="mt-3 text-sm font-medium">No repositories synchronized yet</p>
                  <p className="mt-1 text-sm text-muted-foreground">
                    Synchronize to import repositories currently available to this installation.
                  </p>
                </div>
              ) : (
                <ul className="divide-y rounded-lg border">
                  {repositories.map((repository) => (
                    <li
                      key={repository.id}
                      className="flex flex-col gap-3 px-4 py-3 sm:flex-row sm:items-center sm:justify-between"
                    >
                      <div className="flex min-w-0 items-start gap-3">
                        <div className="mt-0.5 rounded-lg border bg-muted/40 p-2">
                          <Github className="h-4 w-4 text-muted-foreground" />
                        </div>
                        <div className="min-w-0">
                          <a
                            href={repository.htmlUrl}
                            target="_blank"
                            rel="noreferrer"
                            className="truncate font-medium hover:underline"
                          >
                            {repository.fullName}
                          </a>
                          <div className="mt-1 flex flex-wrap items-center gap-2">
                            <Badge variant="outline" className="gap-1 text-xs">
                              {repository.privateRepository ? (
                                <LockKeyhole className="h-3 w-3" />
                              ) : (
                                <Globe className="h-3 w-3" />
                              )}
                              {repository.privateRepository ? "Private" : "Public"}
                            </Badge>
                            {repository.language ? (
                              <Badge variant="outline" className="text-xs">
                                {repository.language}
                              </Badge>
                            ) : null}
                            <Badge
                              variant="outline"
                              className="gap-1 border-emerald-500/30 bg-emerald-500/10 text-emerald-400"
                            >
                              <Check className="h-3 w-3" />
                              Synchronized
                            </Badge>
                          </div>
                        </div>
                      </div>
                      <p className="shrink-0 text-xs text-muted-foreground sm:text-right">
                        Synced {formatDateTime(repository.syncedAt)}
                      </p>
                    </li>
                  ))}
                </ul>
              )}
            </CardContent>
          </Card>
        </>
      ) : null}
    </div>
  );
}

function AuditPanel() {
  const [data, setData] = useState<PagedResponse<AuditLogDto> | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [page, setPage] = useState(0);

  const load = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const result = await api.get<PagedResponse<AuditLogDto>>("/api/audit-logs", {
        page,
        size: 20,
      });
      setData(result);
    } catch (exception) {
      setError(exception instanceof Error ? exception.message : "Failed to load the audit log");
    } finally {
      setLoading(false);
    }
  }, [page]);

  useEffect(() => {
    load();
  }, [load]);

  return (
    <Card>
      <CardHeader>
        <CardTitle className="flex items-center gap-2 text-base">
          <ScrollText className="h-4 w-4" />
          Audit log
        </CardTitle>
        <CardDescription>Authentication and management actions.</CardDescription>
      </CardHeader>
      <CardContent className="space-y-4">
        {loading ? <LoadingRows rows={6} /> : null}
        {error ? <ErrorState description={error} onRetry={load} /> : null}
        {!loading && !error && data ? (
          data.content.length === 0 ? (
            <EmptyState icon={ScrollText} title="No audit entries yet" />
          ) : (
            <>
              <div className="overflow-hidden rounded-lg border">
                <Table>
                  <TableHeader>
                    <TableRow className="bg-muted/50 hover:bg-muted/50">
                      <TableHead className="w-40">Time</TableHead>
                      <TableHead className="w-40">Actor</TableHead>
                      <TableHead>Action</TableHead>
                      <TableHead className="hidden md:table-cell">Entity</TableHead>
                      <TableHead className="hidden lg:table-cell">Details</TableHead>
                    </TableRow>
                  </TableHeader>
                  <TableBody>
                    {data.content.map((log) => (
                      <TableRow key={log.id}>
                        <TableCell className="text-xs text-muted-foreground">
                          {formatDateTime(log.createdAt)}
                        </TableCell>
                        <TableCell>{log.actor ?? "system"}</TableCell>
                        <TableCell>
                          <Badge variant="outline">{log.action}</Badge>
                        </TableCell>
                        <TableCell className="hidden text-xs text-muted-foreground md:table-cell">
                          {log.entityType}
                          {log.entityId ? ` #${log.entityId}` : ""}
                        </TableCell>
                        <TableCell className="hidden max-w-72 truncate text-xs text-muted-foreground lg:table-cell">
                          {log.details ?? "—"}
                        </TableCell>
                      </TableRow>
                    ))}
                  </TableBody>
                </Table>
              </div>
              <div className="flex items-center justify-between text-sm text-muted-foreground">
                <span>
                  Page {data.page + 1} of {Math.max(1, data.totalPages)}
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
      </CardContent>
    </Card>
  );
}
