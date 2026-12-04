#!/usr/bin/env node
/**
 * Mock GitHub API server for local development and demos.
 *
 * The backend's real GitHub REST client can be pointed at this server with:
 *   GITHUB_API_BASE_URL=http://localhost:9000  GITHUB_TOKEN=mock-token
 *
 * It serves the endpoints the analysis pipeline needs:
 *   GET /repos/{owner}/{repo}/commits/{sha}  -> commit details incl. files
 *   GET /raw/{sha}/{fileIndex}              -> raw file content
 *
 * Commits are defined in the COMMIT_FIXTURES map below. This is a local
 * development fixture only — it is not part of the production stack.
 */
import http from "node:http";

const PORT = 9000;

const badJavaFile = `package com.example.payments;

import javax.crypto.spec.SecretKeySpec;
import java.util.ArrayList;
import java.util.List;

public class PaymentService {

    private static final String API_KEY = "sk_live_1234567890abcdef";

    private String token = "super-secret-token-value";

    public SecretKeySpec createKey() {
        return new SecretKeySpec(API_KEY.getBytes(), "AES");
    }

    public void processPayment(String orderId, double amount) {
        System.out.println("Processing payment " + orderId + " amount " + amount);
        try {
            if (amount > 1000) {
                if (amount > 10000) {
                    if (amount > 100000) {
                        if (amount > 1000000) {
                            System.out.println("Very large payment");
                        }
                    }
                }
            }
        } catch (Exception e) {
        }
        List<String> audit = new ArrayList<String>();
        for (int i = 0; i < 10; i++) {
            audit.add("entry" + i);
            System.out.println("audit " + i);
        }
        boolean valid = (orderId == "expected-order");
        if (valid = true) {
            System.out.println("valid");
        }
    }

    public String buildUrl(String baseUrl, String path, String query) {
        return baseUrl + path + (query != null ? query : "") + "?debug=" + "true" + "&verbose=" + "yes";
    }
}
`;

const mediumJavaFile = `package com.example.payments;

import java.util.logging.Logger;

public class AuditService {

    private static final Logger LOG = Logger.getLogger(AuditService.class.getName());

    public void audit(String event, String user) {
        if (event == null || user == null) {
            System.out.println("Missing audit data");
        }
        LOG.info(() -> "Audit event " + event + " by " + user);
    }

    public int computeScore(int base, int bonus, int penalty, int multiplier) {
        int result = base;
        result = result + bonus;
        result = result - penalty;
        result = result * multiplier;
        return result;
    }
}
`;

const badTsFile = `import { existsSync, readFileSync } from "fs";
import { exec } from "child_process";

export async function loadConfig(path: string): Promise<any> {
  const raw = readFileSync(path, "utf-8");
  const apiKey = "sk_live_fixed_api_key";
  if (existsSync(path) === false) {
    console.log("missing");
  }
  exec("cat " + path, (error, stdout) => {
    console.log(stdout);
  });
  const unusedVariable = 42;
  return { raw, apiKey };
}

export function risky(input: string): string {
  const result: any = eval(input);
  return result;
}
`;

const COMMIT_FIXTURES = {
  "a1b2c3d4e5f60718293a4b5c6d7e8f9012345678": {
    message: "Add payment processing service",
    authorName: "Aravi Chandran",
    authorEmail: "aravi@company.com",
    authorLogin: "aravi",
    date: "2026-12-01T09:15:00Z",
    files: [{ path: "src/main/java/com/example/payments/PaymentService.java", content: badJavaFile }],
  },
  "b2c3d4e5f60718293a4b5c6d7e8f90123456789a": {
    message: "Add audit logging helper",
    authorName: "Priya Raman",
    authorEmail: "priya@company.com",
    authorLogin: "priya",
    date: "2026-12-01T11:40:00Z",
    files: [{ path: "src/main/java/com/example/payments/AuditService.java", content: mediumJavaFile }],
  },
  "c3d4e5f60718293a4b5c6d7e8f901234567890ab": {
    message: "Add report generation",
    authorName: "Dinesh Kumar",
    authorEmail: "dinesh@company.com",
    authorLogin: "dinesh",
    date: "2026-12-02T08:05:00Z",
    files: [{ path: "src/main/java/com/example/payments/ReportService.java", content: mediumJavaFile }],
  },
  "d4e5f60718293a4b5c6d7e8f901234567890abc": {
    message: "Add config loader utility",
    authorName: "Aravi Chandran",
    authorEmail: "aravi@company.com",
    authorLogin: "aravi",
    date: "2026-12-02T10:20:00Z",
    files: [{ path: "src/util/config.ts", content: badTsFile }],
  },
  "e5f60718293a4b5c6d7e8f901234567890abcd": {
    message: "Refactor payment flow and fix key handling",
    authorName: "Aravi Chandran",
    authorEmail: "aravi@company.com",
    authorLogin: "aravi",
    date: "2026-12-03T07:30:00Z",
    files: [{ path: "src/main/java/com/example/payments/PaymentService.java", content: mediumJavaFile }],
  },
};

const server = http.createServer((req, res) => {
  const path = new URL(req.url ?? "/", `http://localhost:${PORT}`).pathname;

  const json = (status, body) => {
    res.writeHead(status, {
      "Content-Type": "application/json",
      "X-GitHub-Media-Type": "github.v3",
    });
    res.end(JSON.stringify(body));
  };

  const commitMatch = path.match(/^\/repos\/([^/]+)\/([^/]+)\/commits\/([0-9a-f]{6,40})$/);
  if (commitMatch && req.method === "GET") {
    const sha = commitMatch[3];
    const fixture = COMMIT_FIXTURES[sha];
    if (!fixture) {
      json(404, { message: "No commit fixture for " + sha });
      return;
    }
    const files = fixture.files.map((file, index) => ({
      sha,
      filename: file.path,
      status: "modified",
      additions: 30,
      deletions: 4,
      changes: 34,
      blob_url: `http://localhost:${PORT}/blob/${sha}/${index}`,
      raw_url: `http://localhost:${PORT}/raw/${sha}/${index}`,
      contents_url: `http://localhost:${PORT}/contents/${sha}/${index}`,
      patch: "@@ -1,4 +1,30 @@",
    }));
    json(200, {
      sha,
      html_url: `https://github.com/demo-org/payments-service/commit/${sha}`,
      commit: {
        message: fixture.message,
        author: { name: fixture.authorName, email: fixture.authorEmail, date: fixture.date },
        committer: { name: fixture.authorName, email: fixture.authorEmail, date: fixture.date },
      },
      author: { login: fixture.authorLogin, id: 1, html_url: "https://github.com/" + fixture.authorLogin },
      committer: { login: fixture.authorLogin, id: 1, html_url: "https://github.com/" + fixture.authorLogin },
      files,
    });
    return;
  }

  const rawMatch = path.match(/^\/raw\/([0-9a-f]+)\/(\d+)$/);
  if (rawMatch && req.method === "GET") {
    const fixture = COMMIT_FIXTURES[rawMatch[1]];
    if (!fixture) {
      json(404, { message: "No fixture" });
      return;
    }
    const file = fixture.files[Number(rawMatch[2])];
    res.writeHead(200, { "Content-Type": "text/plain; charset=utf-8" });
    res.end(file.content);
    return;
  }

  if (path === "/app/installations" && req.method === "GET") {
    json(200, []);
    return;
  }

  json(404, { message: "Mock GitHub: no route for " + path });
});

server.listen(PORT, () => {
  console.log(`Mock GitHub API listening on http://localhost:${PORT}`);
  console.log(`Fixtures: ${Object.keys(COMMIT_FIXTURES).length} commits`);
});
