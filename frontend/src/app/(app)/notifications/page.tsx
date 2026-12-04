"use client";

import { useCallback, useEffect, useState } from "react";
import Link from "next/link";
import { Card, CardContent } from "@/components/ui/card";
import { Button } from "@/components/ui/button";
import { Badge } from "@/components/ui/badge";
import { EmptyState, ErrorState, LoadingRows } from "@/components/states";
import { api } from "@/lib/api";
import { formatDateTime, formatRelative } from "@/lib/format";
import type { NotificationDto, PagedResponse } from "@/lib/types";
import { Bell, CheckCheck } from "lucide-react";

const typeBadge: Record<string, string> = {
  ANALYSIS_COMPLETED: "bg-emerald-500/10 text-emerald-400 border-emerald-500/30",
  ANALYSIS_FAILED: "bg-red-500/10 text-red-400 border-red-500/30",
  CRITICAL_FINDINGS: "bg-red-500/10 text-red-400 border-red-500/30",
  UNMAPPED_REPOSITORY: "bg-amber-500/10 text-amber-400 border-amber-500/30",
  GITHUB_APP_INSTALLED: "bg-sky-500/10 text-sky-400 border-sky-500/30",
  TEAM_MEMBERSHIP_CHANGED: "bg-zinc-500/10 text-zinc-400 border-zinc-600/30",
  PROJECT_UPDATED: "bg-zinc-500/10 text-zinc-400 border-zinc-600/30",
  ACCOUNT_CREATED: "bg-emerald-500/10 text-emerald-400 border-emerald-500/30",
};

export default function NotificationsPage() {
  const [data, setData] = useState<PagedResponse<NotificationDto> | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [page, setPage] = useState(0);
  const [unreadOnly, setUnreadOnly] = useState(false);

  const load = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const result = await api.get<PagedResponse<NotificationDto>>("/api/notifications", {
        page,
        size: 20,
        unreadOnly: unreadOnly || undefined,
      });
      setData(result);
    } catch (exception) {
      setError(exception instanceof Error ? exception.message : "Failed to load notifications");
    } finally {
      setLoading(false);
    }
  }, [page, unreadOnly]);

  useEffect(() => {
    load();
  }, [load]);

  const markRead = async (id: number) => {
    try {
      await api.post(`/api/notifications/${id}/read`);
      load();
    } catch {
      // ignore
    }
  };

  const markAllRead = async () => {
    try {
      await api.post("/api/notifications/read-all");
      load();
    } catch {
      // ignore
    }
  };

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <h1 className="text-2xl font-semibold tracking-tight">Notifications</h1>
          <p className="text-sm text-muted-foreground">
            Analysis results, critical findings, team changes and system events.
          </p>
        </div>
        <div className="flex items-center gap-2">
          <Button
            variant={unreadOnly ? "default" : "outline"}
            size="sm"
            onClick={() => {
              setUnreadOnly(!unreadOnly);
              setPage(0);
            }}
          >
            <Bell className="mr-2 h-3.5 w-3.5" />
            {unreadOnly ? "Showing unread" : "Show unread only"}
          </Button>
          <Button variant="outline" size="sm" onClick={markAllRead}>
            <CheckCheck className="mr-2 h-3.5 w-3.5" />
            Mark all read
          </Button>
        </div>
      </div>

      {loading ? <LoadingRows rows={6} /> : null}
      {error ? <ErrorState description={error} onRetry={load} /> : null}
      {!loading && !error && data ? (
        data.content.length === 0 ? (
          <EmptyState
            icon={Bell}
            title={unreadOnly ? "No unread notifications" : "No notifications yet"}
            description="You will be notified about analysis results, critical findings and team changes."
          />
        ) : (
          <div className="space-y-2">
            {data.content.map((notification) => (
              <Card
                key={notification.id}
                className={
                  notification.readAt ? "" : "border-emerald-500/40 bg-emerald-500/5"
                }
              >
                <CardContent className="flex flex-wrap items-center gap-3 p-4">
                  <Badge variant="outline" className={typeBadge[notification.type] ?? ""}>
                    {notification.type}
                  </Badge>
                  <div className="min-w-0 flex-1">
                    <p className="truncate font-medium">{notification.title}</p>
                    <p className="line-clamp-2 text-sm text-muted-foreground">
                      {notification.body}
                    </p>
                    <p className="mt-0.5 text-xs text-muted-foreground">
                      {formatDateTime(notification.createdAt)} · {formatRelative(notification.createdAt)}
                    </p>
                  </div>
                  <div className="flex items-center gap-2">
                    {notification.link ? (
                      <Link href={notification.link}>
                        <Button variant="outline" size="sm">
                          Open
                        </Button>
                      </Link>
                    ) : null}
                    {notification.readAt ? null : (
                      <Button variant="ghost" size="sm" onClick={() => markRead(notification.id)}>
                        Mark read
                      </Button>
                    )}
                  </div>
                </CardContent>
              </Card>
            ))}
            <div className="flex items-center justify-between text-sm text-muted-foreground">
              <span>
                Page {data.page + 1} of {Math.max(1, data.totalPages)}
              </span>
              <div className="flex gap-2">
                <Button
                  variant="outline"
                  size="sm"
                  disabled={data.page <= 0}
                  onClick={() => setPage(data.page - 1)}
                >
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
          </div>
        )
      ) : null}
    </div>
  );
}
