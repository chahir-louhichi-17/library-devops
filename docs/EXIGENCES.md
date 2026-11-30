# Exigences ↔ réalisation ↔ preuves

| ID | Réalisation dans le dépôt | Preuve à capturer pour le rapport |
|---|---|---|
| E01 Git | branches `main` / `develop` / `feature/*`, PR, `.github/pull_request_template.md`, issues | graphe des branches, liste des PR fusionnées, *Insights > Contributors* |
| E02 Pipeline as Code | `Jenkinsfile` déclaratif, Multibranch, webhook GitHub | vue *Stage View*, *Recent Deliveries* du webhook, log « Started by GitHub push » |
| E03 Build | `mvn -B -ntp`, dépendances figées par le BOM Spring Boot, version `version-build-commit` | log du stage Build, jar archivé et empreinte Jenkins |
| E04 Tests unitaires | 11 tests (`*Test.java`), Mockito, rapport JUnit | onglet *Test Result*, build rouge de `feature/demo-echec` |
| E05 Tests d'intégration | 6 tests (`*IT.java`), H2 isolée, jeu de données réinitialisé | rapport `failsafe-reports` distinct, log du stage |
| E06 SonarQube | analyse à chaque build, `waitForQualityGate abortPipeline: true`, couverture JaCoCo | dashboard Sonar avant / après corrections, Quality Gate |
| E07 Nexus | `distributionManagement` snapshots + releases, `mvn deploy` depuis Jenkins | captures de `maven-snapshots` et de `maven-releases` (tag v1.0.0), log du deploy |
| E08 Docker | `Dockerfile` non root, `.dockerignore`, image taguée, Docker Hub, `docker-compose.yml`, `.env` | `docker images`, page Docker Hub, `docker compose ps` |
| E09 Kubernetes | Deployment / Service / ConfigMap / Secret / PVC, probes, MySQL (1 réplica, 2 si RAM suffisante) | `kubectl get all,pvc,cm,secret -n library`, `describe`, `logs` |
| E10 Supervision | Prometheus (découverte K8s), 4 alertes dont 1 métier, Grafana provisionné | `monitoring/grafana-dashboard.json`, captures du dashboard et de l'alerte *firing* |
| E11 DevSecOps | OWASP (CVSS ≥ 7 bloquant), Trivy (HIGH/CRITICAL bloquant), credentials, Secrets, procédure d'exception | rapports archivés, build bloqué par une vulnérabilité, `grep` sans secret |
| E12 Exploitabilité | `README.md`, `docs/INSTALLATION.md`, `docs/RUNBOOK.md` | test de reprise : rollback et restauration de sauvegarde, avec captures |

## Bonus possibles (+2 points, à valider par l'enseignant)
- **Helm** : transformer `k8s/app` en chart (`values.yaml` pour l'image et les réplicas).
- **ArgoCD / GitOps** : ArgoCD dans Minikube synchronise `k8s/`, et Jenkins ne fait plus que mettre à jour le tag d'image.
- **Testcontainers** : tests d'intégration sur un vrai MySQL au lieu de H2.
