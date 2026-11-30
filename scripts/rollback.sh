#!/usr/bin/env bash
# Retour arrière : revient à la révision précédente (ou à celle passée en argument).
# Usage : scripts/rollback.sh            -> révision précédente
#         scripts/rollback.sh 3          -> révision 3
set -euo pipefail
NS=library
DEPLOY=deployment/library-app

echo "== Historique des révisions =="
kubectl -n "$NS" rollout history "$DEPLOY"

if [ -n "${1:-}" ]; then
  kubectl -n "$NS" rollout undo "$DEPLOY" --to-revision="$1"
else
  kubectl -n "$NS" rollout undo "$DEPLOY"
fi
kubectl -n "$NS" rollout status "$DEPLOY" --timeout=180s

echo "== Image désormais déployée =="
kubectl -n "$NS" get "$DEPLOY" -o jsonpath='{.spec.template.spec.containers[0].image}'; echo
