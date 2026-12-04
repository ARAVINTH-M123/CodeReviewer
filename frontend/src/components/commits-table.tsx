"use client";

import { useCallback, useEffect, useState } from "react";
import { useRouter } from "next/navigation";
import {
  Table,
  TableBody,
  TableCell,
  TableHead,
  TableHeader,
  TableRow,
} from "@/components/ui/table";
import { SeverityBadge } from "@/components/severity-badge";
import { ScoreBadge } from "@/components/score-badge";
import { Badge } from "@/components/ui/badge";
import { CommitAnalysisModal } from "@/components/commit-analysis-modal";
import { PaginationControls } from "@/components/pagination-controls";
import { EmptyState, ErrorState, LoadingRows } from "@/components/states";
import { formatRelative, shortSha } from "@/lib/format";
import type { CommitListItemDto, PagedResponse } from "@/lib/types";
import { GitCommitHorizontal, Inbox } from "lucide-react";

interface CommitsTableProps {
  fetchPage: (page: number) => Promise<PagedResponse<CommitListItemDto>>;
  onRefresh?: () => void;
  emptyTitle?: string;
  emptyDescription?: string;
}

export function CommitsTable({ fetchPage, onRefresh, emptyTitle, emptyDescription }: CommitsTableProps) {
  const router = useRouter();
  const [data, setData] = useState<PagedResponse<CommitListItemDto> | null>(null);
  const [page, setPage] = useState(0);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [selectedCommit, setSelectedCommit] = useState<number | null>(null);

  const load = useCallback(
    async (targetPage: number) => {
      setLoading(true);
      setError(null);
      try {
        const result = await fetchPage(targetPage);
        setData(result);
        setPage(result.page);
      } catch (exception) {
        setError(exception instanceof Error ? exception.message : "Failed to load commits");
      } finally {
        setLoading(false);
      }
    },
    [fetchPage],
  );

  useEffect(() => {
    load(0);
  }, [load]);

  const statusBadge = (status: string | null) => {
    if (!status) return <span className="text-muted-foreground">—</span>;
    const variant =
      status === "COMPLETED"
        ? "bg-emerald-500/10 text-emerald-400 border-emerald-500/30"
        : status === "FAILED"
          ? "bg-red-500/10 text-red-400 border-red-500/30"
          : status === "IN_PROGRESS"
            ? "bg-amber-500/10 text-amber-400 border-amber-500/30"
            : "bg-zinc-500/10 text-zinc-400 border-zinc-500/30";
    return (
      <Badge variant="outline" className={variant}>
        {status}
      </Badge>
    );
  };

  return (
    <div className="space-y-2">
      {loading ? <LoadingRows rows={6} /> : null}
      {!loading && error ? (
        <ErrorState description={error} onRetry={() => load(page)} />
      ) : null}
      {!loading && !error && data ? (
        data.content.length === 0 ? (
          <EmptyState
            icon={emptyTitle ? Inbox : GitCommitHorizontal}
            title={emptyTitle ?? "No commits yet"}
            description={emptyDescription ?? "Commits appear here once the GitHub webhook delivers a push or pull request event."}
          />
        ) : (
          <>
            <div className="overflow-hidden rounded-lg border">
              <Table>
                <TableHeader>
                  <TableRow className="bg-muted/50 hover:bg-muted/50">
                    <TableHead className="w-24">Commit</TableHead>
                    <TableHead>Message</TableHead>
                    <TableHead className="hidden md:table-cell">Project</TableHead>
                    <TableHead className="hidden lg:table-cell">Author</TableHead>
                    <TableHead className="hidden sm:table-cell">When</TableHead>
                    <TableHead>Status</TableHead>
                    <TableHead className="w-28">Score</TableHead>
                    <TableHead className="hidden xl:table-cell">Criticality</TableHead>
                    <TableHead className="w-16 text-right">Issues</TableHead>
                  </TableRow>
                </TableHeader>
                <TableBody>
                  {data.content.map((commit) => (
                    <TableRow
                      key={commit.id}
                      className="cursor-pointer"
                      onClick={() => setSelectedCommit(commit.id)}
                    >
                      <TableCell className="font-mono text-xs">{shortSha(commit.commitSha)}</TableCell>
                      <TableCell className="max-w-52 truncate" title={commit.commitMessage ?? ""}>
                        {commit.commitMessage ?? "—"}
                      </TableCell>
                      <TableCell className="hidden max-w-40 truncate text-muted-foreground md:table-cell">
                        {commit.projectName ?? commit.repositoryFullName ?? "—"}
                      </TableCell>
                      <TableCell className="hidden text-muted-foreground lg:table-cell">
                        {commit.authorLogin ?? commit.authorName ?? "—"}
                      </TableCell>
                      <TableCell className="hidden text-muted-foreground sm:table-cell">
                        {formatRelative(commit.committedAt ?? commit.firstSeenAt)}
                      </TableCell>
                      <TableCell>{statusBadge(commit.reviewStatus)}</TableCell>
                      <TableCell>
                        <ScoreBadge score={commit.qualityScore} />
                      </TableCell>
                      <TableCell className="hidden xl:table-cell">
                        <SeverityBadge severity={commit.criticality ?? "NONE"} />
                      </TableCell>
                      <TableCell className="text-right tabular-nums">
                        {commit.totalIssues ?? 0}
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
              onChange={(next) => load(next)}
            />
          </>
        )
      ) : null}

      <CommitAnalysisModal
        commitId={selectedCommit}
        onClose={() => {
          setSelectedCommit(null);
          load(page);
          onRefresh?.();
        }}
      />
      {selectedCommit === null && data ? null : null}
      <span className="hidden">{router ? "" : ""}</span>
    </div>
  );
}
