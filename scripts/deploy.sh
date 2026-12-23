#!/usr/bin/env bash
# Build, test and deploy Krikbuzz Live from your Mac. Needs Docker Desktop running (tests use Testcontainers).
set -euo pipefail

SSH_TARGET=azureuser@krikbuzz-ankit.indiasouthcentral.cloudapp.azure.com
HOST=krikbuzz-ankit.indiasouthcentral.cloudapp.azure.com

cd "$(dirname "$0")/.."

echo "== Tests (a red test stops the deploy)"
./mvnw -q clean verify

JAR=$(ls target/krikbuzz-live-*.jar | grep -v '\.original$' | head -n 1)
echo "== Uploading $JAR"
scp -q "$JAR" "$SSH_TARGET:/tmp/app.jar"
scp -q deploy/krikbuzz.service "$SSH_TARGET:/tmp/krikbuzz.service"

echo "== Installing and restarting"
ssh "$SSH_TARGET" 'set -e
  if ! sudo cmp -s /tmp/krikbuzz.service /etc/systemd/system/krikbuzz.service; then
    sudo mv /tmp/krikbuzz.service /etc/systemd/system/krikbuzz.service
    sudo systemctl daemon-reload
    sudo systemctl enable krikbuzz
  else
    rm -f /tmp/krikbuzz.service
  fi
  sudo mv /tmp/app.jar /opt/krikbuzz/app.jar
  sudo chown krikbuzz /opt/krikbuzz/app.jar
  sudo systemctl restart krikbuzz'

echo "== Waiting for https://$HOST/api/health (up to 90 s)"
for _ in $(seq 1 30); do
  body=$(curl -fsS --max-time 5 "https://$HOST/api/health" 2>/dev/null || true)
  if [ "$body" = '{"status":"ok"}' ]; then
    echo "LIVE: https://$HOST/api/health -> $body"
    exit 0
  fi
  sleep 3
done

echo "Health check failed. Last 60 log lines:"
ssh "$SSH_TARGET" 'sudo journalctl -u krikbuzz -n 60 --no-pager'
exit 1
