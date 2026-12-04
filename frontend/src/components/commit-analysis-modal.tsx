"use client";

import { useCallback, useEffect, useState } from "react";
import {
  Dialog,
  DialogContent,
  DialogDescription,
  DialogHeader,
  DialogTitle,
} from "@/components/ui/dialog";
import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import { ScrollArea } from "@/components/ui/scroll-area";
import { SeverityBadge } from "@/components/severity-badge";
import { ScoreBadge } from "@/components/score-badge";
import { CodeSnippet } from "@/components/code-snippet";
import { LoadingSpinner, ErrorState } from "@/components/states";
import { api } from "@/lib/api";
import { useAuth } from "@/lib/auth";
import { formatDateTime, formatDuration, formatMinutes, shortSha } from "@/lib/format";
import type {
  CommitDetailDto,
  CommitListItemDto,
  FindingDetailDto,
} from "@/lib/types";
import {
  AlertTriangle,
  CheckCircle2,
  Clock,
  ExternalLink,
  FileCode2,
  GitBranch,
  Loader2,
  MinusCircle,
  RefreshCw,
  ShieldAlert,
  Timer,
  User,
} from "lucide-react";

interface CommitAnalysisModalProps {
  commitId: number | null;
  onClose: () => void;
  onFindingOpen?: (findingId: number) => void;
}

export function CommitAnalysisModal({ commitId, onClose, onFindingOpen }: CommitAnalysisModalProps) {
  const { user } = useAuth();
  const [detail, setDetail] = useState<CommitDetailDto | null>(null);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [reanalyzing, setReanalyzing] = useState(false);

  const loadDetail = useCallback(async (id: number) => {
    setLoading(true);
    setError(null);
    try {
      const result = await api.get<CommitDetailDto>(`/api/commits/${id}`);
      setDetail(result);
    } catch (exception) {
      setError(exception instanceof Error ? exception.message : "Failed to load the commit analysis");
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    if (commitId !== null) {
      setDetail(null);
      loadDetail(commitId);
    }
  }, [commitId, loadDetail]);

  const handleReanalyze = async () => {
    if (!detail) return;
    setReanalyzing(true);
    try {
      await api.post(`/api/commits/${detail.id}/reanalyze`);
      // Reload after a short delay so the new run can register.
      setTimeout(() => loadDetail(detail.id), 1500);
    } catch (exception) {
      setError(exception instanceof Error ? exception.message : "Re-analysis failed");
    } finally {
      setReanalyzing(false);
    }
  };

  const findings = detail?.findings ?? [];
  const bySeverity = {
    CRITICAL: findings.filter((f) => f.severity === "CRITICAL"),
    HIGH: findings.filter((f) => f.severity === "HIGH"),
    MEDIUM: findings.filter((f) => f.severity === "MEDIUM"),
    LOW: findings.filter((f) => f.severity === "LOW"),
  };

  return (
    <Dialog open={commitId !== null} onOpenChange={(open) => !open && onClose()}>
      <DialogContent className="max-w-4xl overflow-hidden p-0 sm:max-w-5xl">
        <ScrollArea className="max-h-[85vh]">
          <div className="space-y-6 p-6">
            <DialogHeader className="space-y-2 text-left">
              <DialogTitle className="flex flex-wrap items-center gap-3 text-lg">
                <span className="font-mono text-base">{shortSha(detail?.commitSha)}</span>
                <SeverityBadge severity={detail?.criticality ?? "NONE"} />
                {detail?.reviewStatus ? (
                  <Badge variant="outline" className="bg-zinc-800">
                    {detail.reviewStatus}
                  </Badge>
                ) : null}
                {user?.role === "MANAGER" ? (
                  <Button
                    variant="outline"
                    size="sm"
                    className="ml-auto"
                    onClick={handleReanalyze}
                    disabled={reanalyzing}
                  >
                    {reanalyzing ? (
                      <Loader2 className="mr-2 h-3.5 w-3.5 animate-spin" />
                    ) : (
                      <RefreshCw className="mr-2 h-3.5 w-3.5" />
                    )}
                    Re-analyze
                  </Button>
                ) : null}
              </DialogTitle>
              <DialogDescription className="max-w-3xl whitespace-pre-wrap text-left font-normal">
                {detail?.commitMessage ?? "No commit message available."}
              </DialogDescription>
            </DialogHeader>

            {loading ? <LoadingSpinner label="Loading commit analysis…" /> : null}
            {error ? <ErrorState description={error} onRetry={() => commitId && loadDetail(commitId)} /> : null}

            {detail ? (
              <>
                {/* Commit information */}
                <section className="grid gap-3 rounded-lg border p-4 sm:grid-cols-2 lg:grid-cols-3">
                  <InfoRow label="Repository" value={detail.repositoryFullName} />
                  <InfoRow label="Project" value={detail.projectName ?? "—"} />
                  <InfoRow
                    label="Branch"
                    value={detail.branchName ?? "—"}
                    icon={<GitBranch className="h-3.5 w-3.5" />}
                  />
                  <InfoRow
                    label="Author"
                    value={detail.authorLogin ?? detail.authorName ?? "—"}
                    icon={<User className="h-3.5 w-3.5" />}
                  />
                  <InfoRow
                    label="Committed at"
                    value={formatDateTime(detail.committedAt)}
                    icon={<Clock className="h-3.5 w-3.5" />}
                  />
                  <div className="flex items-center justify-between gap-2 text-sm">
                    <span className="text-muted-foreground">GitHub</span>
                    {detail.commitUrl ? (
                      <a
                        href={detail.commitUrl}
                        target="_blank"
                        rel="noreferrer"
                        className="flex items-center gap-1 text-emerald-400 hover:underline"
                      >
                        View source <ExternalLink className="h-3 w-3" />
                      </a>
                    ) : (
                      <span className="text-muted-foreground">—</span>
                    )}
                  </div>
                </section>

                {/* Analysis summary */}
                <section className="rounded-lg border">
                  <div className="flex flex-wrap items-center gap-x-8 gap-y-3 border-b p-4">
                    <div>
                      <p className="text-xs text-muted-foreground">Quality score</p>
                      <ScoreBadge score={detail.qualityScore} className="text-xl" />
                    </div>
                    <Metric label="Total findings" value={detail.totalIssues ?? 0} />
                    <Metric label="Files scanned" value={detail.filesScanned ?? 0} icon={<FileCode2 className="h-4 w-4" />} />
                    <Metric
                      label="Technical debt"
                      value={formatMinutes(detail.technicalDebtMinutes)}
                      icon={<Timer className="h-4 w-4" />}
                    />
                    <Metric
                      label="Duration"
                      value={formatDuration(detail.analysisDurationMs)}
                      icon={<Clock className="h-4 w-4" />}
                    />
                  </div>
                  <div className="grid grid-cols-2 divide-x divide-border sm:grid-cols-4">
                    {(["CRITICAL", "HIGH", "MEDIUM", "LOW"] as const).map((severity) => (
                      <div key={severity} className="flex flex-col items-center gap-1 p-3">
                        <SeverityBadge severity={severity} />
                        <span className="text-xl font-semibold tabular-nums">
                          {bySeverity[severity].length}
                        </span>
                      </div>
                    ))}
                  </div>
                </section>

                {/* Analyzer statuses */}
                {detail.analyzerStatuses?.length ? (
                  <section>
                    <h3 className="mb-2 text-sm font-medium text-muted-foreground">Analyzers</h3>
                    <div className="grid gap-2 sm:grid-cols-2">
                      {detail.analyzerStatuses.map((status) => (
                        <div
                          key={status.analyzer}
                          className="flex items-center justify-between gap-3 rounded-md border px-3 py-2"
                        >
                          <div className="min-w-0">
                            <p className="font-mono text-sm">{status.analyzer}</p>
                            {status.message ? (
                              <p className="truncate text-xs text-muted-foreground" title={status.message}>
                                {status.message}
                              </p>
                            ) : null}
                          </div>
                          <div className="flex items-center gap-2">
                            {status.durationMs != null ? (
                              <span className="text-xs text-muted-foreground">
                                {formatDuration(status.durationMs)}
                              </span>
                            ) : null}
                            {status.status === "COMPLETED" ? (
                              <CheckCircle2 className="h-4 w-4 text-emerald-400" />
                            ) : status.status.startsWith("SKIPPED") ? (
                              <MinusCircle className="h-4 w-4 text-zinc-500" />
                            ) : (
                              <AlertTriangle className="h-4 w-4 text-amber-400" />
                            )}
                          </div>
                        </div>
                      ))}
                    </div>
                  </section>
                ) : null}

                {/* Findings */}
                <section className="space-y-3">
                  <h3 className="text-sm font-medium text-muted-foreground">
                    Findings ({findings.length})
                  </h3>
                  {findings.length === 0 ? (
                    <div className="flex items-center justify-center gap-2 rounded-lg border border-dashed py-10 text-sm text-muted-foreground">
                      <ShieldAlert className="h-4 w-4" />
                      No findings were reported for the latest analysis run.
                    </div>
                  ) : (
                    (["CRITICAL", "HIGH", "MEDIUM", "LOW"] as const).flatMap((severity) =>
                      bySeverity[severity].map((finding) => (
                        <FindingCard
                          key={finding.id}
                          finding={finding}
                          onOpen={() => onFindingOpen?.(finding.id)}
                        />
                      )),
                    )
                  )}
                </section>

                {/* Run history */}
                {detail.runs?.length ? (
                  <section>
                    <h3 className="mb-2 text-sm font-medium text-muted-foreground">Analysis history</h3>
                    <div className="overflow-hidden rounded-md border">
                      <table className="w-full text-sm">
                        <thead className="bg-muted/50 text-xs uppercase tracking-wide text-muted-foreground">
                          <tr>
                            <th className="px-3 py-2 text-left font-medium">Run</th>
                            <th className="px-3 py-2 text-left font-medium">Trigger</th>
                            <th className="px-3 py-2 text-left font-medium">When</th>
                            <th className="px-3 py-2 text-left font-medium">Status</th>
                            <th className="px-3 py-2 text-left font-medium">Score</th>
                            <th className="px-3 py-2 text-left font-medium">Findings</th>
                          </tr>
                        </thead>
                        <tbody className="divide-y divide-border">
                          {detail.runs.map((run, index) => (
                            <tr key={run.reviewId} className="hover:bg-muted/30">
                              <td className="px-3 py-2 text-muted-foreground">#{detail.runs.length - index}</td>
                              <td className="px-3 py-2">{run.triggeredBy} ({run.triggeredSource.toLowerCase()})</td>
                              <td className="px-3 py-2">{formatDateTime(run.triggeredAt)}</td>
                              <td className="px-3 py-2">{run.status}</td>
                              <td className="px-3 py-2">
                                {run.qualityScore != null ? (
                                  <span className="font-mono">{Number(run.qualityScore).toFixed(1)}</span>
                                ) : (
                                  "—"
                                )}
                              </td>
                              <td className="px-3 py-2 tabular-nums">{run.totalIssues ?? "—"}</td>
                            </tr>
                          ))}
                        </tbody>
                      </table>
                    </div>
                  </section>
                ) : null}
              </>
            ) : null}
          </div>
        </ScrollArea>
      </DialogContent>
    </Dialog>
  );
}

function InfoRow({ label, value, icon }: { label: string; value: string; icon?: React.ReactNode }) {
  return (
    <div className="flex items-center justify-between gap-2 text-sm">
      <span className="text-muted-foreground">{label}</span>
      <span className="flex items-center gap-1 truncate font-medium">
        {icon}
        {value}
      </span>
    </div>
  );
}

function Metric({ label, value, icon }: { label: string; value: string | number; icon?: React.ReactNode }) {
  return (
    <div>
      <p className="flex items-center gap-1 text-xs text-muted-foreground">
        {icon}
        {label}
      </p>
      <p className="text-lg font-semibold tabular-nums">{value}</p>
    </div>
  );
}

function FindingCard({
  finding,
  onOpen,
}: {
  finding: CommitDetailDto["findings"][number];
  onOpen: () => void;
}) {
  const [open, setOpen] = useState(false);
  return (
    <div className="overflow-hidden rounded-lg border">
      <button
        className="flex w-full flex-wrap items-center gap-3 px-4 py-3 text-left hover:bg-muted/30"
        onClick={() => setOpen(!open)}
      >
        <SeverityBadge severity={finding.severity} />
        <span className="min-w-0 flex-1 truncate text-sm font-medium">{finding.title}</span>
        <span className="font-mono text-xs text-muted-foreground">
          {finding.analyzer}:{finding.ruleKey}
        </span>
        <span className="text-xs text-muted-foreground">
          {finding.filePath}:{finding.lineNumber}
        </span>
      </button>
      {open ? (
        <div className="space-y-3 border-t px-4 py-3">
          <div className="flex flex-wrap items-center gap-2 text-xs text-muted-foreground">
            <Badge variant="outline">{finding.category}</Badge>
            {finding.resolutionStatus !== "OPEN" ? (
              <Badge variant="outline" className="bg-emerald-500/10 text-emerald-400">
                {finding.resolutionStatus}
              </Badge>
            ) : null}
            {finding.remediationMinutes ? (
              <span>Estimated effort: {formatMinutes(finding.remediationMinutes)}</span>
            ) : null}
          </div>
          <CodeSnippet snippet={finding.codeSnippet ?? null} highlightLine={finding.lineNumber} />
          <div className="flex flex-wrap gap-2">
            <Button variant="outline" size="sm" onClick={onOpen}>
              Open details &amp; actions
            </Button>
          </div>
        </div>
      ) : null}
    </div>
  );
}
