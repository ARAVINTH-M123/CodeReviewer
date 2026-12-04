"use client";

import { Badge } from "@/components/ui/badge";
import { cn } from "@/lib/utils";
import type { Criticality, Severity } from "@/lib/types";

const styles: Record<string, string> = {
  CRITICAL: "bg-red-500/15 text-red-400 border-red-500/30",
  HIGH: "bg-orange-500/15 text-orange-400 border-orange-500/30",
  MEDIUM: "bg-yellow-500/15 text-yellow-500 border-yellow-500/30",
  LOW: "bg-sky-500/15 text-sky-400 border-sky-500/30",
  NONE: "bg-zinc-500/15 text-zinc-400 border-zinc-500/30",
};

export function SeverityBadge({ severity }: { severity: Severity | Criticality | string | null | undefined }) {
  if (!severity) return <span className="text-muted-foreground">—</span>;
  const key = severity as string;
  return (
    <Badge variant="outline" className={cn("font-medium", styles[key] ?? styles.NONE)}>
      {key}
    </Badge>
  );
}
