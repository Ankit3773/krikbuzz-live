#!/usr/bin/env bash
# Proves the important tests can really fail. Three times: break one line on purpose, run its test, expect red,
# put the file back. The files are always restored, even if you press Ctrl+C. Needs Docker running.
set -uo pipefail
cd "$(dirname "$0")/.."

if [ -n "$(git status --porcelain src)" ]; then
  echo "Commit or undo your changes in src/ first."; exit 2
fi

if ! docker info >/dev/null 2>&1; then
  echo "Docker isn't running. Start it with: open -a Docker"; exit 2
fi

echo "== Control: the untouched code must pass"
if ! ./mvnw -q test -Dtest='PredictionApiTest,WebSocketReplayTest,AskApiTest' >/dev/null 2>&1; then
  echo "   The tests fail even without a change. Run ./mvnw verify and fix that first."; exit 2
fi
echo "   GOOD: all pass"

TMP=$(mktemp -d); FILE=""; bad=0
restore() { if [ -n "$FILE" ]; then cp "$TMP/original" "$FILE"; FILE=""; fi; }
trap restore EXIT
trap 'exit 130' INT TERM

check() { # what is broken | file | perl edit | test class
  echo "== $1"
  cp "$2" "$TMP/original"; FILE="$2"
  perl -0pi -e "$3" "$2"
  if cmp -s "$2" "$TMP/original"; then
    echo "   PROBLEM: the edit changed nothing"; bad=$((bad+1)); restore; return
  fi
  if ./mvnw -q test -Dtest="$4" > "$TMP/log" 2>&1; then
    echo "   PROBLEM: $4 still passes with the code broken"; bad=$((bad+1))
  elif grep -qE "Failures: [1-9]|Errors: [1-9]" "$TMP/log"; then
    echo "   GOOD: $4 fails, as it should"
  else
    echo "   PROBLEM: the test didn't run (compile error or Docker not running):"; bad=$((bad+1))
    grep -m 5 "ERROR" "$TMP/log" || tail -5 "$TMP/log"
  fi
  restore
}

check "No unique constraint: one fan could predict an over twice" \
  src/main/resources/db/migration/V3__predictions.sql \
  's/,\n\s*CONSTRAINT uq_predictions_one_per_over UNIQUE \([^)]*\)//' \
  PredictionApiTest

check "No replay: a reconnecting fan would miss balls" \
  src/main/java/com/krikbuzz/realtime/MatchHub.java \
  's/send\(session, json\.writeValueAsString\(b\)\);//' \
  WebSocketReplayTest

check "No number guard: Ask could show an invented score" \
  src/main/java/com/krikbuzz/ai/AskService.java \
  's/if \(!NumberGuard\.allowed\(text, allowed\)\)/if (false)/' \
  AskApiTest

echo "----"
if [ -n "$(git status --porcelain src)" ]; then echo "WARNING: src/ was not restored. Run: git checkout -- src"; exit 1; fi
if [ "$bad" -eq 0 ]; then echo "3 of 3 broken versions were caught. All files restored."; else echo "$bad problem(s)."; exit 1; fi
