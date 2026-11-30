#!/usr/bin/env bash
# Génère du trafic pour alimenter le dashboard Grafana pendant la démo.
# Usage : scripts/generate-traffic.sh http://localhost:8090 [nb_iterations]   (après scripts/port-forward.sh)
set -uo pipefail
BASE_URL="${1:?Usage: $0 <base-url> [n]}"
N="${2:-200}"

MEMBER=$(curl -fsS -X POST "$BASE_URL/api/members" -H 'Content-Type: application/json' \
  -d "{\"fullName\":\"Demo User\",\"email\":\"demo$(date +%s)@example.tn\"}" | sed -E 's/.*"id":([0-9]+).*/\1/')

for i in $(seq 1 "$N"); do
  BOOK=$(curl -fsS -X POST "$BASE_URL/api/books" -H 'Content-Type: application/json' \
    -d "{\"isbn\":\"T$(date +%s%N | cut -c1-15)\",\"title\":\"Livre $i\",\"author\":\"Auteur\",\"totalCopies\":2}" \
    | sed -E 's/.*"id":([0-9]+).*/\1/')
  curl -fsS -o /dev/null "$BASE_URL/api/books"
  curl -fsS -o /dev/null "$BASE_URL/api/books/$BOOK"
  curl -s -o /dev/null "$BASE_URL/api/books/999999"          # 404 attendu
  if [ $((i % 10)) -eq 0 ]; then
    LOAN=$(curl -fsS -X POST "$BASE_URL/api/loans" -H 'Content-Type: application/json' \
      -d "{\"bookId\":$BOOK,\"memberId\":$MEMBER}" | sed -E 's/.*"id":([0-9]+).*/\1/')
    curl -fsS -o /dev/null -X POST "$BASE_URL/api/loans/$LOAN/return"
  fi
  sleep 0.2
done
echo "Trafic généré : $N itérations."
