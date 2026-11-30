#!/usr/bin/env bash
# Smoke tests post-déploiement (≥ 2 vérifications : santé + fonctionnalité métier).
# Usage : scripts/smoke-test.sh http://<ip-minikube>:30080
set -euo pipefail

BASE_URL="${1:?Usage: $0 <base-url>}"
PASS=0

check() { echo "[OK] $1"; PASS=$((PASS + 1)); }
fail()  { echo "[KO] $1" >&2; exit 1; }

echo "== Smoke tests sur ${BASE_URL} ($(date -Iseconds)) =="

# S1 - santé : attendre que l'application réponde UP (max ~2 min)
for i in $(seq 1 24); do
  if curl -fsS "${BASE_URL}/actuator/health" 2>/dev/null | grep -q '"status":"UP"'; then
    check "S1 santé /actuator/health = UP"
    break
  fi
  [ "$i" -eq 24 ] && fail "S1 l'application ne répond pas UP"
  sleep 5
done

# S2 - métier : créer un livre puis le relire
ISBN="SMK$(date +%s)"
CREATED=$(curl -fsS -X POST "${BASE_URL}/api/books" -H 'Content-Type: application/json' \
  -d "{\"isbn\":\"${ISBN}\",\"title\":\"Smoke test\",\"author\":\"CI\",\"totalCopies\":1}") \
  || fail "S2 création d'un livre"
ID=$(echo "$CREATED" | sed -E 's/.*"id":([0-9]+).*/\1/')
curl -fsS "${BASE_URL}/api/books/${ID}" | grep -q "\"isbn\":\"${ISBN}\"" \
  || fail "S2 relecture du livre ${ID}"
check "S2 création + consultation d'un livre (id=${ID})"

# S3 - observabilité : métriques exposées pour Prometheus
curl -fsS "${BASE_URL}/actuator/prometheus" | grep -q "library_loans_created_total" \
  || fail "S3 endpoint Prometheus"
check "S3 métriques Prometheus exposées"

echo "== ${PASS} smoke tests réussis =="
