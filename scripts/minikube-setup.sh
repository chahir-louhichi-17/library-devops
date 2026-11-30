#!/usr/bin/env bash
# Démarre Minikube et génère le kubeconfig à charger dans Jenkins
# (credential "Secret file", id = kubeconfig).
# Fonctionne dans Git Bash (Windows) comme sous Linux.
set -euo pipefail

minikube start --driver=docker --cpus=4 --memory=4g --kubernetes-version=v1.31.0
minikube addons enable metrics-server

NODE_IP=$(minikube ip)

# Sous Docker Desktop, le kubeconfig pointe vers https://127.0.0.1:<port>, une adresse
# que le conteneur Jenkins ne peut pas joindre. On le réécrit vers l'IP du nœud
# sur le réseau Docker "minikube", que Jenkins rejoint : https://<ip>:8443
minikube kubectl -- config view --flatten --minify \
  | sed -E "s#server: https://[^ ]+#server: https://${NODE_IP}:8443#" > kubeconfig-jenkins.yaml

echo
echo "IP du nœud Minikube : ${NODE_IP}"
grep "server:" kubeconfig-jenkins.yaml
echo "Fichier kubeconfig-jenkins.yaml généré (ignoré par Git)."
echo "-> Jenkins > Credentials > Secret file > id : kubeconfig"
