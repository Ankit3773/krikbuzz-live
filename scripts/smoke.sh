#!/usr/bin/env bash
# Smoke test against the live link: every public route, auth rules, and one prediction round trip.
# Usage: ./scripts/smoke.sh [base-url]   (default: the deployed HTTPS host)
set -uo pipefail
H="${1:-https://krikbuzz-ankit.indiasouthcentral.cloudapp.azure.com}"
FAN_EMAIL="fan@krikbuzz.test"; FAN_PASSWORD='KbFan#2026live'
pass=0; fail=0

check() { # name expected-status actual-status
  if [[ "$2" == "$3" ]]; then echo "PASS  $1 ($3)"; pass=$((pass+1)); else echo "FAIL  $1: expected $2, got $3"; fail=$((fail+1)); fi
}
code() { curl -s -o /dev/null -w '%{http_code}' -m 15 "$@"; }

check "health"              200 "$(code "$H/api/health")"
check "home page"           200 "$(code "$H/")"
check "matches"             200 "$(code "$H/api/matches")"
check "balls since 0"       200 "$(code "$H/api/matches/demo/balls?since=0")"
check "bad since"           400 "$(code "$H/api/matches/demo/balls?since=abc")"
check "unknown match"       404 "$(code "$H/api/matches/nope/balls")"
check "leaderboard"         200 "$(code "$H/api/matches/demo/leaderboard")"
check "simulate, no login"  401 "$(code -X POST "$H/api/matches/demo/simulate")"
check "predict, no login"   401 "$(code -X POST -H 'Content-Type: application/json' -d '{"innings":1,"over":19,"bucket":"6-10"}' "$H/api/matches/demo/predictions")"
# The body is built in a variable first: macOS's bash 3.2 brace-expands {"a":..,"b":..} inside "$( ... "..." )" and breaks the JSON.
WRONG_LOGIN="{\"email\":\"$FAN_EMAIL\",\"password\":\"wrong-pass\"}"
check "login, wrong pass"   401 "$(code -X POST -H 'Content-Type: application/json' -d "$WRONG_LOGIN" "$H/api/auth/login")"

TOKEN=$(curl -s -m 15 -X POST -H 'Content-Type: application/json' \
  -d "{\"email\":\"$FAN_EMAIL\",\"password\":\"$FAN_PASSWORD\"}" "$H/api/auth/login" | sed -n 's/.*"token":"\([^"]*\)".*/\1/p')
if [[ -n "$TOKEN" ]]; then check "fan login" ok ok; else check "fan login" token none; fi
AUTH=(-H "Authorization: Bearer $TOKEN")

check "simulate as fan"     403 "$(code -X POST "${AUTH[@]}" "$H/api/matches/demo/simulate")"
check "predict, bad bucket" 400 "$(code -X POST "${AUTH[@]}" -H 'Content-Type: application/json' -d '{"innings":1,"over":19,"bucket":"5-10"}' "$H/api/matches/demo/predictions")"
check "predict, over 20"    400 "$(code -X POST "${AUTH[@]}" -H 'Content-Type: application/json' -d '{"innings":1,"over":20,"bucket":"6-10"}' "$H/api/matches/demo/predictions")"

# Over 19 of whichever innings is live: one innings must give 201 (or 409 if already predicted/started), the other 409.
codes=""
for inn in 1 2; do
  PICK="{\"innings\":$inn,\"over\":19,\"bucket\":\"6-10\"}"
  codes+="$(code -X POST "${AUTH[@]}" -H 'Content-Type: application/json' -d "$PICK" "$H/api/matches/demo/predictions") "
done
case "$codes" in
  "201 409 "|"409 201 "|"409 409 ") check "predict over 19 (codes: $codes)" ok ok ;;
  *) check "predict over 19" "201+409 or 409+409" "$codes" ;;
esac

# Chat and Ask (Day 4). One visible chat message from the test fan; the blocked one is never shown.
check "chat as fan"         201 "$(code -X POST "${AUTH[@]}" -H 'Content-Type: application/json' -d '{"text":"Smoke check: chat is working."}' "$H/api/matches/demo/chat")"
check "chat, blocked word"  422 "$(code -X POST "${AUTH[@]}" -H 'Content-Type: application/json' -d '{"text":"umpire is a chutiya"}' "$H/api/matches/demo/chat")"
check "chat, no login"      401 "$(code -X POST -H 'Content-Type: application/json' -d '{"text":"hi"}' "$H/api/matches/demo/chat")"
check "chat history"        200 "$(code "$H/api/matches/demo/chat?limit=5")"
# This one needs the AI. The score, the top scorer and other common questions are answered even without it.
ASK_BODY='{"question":"Which team is batting right now?"}'
ASK=$(curl -s -m 15 -X POST -H 'Content-Type: application/json' -d "$ASK_BODY" "$H/api/matches/demo/ask")
case "$ASK" in
  *"Ask is busy"*) check "ask, no login" "an answer" "busy: every AI model failed, run ai-check.sh" ;;
  *'"answer"'*)    check "ask, no login" "an answer" "an answer" ;;
  *)               check "ask, no login" "an answer" "${ASK:-nothing}" ;;
esac
check "ask, empty question" 400 "$(code -X POST -H 'Content-Type: application/json' -d '{"question":"  "}' "$H/api/matches/demo/ask")"

echo "----"; echo "$pass passed, $fail failed"
[[ $fail -eq 0 ]]
