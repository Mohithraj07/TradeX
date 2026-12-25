# TradeX v1.0.7 — Backup & Restore Guide

## Safe Backup (PostgreSQL Custom Format)
```bash
BACKUP_FILE="artifacts/final/release/backups/tradex_$(date -u +%Y%m%dT%H%M%SZ).dump"
docker exec tradex-postgres pg_dump -U tradex -d tradex -Fc -f /tmp/tradex.dump
docker cp tradex-postgres:/tmp/tradex.dump "$BACKUP_FILE"
docker exec tradex-postgres rm -f /tmp/tradex.dump
shasum -a 256 "$BACKUP_FILE" > "${BACKUP_FILE}.sha256"
```

## Verify Checksum
```bash
shasum -a 256 -c artifacts/final/release/backups/<file>.dump.sha256
```

## Safe Isolated Restore Test (Never Overwrite Live DB)
```bash
docker exec tradex-postgres psql -U tradex -d postgres -c "CREATE DATABASE tradex_restore_verify;"
docker cp "<file>.dump" tradex-postgres:/tmp/verify.dump
docker exec tradex-postgres pg_restore -U tradex -d tradex_restore_verify --no-owner /tmp/verify.dump
# Verify counts & ledger balance, then drop ONLY the temp DB:
docker exec tradex-postgres rm -f /tmp/verify.dump
docker exec tradex-postgres psql -U tradex -d postgres -c "DROP DATABASE tradex_restore_verify;"
```
