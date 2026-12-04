"use client";

import { useEffect, useState } from "react";
import { useRouter } from "next/navigation";
import { ErrorState, LoadingSpinner } from "@/components/states";
import { api } from "@/lib/api";

export default function GitHubInstallationSetupPage() {
  const router = useRouter();
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    let active = true;
    const query = new URLSearchParams(window.location.search);
    const installationId = Number(query.get("installation_id"));
    const state = query.get("state");
    const setupAction = query.get("setup_action");

    if (!Number.isSafeInteger(installationId) || installationId <= 0 || !state || !setupAction) {
      queueMicrotask(() => {
        if (active) {
          setError("GitHub did not return the required installation details.");
        }
      });
      return () => {
        active = false;
      };
    }

    api
      .post("/api/github/installations/complete", {
        installationId,
        state,
        setupAction,
      })
      .then(() => {
        if (active) {
          router.replace("/settings?tab=github&connected=1");
        }
      })
      .catch((cause: unknown) => {
        if (active) {
          setError(cause instanceof Error ? cause.message : "Could not complete GitHub setup.");
        }
      });

    return () => {
      active = false;
    };
  }, [router]);

  return (
    <div className="mx-auto max-w-xl py-12">
      {error ? (
        <ErrorState
          title="GitHub setup could not be completed"
          description={error}
          onRetry={() => window.location.reload()}
        />
      ) : (
        <LoadingSpinner label="Verifying GitHub installation and synchronizing repositories…" />
      )}
    </div>
  );
}
