#!/usr/bin/env bash
# Çekirdek 35 weekly price import (decision D7, Tier 1).
#
#   SUPABASE_DB_URL="postgresql://postgres:...@db.<ref>.supabase.co:5432/postgres" \
#     supabase/scripts/import_cekirdek35.sh fiyatlar.csv [--dry-run] [--batch "2026-W49"]
#
# CSV columns (header row required, Google Sheets "Download ▸ CSV" works as-is):
#   chain_id,canonical_id,label_tr,brand,pack_qty,price_try,source,regular_price_try,
#   valid_from,valid_to,city_id,catalog_title,official_url,observed_on
# Prices may use Turkish format ("1.289,90"). Dates: 2026-12-07 or 07.12.2026.
# --dry-run runs the whole import inside a transaction and rolls it back, showing what would happen.
set -euo pipefail

usage() { sed -n '2,12p' "$0" | sed 's/^# \{0,1\}//'; exit "${1:-0}"; }

CSV=""
DRY_RUN=0
BATCH=""
while [[ $# -gt 0 ]]; do
  case "$1" in
    --dry-run) DRY_RUN=1; shift ;;
    --batch)   BATCH="${2:?--batch needs a value}"; shift 2 ;;
    -h|--help) usage 0 ;;
    -*)        echo "Unknown option: $1" >&2; usage 1 ;;
    *)         CSV="$1"; shift ;;
  esac
done

[[ -n "$CSV" ]] || usage 1
[[ -f "$CSV" ]] || { echo "CSV not found: $CSV" >&2; exit 1; }
: "${SUPABASE_DB_URL:?Set SUPABASE_DB_URL (Supabase ▸ Project Settings ▸ Database ▸ Connection string)}"
PSQL="${PSQL:-psql}"

BATCH="${BATCH:-$(basename "$CSV" .csv)-$(date +%Y%m%d-%H%M)}"
CSV_ABS="$(cd "$(dirname "$CSV")" && pwd)/$(basename "$CSV")"
END_TX=$([[ $DRY_RUN -eq 1 ]] && echo "rollback" || echo "commit")
# psql variables are not expanded inside meta-commands' quoted paths, so escape single quotes ourselves.
CSV_SQL="${CSV_ABS//\'/\'\'}"
BATCH_SQL="${BATCH//\'/\'\'}"

[[ $DRY_RUN -eq 1 ]] && echo "▶ DRY RUN — nothing will be saved."
echo "▶ Importing $CSV_ABS as batch '$BATCH'"

"$PSQL" "$SUPABASE_DB_URL" -X -v ON_ERROR_STOP=1 --quiet --pset=footer=off <<SQL
begin;
truncate public.seed_price_import restart identity;
\copy public.seed_price_import (chain_id, canonical_id, label_tr, brand, pack_qty, price_try, source, regular_price_try, valid_from, valid_to, city_id, catalog_title, official_url, observed_on) from '${CSV_SQL}' with (format csv, header true, encoding 'UTF8')
\echo '── Result ──'
select * from public.import_seed_prices('${BATCH_SQL}');
\echo '── Rejected rows (fix these in the sheet and re-run) ──'
select row_no + 1 as csv_line, row_data->>'chain_id' as market, row_data->>'canonical_id' as urun, reason_tr as neden
from public.seed_price_import_rejects where batch_label = '${BATCH_SQL}' order by row_no;
${END_TX};
SQL

echo "✔ Done (${END_TX})."
