#!/usr/bin/env bash
# Asks every AI model one tiny question three times, from the server, with the real keys. Never prints a key.
# Run it on the server from the Mac:
#   ssh azureuser@krikbuzz-ankit.indiasouthcentral.cloudapp.azure.com 'sudo bash -s' < scripts/ai-check.sh
set -uo pipefail
ENV_FILE="${ENV_FILE:-/etc/krikbuzz.env}"
GEMINI_URL="${GEMINI_URL:-https://generativelanguage.googleapis.com/v1beta/openai}"
GROQ_URL="${GROQ_URL:-https://api.groq.com/openai/v1}"
down=0

val() { sed -n "s/^$1=//p" "$ENV_FILE" | tail -1 | tr -d "\"' \r"; }

check() { # provider | url | key | model | reasoning effort
  local good=0 body out code
  echo "== $1: ${4:-no model name set}"
  if [ -z "$3" ] || [ -z "$4" ]; then echo "   DOWN: the key or the model name is missing"; down=$((down+1)); return; fi
  body='{"model":"'$4'","messages":[{"role":"user","content":"Reply with the word OK"}],"max_tokens":200,"reasoning_effort":"'$5'"}'
  for _ in 1 2 3; do
    # The key goes in on stdin, so it never shows up in the process list.
    out=$(printf 'Authorization: Bearer %s' "$3" | curl -s -m 5 -H @- -H 'Content-Type: application/json' -d "$body" -w '\n%{http_code} %{time_total}' "$2/chat/completions")
    code=$(tail -1 <<<"$out")
    case "$code" in
      200*) good=$((good+1)); echo "   answered in ${code#200 } s" ;;
      000*) echo "   no answer within 5 s" ;;
      *) echo "   refused, HTTP ${code%% *}: $(grep -o '"message": *"[^"]*"' <<<"$out" | head -1 | cut -c1-170 | sed 's/org_[A-Za-z0-9]*/org_.../g')" ;;
    esac
  done
  if [ "$good" -gt 0 ]; then echo "   WORKS ($good of 3)"; else echo "   DOWN"; down=$((down+1)); fi
}

[ -r "$ENV_FILE" ] || { echo "Can't read $ENV_FILE. Run this on the server with sudo."; exit 2; }
check "Gemini, commentary"    "$GEMINI_URL" "$(val GEMINI_API_KEY)" "$(val LLM_COMMENTARY_MODEL)" minimal
check "Gemini, Ask and chat"  "$GEMINI_URL" "$(val GEMINI_API_KEY)" "$(val LLM_GENERAL_MODEL)"    minimal
check "Groq, the backup"      "$GROQ_URL"   "$(val GROQ_API_KEY)"   "$(val GROQ_MODEL)"           low
echo "----"; echo "$((3-down)) of 3 models work"
[ "$down" -eq 0 ]
