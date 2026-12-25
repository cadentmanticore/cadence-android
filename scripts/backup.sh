#!/usr/bin/env bash
# Encrypted database backup.  Usage: BACKUP_PASSPHRASE=... scripts/backup.sh [out.sql.gz.enc]
# Restore: openssl enc -d -aes-256-cbc -pbkdf2 -in FILE -pass env:BACKUP_PASSPHRASE | gunzip | psql "$DATABASE_URL"
set -euo pipefail
: "${DATABASE_URL:?set DATABASE_URL}" "${BACKUP_PASSPHRASE:?set BACKUP_PASSPHRASE}"
out="${1:-cadence-backup-$(date +%Y%m%d-%H%M%S).sql.gz.enc}"
pg_dump "$DATABASE_URL" | gzip | openssl enc -aes-256-cbc -pbkdf2 -salt -pass env:BACKUP_PASSPHRASE -out "$out"
echo "Wrote $out"
