#!/bin/bash
# Krikbuzz Live - one-time server setup (plan §10.3). Ran on krikbuzz-vm on 22 Dec 2026 via Azure Run command, as root.
# Idempotent: safe to re-run. Creates the DB password and JWT secret on the server; neither is printed or stored in git.
exec 3>&1
exec >/root/krikbuzz-setup.log 2>&1
HOST=krikbuzz-ankit.indiasouthcentral.cloudapp.azure.com
export DEBIAN_FRONTEND=noninteractive
APT="apt-get -o DPkg::Lock::Timeout=600 -o Dpkg::Options::=--force-confdef -o Dpkg::Options::=--force-confold -y"

echo "== packages"
apt-mark hold walinuxagent        # don't upgrade the agent that is running this script
$APT update
$APT upgrade
$APT install openjdk-21-jre-headless postgresql nginx certbot python3-certbot-nginx ufw
apt-mark unhold walinuxagent

echo "== swap"
if [ ! -f /swapfile ]; then
  fallocate -l 2G /swapfile && chmod 600 /swapfile && mkswap /swapfile && swapon /swapfile
  echo '/swapfile none swap sw 0 0' >> /etc/fstab
fi

echo "== firewall"
ufw allow OpenSSH
ufw allow 'Nginx Full'
ufw --force enable

echo "== db + app user + env file (secrets never printed)"
if [ ! -f /etc/krikbuzz.env ]; then
  DBPASS=$(openssl rand -hex 24)
  sudo -u postgres psql -c "CREATE USER krikbuzz WITH PASSWORD '$DBPASS';" -c "CREATE DATABASE krikbuzz OWNER krikbuzz;" >/dev/null
  id krikbuzz >/dev/null 2>&1 || useradd -r -s /usr/sbin/nologin krikbuzz
  mkdir -p /opt/krikbuzz && chown krikbuzz /opt/krikbuzz
  umask 077
  printf 'SPRING_PROFILES_ACTIVE=prod\nDB_URL=jdbc:postgresql://localhost:5432/krikbuzz\nDB_USER=krikbuzz\nDB_PASS=%s\nJWT_SECRET=%s\n' "$DBPASS" "$(openssl rand -hex 48)" > /etc/krikbuzz.env
  chown root:root /etc/krikbuzz.env && chmod 600 /etc/krikbuzz.env
  unset DBPASS
fi

echo "== nginx"
cat > /etc/nginx/sites-available/krikbuzz <<'EOF'
server {
  listen 80;
  server_name krikbuzz-ankit.indiasouthcentral.cloudapp.azure.com;
  location / {
    proxy_pass http://127.0.0.1:8080;
    proxy_set_header Host $host;
    proxy_set_header X-Real-IP $remote_addr;
    proxy_set_header X-Forwarded-For $proxy_add_x_forwarded_for;
    proxy_set_header X-Forwarded-Proto $scheme;
  }
  location /ws {
    proxy_pass http://127.0.0.1:8080;
    proxy_http_version 1.1;
    proxy_set_header Upgrade $http_upgrade;
    proxy_set_header Connection "upgrade";
    proxy_set_header Host $host;
    proxy_set_header X-Real-IP $remote_addr;
    proxy_read_timeout 3600s;
    proxy_send_timeout 3600s;
  }
}
EOF
ln -sf /etc/nginx/sites-available/krikbuzz /etc/nginx/sites-enabled/krikbuzz
rm -f /etc/nginx/sites-enabled/default
nginx -t && systemctl reload nginx

echo "== certbot"
certbot --nginx -d "$HOST" --redirect -m ankit233@lpu.in --agree-tos -n

exec 1>&3 2>&1
echo "---- SUMMARY ----"
java -version 2>&1 | head -1
psql --version
nginx -v 2>&1
free -h | head -3
ufw status | head -6
echo "env keys:"; cut -d= -f1 /etc/krikbuzz.env
sudo -u postgres psql -tAc "select datname from pg_database where datname='krikbuzz'"
echo "https check:"; curl -sS -o /dev/null -w "%{http_code} (502 expected, no app yet)\n" "https://$HOST/" || true
echo "errors in log:"; grep -iE "error|failed" /root/krikbuzz-setup.log | grep -viE "liberror|error-perl" | tail -8
echo "certbot tail:"; grep -A3 -iE "Successfully|Congratulations|Some challenges" /root/krikbuzz-setup.log | tail -6
