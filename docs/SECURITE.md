# Sécurité et politique de qualité (E11)

## Gestion des secrets
- **Aucun secret dans le dépôt.** `.env`, `kubeconfig*`, `*.key` et `*.pem` sont dans `.gitignore`. Les valeurs d'exemple sont fictives.
- Jenkins stocke les secrets en **credentials**. Ils sont injectés par `withCredentials`, et Jenkins les masque (`****`) dans les logs.
  Le bloc de création des Secrets Kubernetes tourne en `set +x`.
- Le Secret Kubernetes `library-db-secret` est créé ou mis à jour par le pipeline (`kubectl create secret --dry-run | apply`).
- `ci/settings.xml` ne contient que des références `${env.NEXUS_USER}`.
- L'image tourne en **utilisateur non root** (UID 10001) avec `allowPrivilegeEscalation: false`.
- Vérification avant rendu : `git log -p | grep -iE "password|token|secret"` ne doit rien remonter de réel.
  On peut aussi lancer `trivy fs --scanners secret .`

## Règles bloquantes
| Contrôle | Outil | Seuil bloquant | Justification |
|---|---|---|---|
| Tests | JUnit / Failsafe | 1 test en échec | une régression ne doit pas être livrée |
| Qualité | SonarQube Quality Gate | gate rouge | bugs ou vulnérabilités dans le nouveau code, couverture insuffisante |
| Dépendances | OWASP Dependency-Check | CVSS ≥ 7.0 (HIGH/CRITICAL) | exploitabilité élevée ; MEDIUM suivies sans blocage |
| Image | Trivy | HIGH/CRITICAL **avec correctif disponible** (`--ignore-unfixed`) | on bloque ce qu'on peut corriger ; le non-corrigeable est tracé dans le rapport complet |
| Déploiement | `rollout status` + smoke tests | échec | rollback automatique |

## Mesures de réduction du risque déjà en place
- L'image de base est minimale (`eclipse-temurin:17-jre-alpine`, JRE seul) et `apk upgrade` est appliqué au build.
- Les dépendances sont gérées par le BOM Spring Boot, avec une version récente et figée dans le `pom.xml`.
- Le rapport Trivy complet (table + JSON) et le rapport OWASP (HTML/XML/JSON) sont archivés à chaque build.

## Procédure d'exception (vulnérabilité acceptée temporairement)
Elle s'applique uniquement si aucune correction n'est possible à court terme : pas de version corrigée, ou faux positif avéré.
1. Analysez la CVE : composant, chemin d'utilisation, exploitabilité dans notre contexte.
2. Ouvrez une **issue GitHub** « Exception sécurité CVE-XXXX » avec l'analyse et le risque résiduel.
3. Faites approuver l'exception par l'encadrant ou le responsable sécurité de l'équipe, dans un commentaire de l'issue.
4. Ajoutez la suppression avec **justification, approbateur et date d'expiration** :
   - Dependency-Check : `security/dependency-check-suppressions.xml` (attribut `until`)
   - Trivy : `.trivyignore` (commentaire au-dessus de la ligne CVE)
5. Faites une PR qui référence l'issue. Le rescan doit passer, et le résultat est consigné dans le rapport.
6. À l'expiration, la suppression devient inactive (Dependency-Check) ou doit être retirée (Trivy). La CVE est alors réévaluée.

## Journal des vulnérabilités (à compléter pendant le projet)
| Date | Outil | CVE / composant | Sévérité | Action (mise à jour / exception) | Rescan |
|---|---|---|---|---|---|
| | | | | | |
