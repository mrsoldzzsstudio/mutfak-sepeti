#!/usr/bin/env bash
# Validates the Supabase SQL on a throwaway Postgres: bootstrap stub → migrations → seed.sql →
# sample Çekirdek 35 import → resolver smoke tests → RLS tests.
#
#   DATABASE_URL=postgresql://postgres:postgres@localhost:5432/postgres supabase/tests/run_local.sh
#
# Used by CI (postgres service container). Locally: supabase/tests/docker_test.sh.
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/.." && pwd)"     # supabase/
: "${DATABASE_URL:?Set DATABASE_URL}"
PSQL=(psql "$DATABASE_URL" -X -v ON_ERROR_STOP=1 --quiet --pset=footer=off)

step() { printf '\n\033[1m▶ %s\033[0m\n' "$*"; }

step "Bootstrap (auth/roles stub)"
"${PSQL[@]}" -f "$ROOT/tests/ci_bootstrap.sql"

step "Migrations"
for f in "$ROOT"/migrations/*.sql; do
  echo "  · $(basename "$f")"
  "${PSQL[@]}" -f "$f"
done

step "Reference seed (seed.sql)"
"${PSQL[@]}" -f "$ROOT/seed.sql"

step "Sample Çekirdek 35 import (dates shifted to today)"
TODAY="$(TZ=Europe/Istanbul date +%F)"
WEEK_END="$(TZ=Europe/Istanbul date -d "$TODAY + 6 days" +%F)"
SAMPLE="$(mktemp --suffix=.csv)"
trap 'rm -f "$SAMPLE"' EXIT
sed -e "s/2026-12-01/$TODAY/g" -e "s/2026-12-07/$WEEK_END/g" "$ROOT/seed/cekirdek35_ornek.csv" > "$SAMPLE"
chmod a+r "$SAMPLE"
SUPABASE_DB_URL="$DATABASE_URL" bash "$ROOT/scripts/import_cekirdek35.sh" "$SAMPLE" --batch ci-sample

step "Re-import (must be idempotent) + dry run"
SUPABASE_DB_URL="$DATABASE_URL" bash "$ROOT/scripts/import_cekirdek35.sh" "$SAMPLE" --batch ci-sample-2 | tail -n 8
SUPABASE_DB_URL="$DATABASE_URL" bash "$ROOT/scripts/import_cekirdek35.sh" "$SAMPLE" --batch ci-sample-3 --dry-run >/dev/null

step "Assertions"
"${PSQL[@]}" -f "$ROOT/tests/assertions.sql"

echo
echo "✔ Supabase SQL validated."
