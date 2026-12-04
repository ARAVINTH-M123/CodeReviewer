"use client";

import { Card, CardContent } from "@/components/ui/card";
import { cn } from "@/lib/utils";
import type { LucideIcon } from "lucide-react";

interface StatCardProps {
  title: string;
  value: string | number | null | undefined;
  icon: LucideIcon;
  hint?: string;
  tone?: "default" | "danger" | "warning" | "success";
}

export function StatCard({ title, value, icon: Icon, hint, tone = "default" }: StatCardProps) {
  return (
    <Card>
      <CardContent className="flex items-start justify-between gap-2 p-5">
        <div className="min-w-0">
          <p className="truncate text-sm text-muted-foreground">{title}</p>
          <p
            className={cn(
              "mt-1 text-2xl font-semibold tabular-nums",
              tone === "danger" && "text-red-400",
              tone === "warning" && "text-amber-400",
              tone === "success" && "text-emerald-400",
            )}
          >
            {value ?? "—"}
          </p>
          {hint ? <p className="mt-0.5 truncate text-xs text-muted-foreground">{hint}</p> : null}
        </div>
        <div
          className={cn(
            "shrink-0 rounded-lg border p-2",
            tone === "danger" ? "border-red-500/30 bg-red-500/10 text-red-400" : "border-border bg-muted text-muted-foreground",
          )}
        >
          <Icon className="h-4 w-4" />
        </div>
      </CardContent>
    </Card>
  );
}
