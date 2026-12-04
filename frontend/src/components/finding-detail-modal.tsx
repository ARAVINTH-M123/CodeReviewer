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
import { Separator } from "@/components/ui/separator";
import { Textarea } from "@/components/ui/textarea";
import { Input } from "@/components/ui/input";
import { Label } from "@/components/ui/label";
import { SeverityBadge } from "@/components/severity-badge";
import { CodeSnippet } from "@/components/code-snippet";
import { LoadingSpinner, ErrorState } from "@/components/states";
import { api } from "@/lib/api";
import { useAuth } from "@/lib/auth";
import { formatDateTime, formatMinutes, shortSha } from "@/lib/format";
import type { FindingDetailDto, FindingListItemDto } from "@/lib/types";
import { CheckCircle2, ExternalLink, MessageSquare, RotateCcw, ShieldX, Undo2 } from "lucide-react";

/**
 * Finding detail dialog with the full resolution workflow: view details,
 * mark as fixed (employees on their own commits), dismiss (managers),
 * reopen (managers) and comment.
 */
export function FindingDetailModal({
  findingId,
  onClose,
  onChanged,
}: {
  findingId: number | null;
  onClose: () => void;
  onChanged?: () => void;
}) {
  const { user } = useAuth();
  const [finding, setFinding] = useState<FindingDetailDto | null>(null);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [comment, setComment] = useState("");
  const [fixCommitSha, setFixCommitSha] = useState("");
  const [note, setNote] = useState("");
  const [dismissReason, setDismissReason] = useState("");
  const [submitting, setSubmitting] = useState(false);
  const [actionError, setActionError] = useState<string | null>(null);

  const load = useCallback(async (id: number) => {
    setLoading(true);
    setError(null);
    try {
      const result = await api.get<FindingDetailDto>(`/api/findings/${id}`);
      setFinding(result);
    } catch (exception) {
      setError(exception instanceof Error ? exception.message : "Failed to load the finding");
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    if (findingId !== null) {
      setFinding(null);
      setComment("");
      setFixCommitSha("");
      setNote("");
      setDismissReason("");
      setActionError(null);
      load(findingId);
    }
  }, [findingId, load]);

  const act = async (action: () => Promise<FindingDetailDto>, done?: () => void) => {
    setSubmitting(true);
    setActionError(null);
    try {
      const updated = await action();
      setFinding(updated);
      onChanged?.();
      done?.();
    } catch (exception) {
      setActionError(exception instanceof Error ? exception.message : "The action failed");
    } finally {
      setSubmitting(false);
    }
  };

  const canAct = finding?.resolutionStatus === "OPEN" || finding?.resolutionStatus === "MARKED_FIXED";

  return (
    <Dialog open={findingId !== null} onOpenChange={(open) => !open && onClose()}>
      <DialogContent className="max-w-3xl overflow-hidden p-0 sm:max-w-3xl">
        <ScrollArea className="max-h-[85vh]">
          <div className="space-y-5 p-6">
            <DialogHeader className="space-y-2 text-left">
              <DialogTitle className="flex flex-wrap items-center gap-3 text-lg">
                <SeverityBadge severity={finding?.severity} />
                <span className="text-base font-medium">{finding?.title ?? "Finding"}</span>
              </DialogTitle>
              <DialogDescription className="text-left font-normal">
                {finding?.analyzer && finding.ruleKey ? (
                  <span className="font-mono text-xs">
                    {finding.analyzer}:{finding.ruleKey}
                  </span>
                ) : null}
              </DialogDescription>
            </DialogHeader>

            {loading ? <LoadingSpinner label="Loading finding…" /> : null}
            {error ? <ErrorState description={error} onRetry={() => findingId && load(findingId)} /> : null}

            {finding ? (
              <>
                <div className="grid gap-2 rounded-lg border p-4 sm:grid-cols-2">
                  <Meta label="File" value={finding.filePath} />
                  <Meta
                    label="Line"
                    value={finding.endLineNumber && finding.endLineNumber !== finding.lineNumber
                      ? `${finding.lineNumber}–${finding.endLineNumber}`
                      : String(finding.lineNumber)}
                  />
                  <Meta label="Category" value={finding.category} />
                  <Meta label="Confidence" value={finding.confidence ?? "—"} />
                  <Meta label="Estimated effort" value={formatMinutes(finding.remediationMinutes)} />
                  <Meta label="Status" value={finding.resolutionStatus} />
                  <Meta label="Project" value={finding.projectName ?? "—"} />
                  <Meta label="Commit" value={shortSha(finding.commitSha)} />
                  <Meta label="Detected" value={formatDateTime(finding.detectedAt)} />
                  {finding.commitUrl ? (
                    <div className="flex items-center justify-between gap-2 text-sm">
                      <span className="text-muted-foreground">Source</span>
                      <a
                        href={finding.commitUrl}
                        target="_blank"
                        rel="noreferrer"
                        className="flex items-center gap-1 text-emerald-400 hover:underline"
                      >
                        View on GitHub <ExternalLink className="h-3 w-3" />
                      </a>
                    </div>
                  ) : null}
                </div>

                <section className="space-y-1">
                  <h4 className="text-sm font-medium text-muted-foreground">Problem</h4>
                  <p className="text-sm">{finding.description}</p>
                </section>

                {finding.recommendation ? (
                  <section className="space-y-1 rounded-md border border-emerald-500/20 bg-emerald-500/5 p-3">
                    <h4 className="text-sm font-medium text-emerald-400">Suggested correction</h4>
                    <p className="text-sm">{finding.recommendation}</p>
                  </section>
                ) : null}

                <section className="space-y-2">
                  <h4 className="text-sm font-medium text-muted-foreground">Code</h4>
                  <CodeSnippet snippet={finding.codeSnippet} highlightLine={finding.lineNumber} />
                </section>

                {finding.resolutionStatus !== "OPEN" ? (
                  <div className="rounded-md border border-zinc-700 bg-muted/40 p-3 text-sm">
                    <p>
                      Status: <span className="font-medium">{finding.resolutionStatus}</span>
                      {finding.fixCommitSha ? (
                        <span className="ml-2 font-mono text-xs text-muted-foreground">
                          fix commit {shortSha(finding.fixCommitSha)}
                        </span>
                      ) : null}
                    </p>
                    {finding.resolutionStatus === "MARKED_FIXED" ? (
                      <p className="mt-1 text-xs text-muted-foreground">
                        Waiting for verification by the next analysis of this file.
                      </p>
                    ) : null}
                    {finding.dismissedReason ? (
                      <p className="mt-1 text-xs text-muted-foreground">
                        Dismissal reason: {finding.dismissedReason}
                      </p>
                    ) : null}
                  </div>
                ) : null}

                {actionError ? (
                  <p className="rounded-md border border-red-500/30 bg-red-500/10 p-2 text-sm text-red-400">
                    {actionError}
                  </p>
                ) : null}

                {/* Actions */}
                <section className="space-y-3">
                  {canAct ? (
                    <div className="space-y-2 rounded-lg border p-3">
                      <h4 className="flex items-center gap-2 text-sm font-medium">
                        <CheckCircle2 className="h-4 w-4 text-emerald-400" />
                        Mark as fixed
                      </h4>
                      <p className="text-xs text-muted-foreground">
                        The finding is verified automatically when the next analysis of this file
                        no longer reports the rule.
                      </p>
                      <div className="grid gap-2 sm:grid-cols-2">
                        <div className="space-y-1">
                          <Label htmlFor="fix-commit" className="text-xs">
                            Fixing commit SHA (optional)
                          </Label>
                          <Input
                            id="fix-commit"
                            value={fixCommitSha}
                            onChange={(e) => setFixCommitSha(e.target.value)}
                            placeholder="e.g. 1a2b3c4d…"
                          />
                        </div>
                        <div className="space-y-1">
                          <Label htmlFor="fix-note" className="text-xs">
                            Note (optional)
                          </Label>
                          <Input
                            id="fix-note"
                            value={note}
                            onChange={(e) => setNote(e.target.value)}
                            placeholder="What was changed?"
                          />
                        </div>
                      </div>
                      <Button
                        size="sm"
                        disabled={submitting}
                        onClick={() =>
                          act(() =>
                            api.post<FindingDetailDto>(`/api/findings/${finding.id}/resolve`, {
                              note: note || null,
                              fixCommitSha: fixCommitSha || null,
                            }),
                          )
                        }
                      >
                        {submitting ? "Working…" : "Mark as fixed"}
                      </Button>
                    </div>
                  ) : null}

                  {user?.role === "MANAGER" && canAct ? (
                    <div className="space-y-2 rounded-lg border p-3">
                      <h4 className="flex items-center gap-2 text-sm font-medium">
                        <ShieldX className="h-4 w-4 text-amber-400" />
                        Dismiss finding
                      </h4>
                      <Textarea
                        value={dismissReason}
                        onChange={(e) => setDismissReason(e.target.value)}
                        placeholder="Why is this finding not applicable?"
                        rows={2}
                      />
                      <Button
                        size="sm"
                        variant="outline"
                        disabled={submitting || !dismissReason.trim()}
                        onClick={() =>
                          act(async () => {
                            await api.post(`/api/findings/${finding.id}/dismiss`, {
                              reason: dismissReason,
                            });
                            setDismissReason("");
                            return api.get<FindingDetailDto>(`/api/findings/${finding.id}`);
                          })
                        }
                      >
                        Dismiss
                      </Button>
                    </div>
                  ) : null}

                  {user?.role === "MANAGER" && finding.resolutionStatus !== "OPEN" ? (
                    <Button
                      size="sm"
                      variant="outline"
                      disabled={submitting}
                      onClick={() =>
                        act(() => api.post<FindingDetailDto>(`/api/findings/${finding.id}/reopen`, {}))
                      }
                    >
                      <Undo2 className="mr-2 h-3.5 w-3.5" />
                      Reopen finding
                    </Button>
                  ) : null}
                </section>

                {/* Comments */}
                <section className="space-y-3">
                  <h4 className="flex items-center gap-2 text-sm font-medium">
                    <MessageSquare className="h-4 w-4" />
                    Comments ({finding.comments.length})
                  </h4>
                  <div className="space-y-2">
                    {finding.comments.length === 0 ? (
                      <p className="text-sm text-muted-foreground">No comments yet.</p>
                    ) : (
                      finding.comments.map((entry) => (
                        <div key={entry.id} className="rounded-md border p-3">
                          <p className="text-sm">{entry.comment}</p>
                          <p className="mt-1 text-xs text-muted-foreground">
                            {entry.author.fullName} · {formatDateTime(entry.createdAt)}
                          </p>
                        </div>
                      ))
                    )}
                  </div>
                  <div className="space-y-2">
                    <Textarea
                      value={comment}
                      onChange={(e) => setComment(e.target.value)}
                      placeholder="Add a comment…"
                      rows={2}
                    />
                    <Button
                      size="sm"
                      variant="outline"
                      disabled={submitting || !comment.trim()}
                      onClick={() =>
                        act(async () => {
                          await api.post(`/api/findings/${finding.id}/comments`, {
                            comment: comment.trim(),
                          });
                          setComment("");
                          return api.get<FindingDetailDto>(`/api/findings/${finding.id}`);
                        })
                      }
                    >
                      Add comment
                    </Button>
                  </div>
                </section>

                {/* Resolution history */}
                {finding.resolutionHistory.length > 0 ? (
                  <section className="space-y-2">
                    <h4 className="flex items-center gap-2 text-sm font-medium">
                      <RotateCcw className="h-4 w-4" />
                      Resolution history
                    </h4>
                    <ol className="space-y-2">
                      {finding.resolutionHistory.map((entry) => (
                        <li key={entry.id} className="rounded-md border p-3 text-sm">
                          <div className="flex flex-wrap items-center justify-between gap-2">
                            <Badge variant="outline" className="bg-zinc-800">
                              {entry.action}
                            </Badge>
                            <span className="text-xs text-muted-foreground">
                              {entry.actor?.fullName ?? "System"} · {formatDateTime(entry.createdAt)}
                            </span>
                          </div>
                          {entry.note ? <p className="mt-2">{entry.note}</p> : null}
                          {entry.fixCommitSha ? (
                            <p className="mt-1 font-mono text-xs text-muted-foreground">
                              fix commit {shortSha(entry.fixCommitSha)}
                            </p>
                          ) : null}
                        </li>
                      ))}
                    </ol>
                  </section>
                ) : null}

                <Separator />
                <p className="text-xs text-muted-foreground">
                  Historical commits are never modified: findings belong to an analysis run, and
                  marking a finding as fixed only changes its resolution status.
                </p>
              </>
            ) : null}
          </div>
        </ScrollArea>
      </DialogContent>
    </Dialog>
  );
}

function Meta({ label, value }: { label: string; value: string }) {
  return (
    <div className="flex items-center justify-between gap-2 text-sm">
      <span className="text-muted-foreground">{label}</span>
      <span className="truncate font-mono text-xs">{value}</span>
    </div>
  );
}
