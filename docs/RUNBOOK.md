# Runbook d'exploitation (E12)

## Démarrage et arrêt
```bash
# 1. Docker Desktop lancé
minikube start                         # cluster (toujours en premier)
cd infra && docker compose up -d       # Jenkins, SonarQube, Nexus, smee
kubectl get pods -A
bash scripts/port-forward.sh           # accès navigateur API / Grafana / Prometheus
# arrêt
cd infra && docker compose stop ; minikube stop
```

## Variables de configuration
| Variable | Source | Valeur par défaut |
|---|---|---|
| `DB_HOST`, `DB_PORT`, `DB_NAME` | ConfigMap `library-config` | mysql / 3306 / librarydb |
| `DB_USER`, `DB_PASSWORD` | Secret `library-db-secret`, créé par Jenkins | — |
| `SERVER_PORT` | env | 8080 |

## Diagnostic
| Symptôme | Commandes | Cause probable |
|---|---|---|
| Pod `library-app` en `CrashLoopBackOff` | `kubectl -n library logs deploy/library-app --previous` | MySQL pas prêt, mauvais Secret |
| Pod en `ImagePullBackOff` | `kubectl -n library describe pod -l app=library-app` | image inexistante ou dépôt Docker Hub privé |
| Readiness KO | `kubectl -n library describe pod ...` (Events) | démarrage lent, mémoire insuffisante |
| MySQL `Pending` | `kubectl -n library get pvc` | PVC non lié : `minikube addons enable storage-provisioner` |
| Pipeline bloqué sur *Quality Gate* | SonarQube > Administration > Webhooks > dernière livraison | webhook absent ou URL ≠ `http://jenkins:8080/sonarqube-webhook/` |
| Stage Déploiement : `connection refused` / `timeout` vers 192.168.49.2 | `docker network inspect minikube` (Jenkins doit y être) | outillage lancé avant Minikube : `minikube start` puis `docker compose up -d --force-recreate jenkins` |
| `bash\r: No such file` dans Jenkins | — | fins de ligne CRLF : vérifier `.gitattributes`, puis `git add --renormalize . && git commit` |
| Stage OWASP très long ou 403 | logs du stage | clé NVD absente ou invalide |
| Webhook GitHub sans effet | GitHub > Webhooks > Recent Deliveries | conteneur `smee` arrêté ou mauvaise `SMEE_URL` (`docker logs smee`) |
| Prometheus ne voit pas l'app | http://localhost:9090/targets (après `scripts/port-forward.sh`) | Service `library-app` sans endpoints (pods non prêts) |

Commandes générales :
```bash
kubectl -n library get all
kubectl -n library get events --sort-by=.lastTimestamp | tail -20
kubectl -n library logs -l app=library-app --tail=100
kubectl -n library exec -it deploy/mysql -- sh -c 'mysql -uroot -p"$MYSQL_ROOT_PASSWORD" librarydb -e "show tables;"'
```

## Retour arrière (rollback)
**Automatique** : si `rollout status` ou les smoke tests échouent, le Jenkinsfile exécute `kubectl rollout undo`.

**Manuel** :
```bash
bash scripts/rollback.sh          # révision précédente
bash scripts/rollback.sh 3        # révision précise (voir l'historique affiché)
```
**Démonstration** : déployez une version cassée, par exemple via une image qui n'existe pas.
```bash
kubectl -n library set image deploy/library-app app=VOTRE_USER/library-app:inexistant
kubectl -n library rollout status deploy/library-app --timeout=60s   # échoue
bash scripts/rollback.sh                                              # retour à l'image précédente
```
Avec `maxUnavailable: 0`, les anciens pods continuent de servir pendant l'incident.

## Sauvegarde et restauration MySQL
```bash
# sauvegarde
kubectl -n library exec deploy/mysql -- sh -c 'mysqldump -uroot -p"$MYSQL_ROOT_PASSWORD" librarydb' > backup-$(date +%F).sql
# restauration
kubectl -n library exec -i deploy/mysql -- sh -c 'mysql -uroot -p"$MYSQL_ROOT_PASSWORD" librarydb' < backup-AAAA-MM-JJ.sql
```

## Mise à jour de la configuration Prometheus
```bash
kubectl apply -f k8s/monitoring/prometheus.yaml
kubectl -n monitoring rollout restart deploy/prometheus
```

## Limites connues
- SonarQube utilise sa base embarquée H2 : convient à la démonstration, pas à la production.
- Il y a une seule instance MySQL, sans réplication. La sauvegarde est manuelle.
- `ddl-auto: update` gère le schéma. Une vraie production utiliserait Flyway ou Liquibase.
- Jenkins tourne en root avec le socket Docker de l'hôte. C'est acceptable en local uniquement.
- Le webhook passe par le relais smee.io : le conteneur `smee` doit tourner. Solution de secours : *Scan Multibranch Pipeline Now* dans Jenkins.
- Il n'y a ni TLS ni authentification sur l'API (hors périmètre). Les interfaces d'administration ne sont exposées qu'en local.
- Les alertes sont visibles dans Prometheus et Grafana, sans notification (pas d'Alertmanager).
