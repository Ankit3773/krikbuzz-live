#!/usr/bin/env bash
# Run ON THE SERVER as root (from your Mac: ssh azureuser@HOST 'sudo bash -s' < scripts/backup-setup.sh).
# Installs a daily Postgres dump into /var/backups/krikbuzz, keeps the last 7, and takes one dump now.
set -euo pipefail

install -d -m 700 /var/backups/krikbuzz

cat > /etc/cron.daily/krikbuzz-backup <<'JOB'
#!/bin/sh
# Daily dump of the krikbuzz database (custom format, restore with pg_restore). Keeps 7 days.
set -e
OUT=/var/backups/krikbuzz/krikbuzz-$(date +%F).dump
runuser -u postgres -- pg_dump -Fc krikbuzz > "$OUT.tmp"
mv "$OUT.tmp" "$OUT"
chmod 600 "$OUT"
find /var/backups/krikbuzz -name 'krikbuzz-*.dump' -mtime +7 -delete
JOB
chmod 755 /etc/cron.daily/krikbuzz-backup

/etc/cron.daily/krikbuzz-backup
ls -lh /var/backups/krikbuzz
echo "Backups installed. To restore (the folder is root-only, so root reads the file and postgres restores it):"
echo "  sudo systemctl stop krikbuzz"
echo "  sudo cat /var/backups/krikbuzz/<file>.dump | sudo -u postgres pg_restore --clean --if-exists -d krikbuzz"
echo "  sudo systemctl start krikbuzz"
