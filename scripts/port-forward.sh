#!/usr/bin/env bash
# Sous Windows / Docker Desktop, les NodePort Minikube ne sont pas joignables
# depuis le navigateur. Ce script ouvre des tunnels vers localhost.
# Laisser ce terminal ouvert ; Ctrl+C pour tout arrêter.
set -uo pipefail

kubectl -n library    port-forward svc/library-app 8090:8080 &
kubectl -n monitoring port-forward svc/grafana     3000:3000 &
kubectl -n monitoring port-forward svc/prometheus  9090:9090 &

echo "API        : http://localhost:8090/swagger-ui.html"
echo "Grafana    : http://localhost:3000"
echo "Prometheus : http://localhost:9090/alerts"
trap 'kill $(jobs -p) 2>/dev/null' EXIT
wait
