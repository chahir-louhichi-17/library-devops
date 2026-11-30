# Guide de l'équipe : comprendre et avancer pas à pas

## 1. Tout est gratuit, et aucune carte bancaire n'est demandée
| Outil | Rôle | Licence | Compte nécessaire ? |
|---|---|---|---|
| Docker Desktop (usage personnel/éducatif), Git, VS Code | conteneurs, versions, éditeur | gratuit | non |
| Java 17 (Temurin), Maven, Spring Boot, MySQL Community | application | open source | non |
| Jenkins | exécute le pipeline | open source (MIT) | non |
| SonarQube Community | qualité du code | open source (LGPL) | non |
| Nexus Repository (édition gratuite) | stocke les .jar | gratuit | non |
| Minikube, kubectl | Kubernetes local | open source | non |
| Prometheus, Grafana OSS | métriques, dashboards | open source | non |
| Trivy, OWASP Dependency-Check | scans de sécurité | open source | non |
| smee.io (+ smee-client) | relaie le webhook GitHub vers votre PC | open source | **non** |
| GitHub | héberge le dépôt | service gratuit | oui, e-mail seulement |
| Docker Hub | héberge l'image Docker | service gratuit | oui, e-mail seulement |
| Clé API NVD | accélère OWASP Dependency-Check | gratuit | e-mail seulement |

Sur cette liste, seuls GitHub et Docker Hub ne sont pas open source. L'offre gratuite suffit et ne demande aucune carte.

## 2. Les idées en une ligne chacune
- **Git / GitHub** : l'historique du code. Chacun travaille sur sa branche puis demande une fusion (*Pull Request*).
- **Webhook** : GitHub prévient Jenkins « il y a du nouveau code » dès qu'on fait un push.
- **Jenkins** : un robot qui lit le `Jenkinsfile` et exécute les étapes dans l'ordre. Si une étape échoue, il s'arrête.
- **Maven** : compile le code, lance les tests et fabrique le `.jar`.
- **Tests unitaires** : testent une classe toute seule, avec de faux dépôts (*mocks*).
- **Tests d'intégration** : testent la chaîne entière API → service → base de données.
- **SonarQube** : relit le code et note sa qualité. Si la note est mauvaise (*Quality Gate* rouge), le pipeline s'arrête.
- **Nexus** : un entrepôt où l'on range chaque version du `.jar`.
- **Docker** : met l'application et tout ce dont elle a besoin dans une « boîte » (image) qui tourne partout pareil.
- **Docker Hub** : l'entrepôt des images Docker.
- **Trivy / OWASP** : cherchent des failles connues dans l'image et dans les bibliothèques utilisées.
- **Kubernetes (Minikube)** : lance les conteneurs, les redémarre s'ils tombent et répartit le trafic.
- **Prometheus** : collecte des chiffres toutes les 15 s (requêtes, erreurs, CPU…) et déclenche des alertes.
- **Grafana** : affiche ces chiffres sous forme de graphes.

## 3. Le trajet d'une modification
```
Tu modifies le code → git push → GitHub → (smee) → Jenkins
   1 Build  2 Tests unitaires  3 Tests d'intégration  4 Sonar  5 Quality Gate
   6 OWASP  7 Nexus  8 Image Docker  9 Trivy  10 Docker Hub
   11 Kubernetes  12 Smoke tests → Prometheus → Grafana
```
Une étape rouge arrête tout ce qui suit. C'est exactement ce que le jury veut voir.

## 4. Ordre de travail conseillé (calé sur les jalons)
### Semaine 1 — Installation et J1 (CI)
1. **Une seule personne** (le PC le plus puissant, Windows 11 + Docker Desktop) installe tout en suivant `INSTALLATION.md`, sections 0 à 4.
2. Elle crée le dépôt GitHub et y pousse le projet, puis ajoute les autres membres comme collaborateurs.
3. Elle configure Jenkins (section 7), le webhook smee (section 8) et lance un premier build sur `develop`.
4. Objectif J1 : les stages Build, Tests unitaires et Tests d'intégration sont verts, et le build se déclenche tout seul après un push.
5. Capture d'écran de chaque preuve dans `docs/preuves/`, **avec la date visible**.

### Semaine 2 — J2 (qualité et artéfacts)
1. Configurez SonarQube (token + webhook) et Nexus (utilisateur `ci-deployer`).
2. Lancez un build : le Quality Gate et la publication sur Nexus passent au vert.
3. Corrigez 2 ou 3 remarques Sonar sur une branche `feature/sonar-fixes` et gardez les captures avant/après.
4. Créez le compte Docker Hub et le token, puis vérifiez que l'image arrive bien sur Docker Hub.

### Semaine 3 — J3 (déploiement)
1. Faites une PR de `develop` vers `main` et fusionnez-la. Le déploiement sur Minikube démarre.
2. Lancez `kubectl get all -n library`, puis ouvrez Swagger et testez l'API.
3. Faites la démo de rollback (voir `RUNBOOK.md`) et gardez les captures.

### Semaine 4 — J4 (supervision, sécurité, rapport)
1. Lancez `scripts/generate-traffic.sh` puis capturez le dashboard Grafana.
2. Lancez `scripts/test-alert.sh refused ...` puis capturez l'alerte « firing ».
3. Montrez le blocage : un test cassé (voir `TESTS.md`) et la capture du pipeline rouge.
4. Rédigez le rapport, enregistrez la vidéo de secours et répétez la démo **au moins 2 fois**.

## 5. Le travail en équipe au quotidien
Une seule machine fait tourner Jenkins et Minikube. Les autres membres **n'ont pas besoin de tout installer** : ils codent sur leur PC et poussent sur GitHub, et le robot fait le reste.
```bash
git checkout develop && git pull                 # se mettre à jour
git checkout -b feature/ma-tache                 # une branche par tâche
# ... modifier, puis :
mvn test                                         # (facultatif) vérifier en local
git add . && git commit -m "feat: ajout de ..."  # message clair
git push -u origin feature/ma-tache
# sur GitHub : Pull Request vers develop -> attendre le pipeline vert -> un autre membre relit -> Merge
```
Règles d'équipe :
- Personne ne pousse directement sur `main`. Chaque tâche a son issue GitHub.
- Chacun fait **ses propres commits** sous son nom. Le jury regarde les contributions individuelles.
- Le PC qui héberge Jenkins doit être allumé, avec Docker Desktop, `minikube start` et `docker compose up -d` lancés (le relais smee démarre avec), pour que les builds tournent.

## 6. Répartition proposée
| Rôle | Responsable de | Exigences |
|---|---|---|
| A — CI / Jenkins | Jenkinsfile, webhook, Nexus, stratégie Git | E01, E02, E03, E07 |
| B — Tests et qualité | tests unitaires et d'intégration, SonarQube, corrections | E04, E05, E06 |
| C — Conteneurs et Kubernetes | Docker, Compose, manifests, rollback | E08, E09, E12 |
| D — Supervision et sécurité | Prometheus, Grafana, alertes, Trivy, OWASP, secrets | E10, E11 |

À 2 personnes, prenez A + B et C + D. À 3 personnes, prenez A, B et C + D.
Le rapport est rédigé à plusieurs : chacun écrit les chapitres de ses exigences.

## 7. Si ça bloque
- Lisez d'abord le **stage rouge** dans Jenkins : cliquez dessus, puis sur *Logs*. L'erreur est presque toujours dans les 20 dernières lignes.
- Consultez ensuite le tableau *Diagnostic* de `RUNBOOK.md`.
- Côté Kubernetes : `kubectl -n library describe pod <nom>`, puis la section *Events* en bas.
