# library-app — Projet fil rouge DevOps / DevSecOps (5A Cloud & Cyber)

API REST de **gestion de bibliothèque** (livres, adhérents, emprunts) en **Spring Boot 3 / Java 17 / MySQL 8**, livrée par une chaîne CI/CD complète :

```
Développeur → push / PR GitHub → webhook → Jenkins (Multibranch)
  checkout → build → tests unitaires → tests d'intégration → SonarQube + Quality Gate
  → OWASP Dependency-Check → publication Nexus → build image Docker → scan Trivy → push Docker Hub
  → déploiement Minikube (app + MySQL) → smoke tests (rollback auto si KO)
  → Prometheus (métriques + alertes) → Grafana
```

Toute étape bloquante en échec arrête le pipeline. Les étapes aval ne s'exécutent pas.

## Règles métier (utilisées par les tests)
- Un livre a un stock total et un stock disponible. Un emprunt retire un exemplaire, un retour en rend un.
- Un emprunt est impossible si aucun exemplaire n'est disponible (HTTP 409).
- Un adhérent a au plus **3 emprunts simultanés**. Un emprunt dure **14 jours**.
- Les ISBN et les e-mails sont uniques. Un livre emprunté ne peut pas être supprimé.

## API
| Méthode | URL | Rôle |
|---|---|---|
| POST/GET | `/api/books`, `/api/books/{id}` | créer / lister / consulter un livre |
| DELETE | `/api/books/{id}` | supprimer (refusé si emprunté) |
| POST/GET | `/api/members`, `/api/members/{id}` | adhérents |
| GET | `/api/members/{id}/loans` | emprunts d'un adhérent |
| POST | `/api/loans` `{bookId, memberId}` | emprunter |
| POST | `/api/loans/{id}/return` | rendre |
| GET | `/actuator/health`, `/actuator/prometheus` | santé, métriques |
| GET | `/swagger-ui.html` | documentation interactive |

## Arborescence
```
├── Jenkinsfile                 pipeline déclaratif (E02)
├── pom.xml                     build, tests, JaCoCo, OWASP, Nexus
├── Dockerfile / .dockerignore  image d'exécution non-root (E08)
├── docker-compose.yml          app + MySQL en local
├── ci/settings.xml             serveurs Nexus (identifiants injectés par Jenkins)
├── src/main/java/...           code applicatif
├── src/test/java/.../service   tests unitaires (*Test, Mockito)
├── src/test/java/.../it        tests d'intégration (*IT, API → BD H2 isolée)
├── k8s/app                     namespace, ConfigMap, MySQL + PVC, app + Service (E09)
├── k8s/monitoring              Prometheus (+ alertes), Grafana (provisionné) (E10)
├── monitoring/                 export JSON du dashboard Grafana
├── infra/                      Jenkins + SonarQube + Nexus + relais smee (docker compose, Windows/Docker Desktop)
├── scripts/                    setup Minikube, port-forward, smoke tests, rollback, trafic, alertes
├── security/ + .trivyignore    exceptions de sécurité justifiées (E11)
└── docs/                       installation, runbook, tests, sécurité, démo, exigences
```

## Démarrage rapide (app seule, sans CI)
```bash
cp .env.example .env
# construire le jar (Maven local, ou via Docker si Maven n'est pas installé)
MSYS_NO_PATHCONV=1 docker run --rm -v "$PWD":/app -v "$HOME/.m2":/root/.m2 -w /app maven:3.9-eclipse-temurin-17 \
  mvn -B package -DskipUTs=true -DskipITs=true
docker compose up -d --build
curl http://localhost:8085/actuator/health
```

## Commandes Maven utiles
| Commande | Effet |
|---|---|
| `mvn test` | tests unitaires + rapport `target/surefire-reports` |
| `mvn verify` | + tests d'intégration (`target/failsafe-reports`) + couverture fusionnée `target/site/jacoco-merged` |
| `mvn verify -DskipUTs=true` | tests d'intégration seuls |
| `mvn org.owasp:dependency-check-maven:check -DnvdApiKey=...` | scan des dépendances |

## Documentation
- [docs/GUIDE-EQUIPE.md](docs/GUIDE-EQUIPE.md) : **commencez ici** (outils gratuits, concepts, planning, travail en équipe)
- [docs/INSTALLATION.md](docs/INSTALLATION.md) : installation pas à pas de tout l'environnement sur votre PC
- [docs/RUNBOOK.md](docs/RUNBOOK.md) : exploitation, diagnostic, sauvegarde, rollback, limites (E12)
- [docs/TESTS.md](docs/TESTS.md) : matrice des tests et démonstration du blocage
- [docs/SECURITE.md](docs/SECURITE.md) : secrets, seuils, procédure d'exception
- [docs/DEMO.md](docs/DEMO.md) : scénario de soutenance (15 min) et plan de secours
- [docs/EXIGENCES.md](docs/EXIGENCES.md) : tableau exigences E01–E12 ↔ preuves

## Stratégie Git
- `main` : version démontrable. Merge par PR uniquement. Déploie sur Minikube.
- `develop` : intégration. Publie le SNAPSHOT sur Nexus et l'image sur le registre.
- `feature/<sujet>` : développement. CI seule (build, tests, Sonar, scans).
- tag `vX.Y.Z` : release. Publie sur `maven-releases` et déploie.
