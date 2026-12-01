#!/usr/bin/env bash
# Local convenience wrapper: spins up a throwaway Postgres 17 container and runs run_local.sh inside it.
#   supabase/tests/docker_test.sh
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
IMAGE="${PG_IMAGE:-mirror.gcr.io/library/postgres:17}"
NAME="ms-pg-test-$$"

docker run -d --rm --name "$NAME" -e POSTGRES_PASSWORD=postgres -e TZ=UTC \
  -v "$ROOT:/supabase:ro" "$IMAGE" >/dev/null
trap 'docker rm -f "$NAME" >/dev/null 2>&1 || true' EXIT

for _ in $(seq 1 60); do
  docker exec "$NAME" pg_isready -U postgres -q && break
  sleep 1
done
sleep 1

docker exec -e DATABASE_URL=postgresql://postgres:postgres@localhost:5432/postgres "$NAME" \
  bash /supabase/tests/run_local.sh
