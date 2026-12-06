#!/usr/bin/env bash
# End-to-end smoke test of a running QuizForge (local or deployed).
# Usage:  ./scripts/smoke-test.sh                       (http://localhost:8080)
#         ./scripts/smoke-test.sh https://your-app.onrender.com
# Needs: curl, jq. Creates one test teacher, quiz, session and attempt.
set -euo pipefail
BASE="${1:-http://localhost:8080}"
PASS=0

check() { # check <description> <expected> <actual>
  if [ "$2" == "$3" ]; then PASS=$((PASS+1)); echo "  ok   $1";
  else echo "  FAIL $1 (expected $2, got $3)"; exit 1; fi
}
req() { # req <method> <path> [json] [token] -> prints "status body"
  local args=(-s -o /tmp/qf_body -w '%{http_code}' -X "$1" "$BASE$2" -H 'Content-Type: application/json')
  [ -n "${3:-}" ] && args+=(-d "$3")
  [ -n "${4:-}" ] && args+=(-H "Authorization: Bearer $4")
  curl "${args[@]}"
}

echo "Smoke test against $BASE"
check "health endpoint"            200 "$(req GET /api/health)"
check "database is up"             UP  "$(jq -r .database /tmp/qf_body)"
check "teacher API needs login"    401 "$(req GET /api/teacher/quizzes)"

EMAIL="smoke-$(date +%s)-$RANDOM@example.com"
check "register teacher"           201 "$(req POST /api/auth/register "{\"email\":\"$EMAIL\",\"displayName\":\"Smoke Test\",\"password\":\"smoke-test-123\"}")"
TOKEN=$(jq -r .token /tmp/qf_body)

TEXT="Photosynthesis is the process plants use to turn light energy into chemical energy. It takes place mainly in the Chloroplasts of leaf cells. The green pigment Chlorophyll absorbs mostly blue and red light. During the light reactions, water molecules are split and Oxygen is released as a by-product. The Calvin cycle uses carbon dioxide from the air to build Glucose."
check "generate quiz (rule-based)" 201 "$(req POST /api/teacher/quizzes/generate "{\"title\":\"Smoke test quiz\",\"sourceText\":\"$TEXT\",\"questionCount\":3,\"difficulty\":\"EASY\",\"mode\":\"RULE_BASED\"}" "$TOKEN")"
QUIZ=$(jq -r .quiz.id /tmp/qf_body)
ANSWERS=$(jq -c '[.quiz.questions[] | {questionId: .id, option: .correctOption}]' /tmp/qf_body)
COUNT=$(jq '.quiz.questions | length' /tmp/qf_body)

check "publish quiz"               200 "$(req POST /api/teacher/quizzes/$QUIZ/publish '{}' "$TOKEN")"
check "open session"               201 "$(req POST /api/teacher/quizzes/$QUIZ/sessions '{"closesInMinutes":10}' "$TOKEN")"
CODE=$(jq -r .accessCode /tmp/qf_body); SESSION=$(jq -r .id /tmp/qf_body)

check "student joins with code"    200 "$(req GET /api/public/sessions/$CODE)"
check "no answers leaked"          0   "$(grep -c correctOption /tmp/qf_body || true)"
check "student submits"            201 "$(req POST /api/public/sessions/$CODE/attempts "{\"studentName\":\"Smoke Student\",\"studentId\":\"99999\",\"answers\":$ANSWERS}")"
check "full score"                 "$COUNT" "$(jq -r .score /tmp/qf_body)"
check "second submit rejected"     409 "$(req POST /api/public/sessions/$CODE/attempts "{\"studentName\":\"Smoke Student\",\"studentId\":\"99999\",\"answers\":[]}")"
check "results (SQL statistics)"   200 "$(req GET /api/teacher/sessions/$SESSION/results '' "$TOKEN")"
check "one attempt counted"        1   "$(jq -r .stats.attempts /tmp/qf_body)"
check "close session"              200 "$(req POST /api/teacher/sessions/$SESSION/close '{}' "$TOKEN")"
check "closed session is gone"     410 "$(req GET /api/public/sessions/$CODE)"
check "delete test quiz"           204 "$(req DELETE /api/teacher/quizzes/$QUIZ '' "$TOKEN")"

echo "All $PASS checks passed."
