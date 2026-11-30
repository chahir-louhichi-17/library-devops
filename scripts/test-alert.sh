#!/usr/bin/env bash
# Déclenche volontairement les alertes pour la preuve E10.
# Usage : scripts/test-alert.sh refused http://localhost:8090   -> LibraryLoansRefusedSpike (alerte métier)
#         scripts/test-alert.sh down                        -> LibraryAppDown (scale à 0 puis restauration)
set -euo pipefail
MODE="${1:?Usage: $0 refused <base-url> | down}"
PROM="${PROM_URL:-http://localhost:9090}"   # via scripts/port-forward.sh

case "$MODE" in
  refused)
    BASE_URL="${2:?base-url requise}"
    BOOK=$(curl -fsS -X POST "$BASE_URL/api/books" -H 'Content-Type: application/json' \
      -d "{\"isbn\":\"ALR$(date +%s)\",\"title\":\"Rupture de stock\",\"author\":\"Demo\",\"totalCopies\":1}" \
      | sed -E 's/.*"id":([0-9]+).*/\1/')
    for k in 1 2 3; do
      M=$(curl -fsS -X POST "$BASE_URL/api/members" -H 'Content-Type: application/json' \
        -d "{\"fullName\":\"Alerte $k\",\"email\":\"alert$k-$(date +%s)@example.tn\"}" | sed -E 's/.*"id":([0-9]+).*/\1/')
      MEMBERS[$k]=$M
    done
    curl -fsS -o /dev/null -X POST "$BASE_URL/api/loans" -H 'Content-Type: application/json' \
      -d "{\"bookId\":$BOOK,\"memberId\":${MEMBERS[1]}}"
    echo "Envoi de 10 emprunts sur un livre épuisé (409 attendus)..."
    for i in $(seq 1 10); do
      curl -s -o /dev/null -w "%{http_code} " -X POST "$BASE_URL/api/loans" -H 'Content-Type: application/json' \
        -d "{\"bookId\":$BOOK,\"memberId\":${MEMBERS[$(( (i % 2) + 2 ))]}}"
    done
    echo
    ;;
  down)
    kubectl -n library scale deployment/library-app --replicas=0
    echo "Application arrêtée. Attendre ~1-2 min puis regarder $PROM/alerts"
    echo "Restauration : kubectl -n library scale deployment/library-app --replicas=1"
    ;;
  *) echo "Mode inconnu : $MODE"; exit 1 ;;
esac

echo "Suivre l'alerte : $PROM/alerts  (état pending puis firing) et le panneau 'Alertes actives' dans Grafana."
