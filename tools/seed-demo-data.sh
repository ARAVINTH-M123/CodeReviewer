#!/usr/bin/env bash
#
# Seeds demo data through the real REST APIs and the real GitHub webhook
# pipeline (signature-verified push events). The analysis runs through the
# actual static analysis engine (PMD/Checkstyle) against the mock GitHub
# fixture server (tools/mock-github-server.mjs).
#
# Requires: backend on :8080 (test profile, in-process queue, mock GitHub),
# mock GitHub server on :9000, webhook secret "test-webhook-secret".
#
set -euo pipefail

API="http://localhost:8080"
SECRET="test-webhook-secret"

echo "==> Logging in as seeded admin"
LOGIN=$(curl -s -X POST "$API/api/auth/login" -H "Content-Type: application/json" \
  -d '{"email":"admin@test.local","password":"test-admin-password-123"}')
TOKEN=$(echo "$LOGIN" | python3 -c "import json,sys; print(json.load(sys.stdin)['token'])")
MUST_CHANGE=$(echo "$LOGIN" | python3 -c "import json,sys; print(json.load(sys.stdin)['user']['mustChangePassword'])")

if [ "$MUST_CHANGE" = "True" ]; then
  echo "==> Changing initial admin password"
  curl -s -o /dev/null -X POST "$API/api/auth/change-password" \
    -H "Authorization: Bearer $TOKEN" -H "Content-Type: application/json" \
    -d '{"currentPassword":"test-admin-password-123","newPassword":"demo-admin-pass-123"}'
  TOKEN=$(curl -s -X POST "$API/api/auth/login" -H "Content-Type: application/json" \
    -d '{"email":"admin@test.local","password":"demo-admin-pass-123"}' \
    | python3 -c "import json,sys; print(json.load(sys.stdin)['token'])")
fi
AUTH="Authorization: Bearer $TOKEN"

echo "==> Creating employees"
for u in \
  '{"fullName":"Aravi Chandran","email":"aravi@company.com","password":"demo-pass-123","role":"EMPLOYEE","githubLogin":"aravi"}' \
  '{"fullName":"Priya Raman","email":"priya@company.com","password":"demo-pass-123","role":"EMPLOYEE","githubLogin":"priya"}' \
  '{"fullName":"Dinesh Kumar","email":"dinesh@company.com","password":"demo-pass-123","role":"EMPLOYEE","githubLogin":"dinesh"}'; do
  curl -s -o /dev/null -X POST "$API/api/users" -H "$AUTH" -H "Content-Type: application/json" -d "$u" \
    || echo "  (user may already exist)"
done

echo "==> Creating team"
TEAM=$(curl -s -X POST "$API/api/teams" -H "$AUTH" -H "Content-Type: application/json" \
  -d '{"name":"Platform Team","description":"Payments and notification services"}')
TEAM_ID=$(echo "$TEAM" | python3 -c "import json,sys; print(json.load(sys.stdin)['id'])")

for LOGIN in aravi@company.com priya@company.com dinesh@company.com; do
  USER_ID=$(curl -s "$API/api/users?search=$LOGIN" -H "$AUTH" \
    | python3 -c "import json,sys; print(json.load(sys.stdin)['content'][0]['id'])")
  curl -s -o /dev/null -X POST "$API/api/teams/$TEAM_ID/members/$USER_ID" -H "$AUTH"
done
LEAD_ID=$(curl -s "$API/api/users?search=aravi@company.com" -H "$AUTH" \
  | python3 -c "import json,sys; print(json.load(sys.stdin)['content'][0]['id'])")
curl -s -o /dev/null -X PUT "$API/api/teams/$TEAM_ID/lead" -H "$AUTH" -H "Content-Type: application/json" \
  -d "{\"userId\": $LEAD_ID}"

echo "==> Assigning team to projects"
for PROJECT_ID in 1 2; do
  curl -s -o /dev/null -X PATCH "$API/api/projects/$PROJECT_ID" -H "$AUTH" -H "Content-Type: application/json" \
    -d "{\"teamIds\":[$TEAM_ID]}"
done

push_webhook() {
  local DELIVERY_ID="$1" SHA="$2" MESSAGE="$3" PUSHER="$4"
  local PAYLOAD
  PAYLOAD=$(cat <<EOF
{
  "ref": "refs/heads/main",
  "repository": {
    "name": "payments-service",
    "full_name": "demo-org/payments-service",
    "html_url": "https://github.com/demo-org/payments-service",
    "clone_url": "https://github.com/demo-org/payments-service.git",
    "private": false,
    "default_branch": "main"
  },
  "head_commit": {
    "id": "$SHA",
    "message": "$MESSAGE",
    "url": "https://github.com/demo-org/payments-service/commit/$SHA",
    "timestamp": "2026-12-01T09:15:00Z",
    "author": {"name": "$PUSHER", "email": "$PUSHER@company.com"}
  },
  "pusher": {"name": "$PUSHER"}
}
EOF
)
  local SIGNATURE
  SIGNATURE=$(printf '%s' "$PAYLOAD" | openssl dgst -sha256 -hmac "$SECRET" | awk '{print $NF}')
  curl -s -o /dev/null -X POST "$API/api/webhooks/github" \
    -H "Content-Type: application/json" \
    -H "X-Hub-Signature-256: sha256=$SIGNATURE" \
    -H "X-GitHub-Delivery: $DELIVERY_ID" \
    -H "X-GitHub-Event: push" \
    -d "$PAYLOAD"
  echo "  pushed $SHA ($PUSHER)"
}

echo "==> Sending push webhooks (real HMAC-signed events)"
push_webhook "demo-push-001" "a1b2c3d4e5f60718293a4b5c6d7e8f9012345678" "Add payment processing service" "aravi"
push_webhook "demo-push-002" "b2c3d4e5f60718293a4b5c6d7e8f90123456789a" "Add audit logging helper" "priya"
push_webhook "demo-push-003" "c3d4e5f60718293a4b5c6d7e8f901234567890ab" "Add report generation" "dinesh"
push_webhook "demo-push-004" "d4e5f60718293a4b5c6d7e8f901234567890abc" "Add config loader utility" "aravi"
push_webhook "demo-push-005" "e5f60718293a4b5c6d7e8f901234567890abcd" "Refactor payment flow and fix key handling" "aravi"

echo "==> Sending one push for an unlinked repository (ignored + notifies managers)"
UNLINKED_PAYLOAD='{"ref":"refs/heads/main","repository":{"name":"random-repo","full_name":"demo-org/random-repo","html_url":"https://github.com/demo-org/random-repo","clone_url":"https://github.com/demo-org/random-repo.git","private":false,"default_branch":"main"},"head_commit":{"id":"9999999999999999999999999999999999999999","message":"stray push","timestamp":"2026-12-02T09:00:00Z"},"pusher":{"name":"someone"}}'
UNLINKED_SIG=$(printf '%s' "$UNLINKED_PAYLOAD" | openssl dgst -sha256 -hmac "$SECRET" | awk '{print $NF}')
curl -s -o /dev/null -X POST "$API/api/webhooks/github" \
  -H "Content-Type: application/json" \
  -H "X-Hub-Signature-256: sha256=$UNLINKED_SIG" \
  -H "X-GitHub-Delivery: demo-unlinked-001" \
  -H "X-GitHub-Event: push" \
  -d "$UNLINKED_PAYLOAD"

echo "==> Waiting for the asynchronous analyses to complete…"
sleep 25

echo "==> Results"
curl -s "$API/api/dashboard" -H "$AUTH" | python3 -c "
import json, sys
d = json.load(sys.stdin)
print('  commits analyzed :', d['totalCommits'])
print('  critical issues :', d['openCriticalFindings'])
print('  avg quality     :', d['averageQualityScore'])
print('  tech debt (min) :', d['technicalDebtMinutes'])
"
curl -s "$API/api/findings?page=0&size=1" -H "$AUTH" | python3 -c "
import json, sys
d = json.load(sys.stdin)
print('  total findings  :', d['totalElements'])
"
echo "Done. Demo login: admin@test.local / demo-admin-pass-123"
