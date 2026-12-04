"use client";

import { useCallback, useEffect, useState } from "react";
import {
  Bar,
  BarChart,
  CartesianGrid,
  Cell,
  Line,
  LineChart,
  Pie,
  PieChart,
  ResponsiveContainer,
  Tooltip,
  XAxis,
  YAxis,
} from "recharts";
import { Card, CardContent, CardHeader, CardTitle } from "@/components/ui/card";
import {
  Select,
  SelectContent,
  SelectItem,
  SelectTrigger,
  SelectValue,
} from "@/components/ui/select";
import { LoadingSpinner, ErrorState } from "@/components/states";
import { api } from "@/lib/api";
import { formatMinutes } from "@/lib/format";
import type {
  CategoryCountDto,
  DebtTrendPointDto,
  EmployeeContributionDto,
  ProblemFileDto,
  ProjectComparisonDto,
  ProjectDto,
  ResolvedUnresolvedDto,
  SecurityTrendPointDto,
  SeverityCountDto,
  TeamPerformanceDto,
  TrendPointDto,
} from "@/lib/types";
import { AlertTriangle } from "lucide-react";

const severityColors: Record<string, string> = {
  CRITICAL: "#ef4444",
  HIGH: "#f97316",
  MEDIUM: "#eab308",
  LOW: "#38bdf8",
};

const categoryColors = ["#ef4444", "#f97316", "#eab308", "#38bdf8", "#a78bfa", "#34d399"];

const tooltipStyle = {
  backgroundColor: "#18181b",
  border: "1px solid #3f3f46",
  borderRadius: "8px",
  fontSize: "12px",
};

export default function AnalyticsPage() {
  const [projectId, setProjectId] = useState("ALL");
  const [projects, setProjects] = useState<ProjectDto[]>([]);
  const [range, setRange] = useState("30");
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  const [qualityTrend, setQualityTrend] = useState<TrendPointDto[]>([]);
  const [debtTrend, setDebtTrend] = useState<DebtTrendPointDto[]>([]);
  const [securityTrend, setSecurityTrend] = useState<SecurityTrendPointDto[]>([]);
  const [severityData, setSeverityData] = useState<SeverityCountDto[]>([]);
  const [categoryData, setCategoryData] = useState<CategoryCountDto[]>([]);
  const [projectComparison, setProjectComparison] = useState<ProjectComparisonDto[]>([]);
  const [teamPerformance, setTeamPerformance] = useState<TeamPerformanceDto[]>([]);
  const [contributions, setContributions] = useState<EmployeeContributionDto[]>([]);
  const [problemFiles, setProblemFiles] = useState<ProblemFileDto[]>([]);
  const [resolved, setResolved] = useState<ResolvedUnresolvedDto | null>(null);

  const load = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const pid = projectId === "ALL" ? undefined : projectId;
      const [
        quality,
        debt,
        security,
        severities,
        categories,
        comparison,
        teams,
        employees,
        files,
        resolution,
      ] = await Promise.all([
        api.get<TrendPointDto[]>("/api/analytics/quality-trend", { projectId: pid, days: range }),
        api.get<DebtTrendPointDto[]>("/api/analytics/debt-trend", { projectId: pid, days: range }),
        api.get<SecurityTrendPointDto[]>("/api/analytics/security-trend", { projectId: pid, days: range }),
        api.get<SeverityCountDto[]>("/api/analytics/issues-by-severity", { projectId: pid }),
        api.get<CategoryCountDto[]>("/api/analytics/issues-by-category", { projectId: pid }),
        api.get<ProjectComparisonDto[]>("/api/analytics/project-comparison"),
        api.get<TeamPerformanceDto[]>("/api/analytics/team-performance"),
        api.get<EmployeeContributionDto[]>("/api/analytics/employee-contributions"),
        api.get<ProblemFileDto[]>("/api/analytics/problem-files", { projectId: pid, limit: 8 }),
        api.get<ResolvedUnresolvedDto>("/api/analytics/resolved-vs-unresolved", { projectId: pid }),
      ]);
      setQualityTrend(quality);
      setDebtTrend(debt);
      setSecurityTrend(security);
      setSeverityData(severities);
      setCategoryData(categories);
      setProjectComparison(comparison);
      setTeamPerformance(teams);
      setContributions(employees);
      setProblemFiles(files);
      setResolved(resolution);
    } catch (exception) {
      setError(exception instanceof Error ? exception.message : "Failed to load analytics");
    } finally {
      setLoading(false);
    }
  }, [projectId, range]);

  useEffect(() => {
    load();
  }, [load]);

  useEffect(() => {
    api
      .get<{ content: ProjectDto[] }>("/api/projects", { size: 100 })
      .then((result) => setProjects(result.content))
      .catch(() => setProjects([]));
  }, []);

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <h1 className="text-2xl font-semibold tracking-tight">Analytics</h1>
          <p className="text-sm text-muted-foreground">
            Quality trends, technical debt and team performance — computed from real
            analysis data.
          </p>
        </div>
        <div className="flex items-center gap-3">
          <Select value={projectId} onValueChange={setProjectId}>
            <SelectTrigger className="w-48">
              <SelectValue />
            </SelectTrigger>
            <SelectContent>
              <SelectItem value="ALL">All projects</SelectItem>
              {projects.map((project) => (
                <SelectItem key={project.id} value={String(project.id)}>
                  {project.name}
                </SelectItem>
              ))}
            </SelectContent>
          </Select>
          <Select value={range} onValueChange={setRange}>
            <SelectTrigger className="w-32">
              <SelectValue />
            </SelectTrigger>
            <SelectContent>
              <SelectItem value="7">7 days</SelectItem>
              <SelectItem value="30">30 days</SelectItem>
              <SelectItem value="90">90 days</SelectItem>
            </SelectContent>
          </Select>
        </div>
      </div>

      {loading ? <LoadingSpinner label="Computing analytics…" /> : null}
      {error ? <ErrorState description={error} onRetry={load} /> : null}

      {!loading && !error ? (
        <div className="space-y-4">
          <div className="grid gap-4 lg:grid-cols-2">
            <ChartCard title="Code quality trend">
              <ResponsiveContainer width="100%" height={260}>
                <LineChart data={qualityTrend}>
                  <CartesianGrid strokeDasharray="3 3" stroke="#27272a" />
                  <XAxis
                    dataKey="date"
                    stroke="#71717a"
                    fontSize={11}
                    tickFormatter={(value: string) => value.substring(5)}
                  />
                  <YAxis stroke="#71717a" fontSize={11} domain={[0, 100]} />
                  <Tooltip contentStyle={tooltipStyle} labelStyle={{ color: "#e4e4e7" }} />
                  <Line
                    type="monotone"
                    dataKey="avgQualityScore"
                    name="Avg quality score"
                    stroke="#34d399"
                    strokeWidth={2}
                    dot={false}
                    connectNulls
                  />
                </LineChart>
              </ResponsiveContainer>
            </ChartCard>

            <ChartCard title="Technical debt trend (minutes per run)">
              <ResponsiveContainer width="100%" height={260}>
                <LineChart data={debtTrend}>
                  <CartesianGrid strokeDasharray="3 3" stroke="#27272a" />
                  <XAxis
                    dataKey="date"
                    stroke="#71717a"
                    fontSize={11}
                    tickFormatter={(value: string) => value.substring(5)}
                  />
                  <YAxis stroke="#71717a" fontSize={11} />
                  <Tooltip contentStyle={tooltipStyle} labelStyle={{ color: "#e4e4e7" }} />
                  <Line
                    type="monotone"
                    dataKey="debtMinutes"
                    name="Debt (min)"
                    stroke="#f97316"
                    strokeWidth={2}
                    dot={false}
                  />
                </LineChart>
              </ResponsiveContainer>
            </ChartCard>
          </div>

          <div className="grid gap-4 lg:grid-cols-3">
            <ChartCard title="Issues by severity">
              <ResponsiveContainer width="100%" height={240}>
                <PieChart>
                  <Tooltip contentStyle={tooltipStyle} />
                  <Pie
                    data={severityData}
                    dataKey="count"
                    nameKey="severity"
                    innerRadius={55}
                    outerRadius={85}
                    paddingAngle={2}
                  >
                    {severityData.map((entry) => (
                      <Cell key={entry.severity} fill={severityColors[entry.severity] ?? "#71717a"} />
                    ))}
                  </Pie>
                </PieChart>
              </ResponsiveContainer>
              <div className="flex flex-wrap justify-center gap-3 pb-2">
                {severityData.map((entry) => (
                  <span key={entry.severity} className="flex items-center gap-1.5 text-xs text-muted-foreground">
                    <span
                      className="inline-block h-2 w-2 rounded-full"
                      style={{ backgroundColor: severityColors[entry.severity] ?? "#71717a" }}
                    />
                    {entry.severity} ({entry.count})
                  </span>
                ))}
              </div>
            </ChartCard>

            <ChartCard title="Issues by category">
              <ResponsiveContainer width="100%" height={240}>
                <PieChart>
                  <Tooltip contentStyle={tooltipStyle} />
                  <Pie
                    data={categoryData}
                    dataKey="count"
                    nameKey="category"
                    innerRadius={55}
                    outerRadius={85}
                    paddingAngle={2}
                  >
                    {categoryData.map((entry, index) => (
                      <Cell key={entry.category} fill={categoryColors[index % categoryColors.length]} />
                    ))}
                  </Pie>
                </PieChart>
              </ResponsiveContainer>
              <div className="flex flex-wrap justify-center gap-3 pb-2">
                {categoryData.map((entry, index) => (
                  <span key={entry.category} className="flex items-center gap-1.5 text-xs text-muted-foreground">
                    <span
                      className="inline-block h-2 w-2 rounded-full"
                      style={{ backgroundColor: categoryColors[index % categoryColors.length] }}
                    />
                    {entry.category} ({entry.count})
                  </span>
                ))}
              </div>
            </ChartCard>

            <ChartCard title="Resolved vs unresolved">
              {resolved ? (
                <div className="space-y-3 p-2">
                  <div className="grid grid-cols-2 gap-2 text-sm">
                    <Stat label="Open" value={resolved.open} color="text-amber-400" />
                    <Stat label="Fixed (pending)" value={resolved.markedFixed} color="text-sky-400" />
                    <Stat label="Resolved" value={resolved.resolved} color="text-emerald-400" />
                    <Stat label="Dismissed" value={resolved.dismissed} color="text-zinc-400" />
                  </div>
                  <div className="h-3 overflow-hidden rounded-full bg-zinc-800">
                    <div className="flex h-full">
                      <div
                        className="bg-amber-500"
                        style={{ width: `${pct(resolved.open, resolved.total)}%` }}
                      />
                      <div
                        className="bg-sky-500"
                        style={{ width: `${pct(resolved.markedFixed, resolved.total)}%` }}
                      />
                      <div
                        className="bg-emerald-500"
                        style={{ width: `${pct(resolved.resolved, resolved.total)}%` }}
                      />
                      <div
                        className="bg-zinc-600"
                        style={{ width: `${pct(resolved.dismissed, resolved.total)}%` }}
                      />
                    </div>
                  </div>
                  <p className="text-xs text-muted-foreground">
                    {resolved.total} findings total
                  </p>
                </div>
              ) : null}
            </ChartCard>
          </div>

          <div className="grid gap-4 lg:grid-cols-2">
            <ChartCard title="Security vulnerability trend">
              <ResponsiveContainer width="100%" height={220}>
                <LineChart data={securityTrend}>
                  <CartesianGrid strokeDasharray="3 3" stroke="#27272a" />
                  <XAxis
                    dataKey="date"
                    stroke="#71717a"
                    fontSize={11}
                    tickFormatter={(value: string) => value.substring(5)}
                  />
                  <YAxis stroke="#71717a" fontSize={11} allowDecimals={false} />
                  <Tooltip contentStyle={tooltipStyle} labelStyle={{ color: "#e4e4e7" }} />
                  <Line
                    type="monotone"
                    dataKey="securityFindings"
                    name="Security findings"
                    stroke="#ef4444"
                    strokeWidth={2}
                    dot={false}
                  />
                </LineChart>
              </ResponsiveContainer>
            </ChartCard>

            <ChartCard title="Most problematic files">
              {problemFiles.length === 0 ? (
                <p className="py-16 text-center text-sm text-muted-foreground">
                  No open findings.
                </p>
              ) : (
                <div className="space-y-1">
                  {problemFiles.map((file) => (
                    <div
                      key={file.filePath}
                      className="flex items-center justify-between gap-3 rounded-md px-2 py-1.5 text-sm hover:bg-muted/40"
                    >
                      <span className="min-w-0 truncate font-mono text-xs">{file.filePath}</span>
                      <span className="flex shrink-0 items-center gap-2 text-xs text-muted-foreground">
                        {file.critical > 0 ? (
                          <span className="text-red-400">{file.critical} critical</span>
                        ) : null}
                        {file.high > 0 ? (
                          <span className="text-orange-400">{file.high} high</span>
                        ) : null}
                        <span className="tabular-nums">{file.total} total</span>
                      </span>
                    </div>
                  ))}
                </div>
              )}
            </ChartCard>
          </div>

          <ChartCard title="Project quality comparison">
            {projectComparison.length === 0 ? (
              <p className="py-16 text-center text-sm text-muted-foreground">No projects yet.</p>
            ) : (
              <ResponsiveContainer width="100%" height={Math.max(220, projectComparison.length * 44)}>
                <BarChart data={projectComparison} layout="vertical" margin={{ left: 40 }}>
                  <CartesianGrid strokeDasharray="3 3" stroke="#27272a" />
                  <XAxis type="number" domain={[0, 100]} stroke="#71717a" fontSize={11} />
                  <YAxis
                    type="category"
                    dataKey="projectName"
                    stroke="#71717a"
                    fontSize={11}
                    width={140}
                  />
                  <Tooltip contentStyle={tooltipStyle} labelStyle={{ color: "#e4e4e7" }} />
                  <Bar dataKey="avgQualityScore" name="Avg quality" fill="#34d399" radius={[0, 4, 4, 0]} />
                </BarChart>
              </ResponsiveContainer>
            )}
          </ChartCard>

          <div className="grid gap-4 lg:grid-cols-2">
            <ChartCard title="Team performance">
              {teamPerformance.length === 0 ? (
                <p className="py-16 text-center text-sm text-muted-foreground">No teams yet.</p>
              ) : (
                <div className="max-h-72 overflow-y-auto">
                  <table className="w-full text-sm">
                    <thead className="text-xs uppercase text-muted-foreground">
                      <tr className="border-b">
                        <th className="py-2 text-left font-medium">Team</th>
                        <th className="py-2 text-right font-medium">Commits</th>
                        <th className="py-2 text-right font-medium">Open</th>
                        <th className="py-2 text-right font-medium">Critical</th>
                        <th className="py-2 text-right font-medium">Quality</th>
                      </tr>
                    </thead>
                    <tbody className="divide-y divide-border">
                      {teamPerformance.map((team) => (
                        <tr key={team.teamId}>
                          <td className="py-2">{team.teamName}</td>
                          <td className="py-2 text-right tabular-nums">{team.totalCommits}</td>
                          <td className="py-2 text-right tabular-nums">{team.openFindings}</td>
                          <td
                            className={`py-2 text-right tabular-nums ${
                              team.criticalFindings > 0 ? "text-red-400" : ""
                            }`}
                          >
                            {team.criticalFindings}
                          </td>
                          <td className="py-2 text-right font-mono">
                            {team.avgQualityScore ? Number(team.avgQualityScore).toFixed(1) : "—"}
                          </td>
                        </tr>
                      ))}
                    </tbody>
                  </table>
                </div>
              )}
            </ChartCard>

            <ChartCard title="Employee contributions">
              {contributions.length === 0 ? (
                <p className="py-16 text-center text-sm text-muted-foreground">
                  No employees yet.
                </p>
              ) : (
                <div className="max-h-72 overflow-y-auto">
                  <table className="w-full text-sm">
                    <thead className="text-xs uppercase text-muted-foreground">
                      <tr className="border-b">
                        <th className="py-2 text-left font-medium">Employee</th>
                        <th className="py-2 text-right font-medium">Commits</th>
                        <th className="py-2 text-right font-medium">Findings</th>
                        <th className="py-2 text-right font-medium">Marked fixed</th>
                      </tr>
                    </thead>
                    <tbody className="divide-y divide-border">
                      {contributions.map((employee) => (
                        <tr key={employee.userId}>
                          <td className="py-2">
                            {employee.fullName}
                            {employee.githubLogin ? (
                              <span className="ml-1 text-xs text-muted-foreground">
                                @{employee.githubLogin}
                              </span>
                            ) : null}
                          </td>
                          <td className="py-2 text-right tabular-nums">{employee.commitCount}</td>
                          <td className="py-2 text-right tabular-nums">
                            {employee.findingsInOwnCommits}
                          </td>
                          <td className="py-2 text-right tabular-nums">
                            {employee.findingsMarkedFixed}
                          </td>
                        </tr>
                      ))}
                    </tbody>
                  </table>
                </div>
              )}
            </ChartCard>
          </div>

          <Card>
            <CardContent className="flex items-start gap-2 p-4 text-xs text-muted-foreground">
              <AlertTriangle className="mt-0.5 h-3.5 w-3.5 shrink-0" />
              All statistics are computed from persisted analysis results. Empty charts simply
              mean no analyses have produced data in the selected range yet.
            </CardContent>
          </Card>
        </div>
      ) : null}
    </div>
  );
}

function ChartCard({ title, children }: { title: string; children: React.ReactNode }) {
  return (
    <Card>
      <CardHeader className="pb-2">
        <CardTitle className="text-sm font-medium text-muted-foreground">{title}</CardTitle>
      </CardHeader>
      <CardContent>{children}</CardContent>
    </Card>
  );
}

function Stat({ label, value, color }: { label: string; value: number; color: string }) {
  return (
    <div className="rounded-md border p-2">
      <p className="text-xs text-muted-foreground">{label}</p>
      <p className={`text-lg font-semibold tabular-nums ${color}`}>{value}</p>
    </div>
  );
}

function pct(value: number, total: number): number {
  if (!total) return 0;
  return Math.round((value / total) * 100);
}
