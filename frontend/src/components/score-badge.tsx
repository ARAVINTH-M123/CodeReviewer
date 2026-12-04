"use client";

import { cn } from "@/lib/utils";
import { scoreColor } from "@/lib/format";

export function ScoreBadge({ score, className }: { score: number | null | undefined; className?: string }) {
  if (score === null || score === undefined) {
    return <span className="text-muted-foreground">—</span>;
  }
  return (
    <div className="flex items-center gap-2">
      <div className="h-1.5 w-14 overflow-hidden rounded-full bg-muted">
        <div
          className={cn(
            "h-full rounded-full",
            score >= 90 ? "bg-emerald-500" : score >= 75 ? "bg-lime-500" : score >= 50 ? "bg-amber-500" : score >= 25 ? "bg-orange-500" : "bg-red-500",
          )}
          style={{ width: `${Math.max(2, Math.min(100, score))}%` }}
        />
      </div>
      <span className={cn("font-mono text-sm font-medium tabular-nums", scoreColor(score), className)}>
        {Number(score).toFixed(1)}
      </span>
    </div>
  );
}
