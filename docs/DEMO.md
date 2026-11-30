# Scénario de soutenance (15 min + 5 min de questions)

## Préparation (la veille et 30 min avant)
- [ ] Docker Desktop, `minikube start`, `cd infra && docker compose up -d` (Jenkins, Sonar, Nexus, smee), `bash scripts/port-forward.sh`
- [ ] Faites un build vert récent sur `main`, avec les pods `Running` dans `library` et `monitoring`
- [ ] Préparez la branche `feature/demo-echec` (test cassé, voir TESTS.md), sans la pousser
- [ ] Lancez `bash scripts/generate-traffic.sh http://localhost:8090 100` pour remplir les graphes
- [ ] Ouvrez les onglets : GitHub, Jenkins, SonarQube, Nexus, Docker Hub, Grafana, Prometheus /alerts, terminal
- [ ] **Plan de secours** : captures horodatées de chaque étape, plus une vidéo de 3 à 5 min du pipeline complet, dans `docs/preuves/`

## Déroulé
| Temps | Séquence | Qui | Actions / ce que le jury voit |
|---|---|---|---|
| 0–3 | Présentation | membre 1 | application et règles métier, schéma de la chaîne, répartition des rôles |
| 3–7 | CI et tests | membre 2 | push de `feature/demo-echec` : webhook → build → **stage Tests unitaires rouge**, stages aval *skipped*. Correction, push, pipeline vert. Rapports JUnit unitaires et intégration, couverture JaCoCo |
| 7–10 | Qualité et livraison | membre 3 | SonarQube : Quality Gate vert et historique des corrections. Nexus : `maven-snapshots` / `maven-releases`. Docker Hub : tags versionnés. Rapports OWASP et Trivy |
| 10–13 | Déploiement | membre 4 | `kubectl get all -n library`, Swagger : créer un livre puis l'emprunter. Log des smoke tests. **Rollback** : `scripts/rollback.sh` |
| 13–15 | Supervision et bilan | membre 1 | Grafana (trafic, latence, CPU, mémoire). `scripts/test-alert.sh refused <url>` : alerte *pending* puis *firing*. Limites et améliorations |

## Questions probables à préparer
- Pourquoi une base H2 pour les tests d'intégration plutôt qu'un MySQL ? Quelle limite cela pose-t-il ? *(Piste d'amélioration : Testcontainers.)*
- Comment le Quality Gate bloque-t-il le pipeline ? *(Webhook Sonar → `waitForQualityGate abortPipeline: true`.)*
- Pourquoi `--ignore-unfixed` sur Trivy, et quel est le risque résiduel ?
- Comment les secrets arrivent-ils jusqu'au pod sans apparaître dans Git ni dans les logs ?
- Différence entre readiness, liveness et startup probe ?
- Comment est garantie la traçabilité commit → jar → image → pod ? *(Tag `version-build-commit`, labels OCI, `change-cause`.)*
