"use client";

import { cn } from "@/lib/utils";

/**
 * Code viewer that highlights the problematic lines of a finding. The
 * snippet stored in the database already carries line numbers as
 * "1234 | code" prefix, produced by the analysis engine.
 */
export function CodeSnippet({
  snippet,
  className,
  highlightLine,
}: {
  snippet: string | null | undefined;
  className?: string;
  highlightLine?: number | null;
}) {
  if (!snippet) {
    return <p className="text-sm text-muted-foreground">No code snippet available for this finding.</p>;
  }
  const lines = snippet.split("\n");
  return (
    <div className={cn("overflow-x-auto rounded-md border bg-zinc-950", className)}>
      <pre className="min-w-full p-3 text-xs leading-relaxed">
        {lines.map((line, index) => {
          const match = line.match(/^(\s*)(\d+) \| ?(.*)$/);
          const lineNumber = match ? Number(match[2]) : null;
          const isHighlighted = highlightLine != null && lineNumber === highlightLine;
          const codeText = match ? `${match[2].padStart(4)} | ${match[3]}` : line;
          return (
            <div
              key={index}
              className={cn(
                "-mx-3 px-3",
                isHighlighted && "bg-red-500/15 border-l-2 border-red-500",
              )}
            >
              <code className="font-mono text-zinc-300 whitespace-pre">{codeText}</code>
            </div>
          );
        })}
      </pre>
    </div>
  );
}
