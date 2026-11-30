# Stratégie et matrice de tests

| Niveau | Outil | Emplacement | Rapport | Exécution |
|---|---|---|---|---|
| Unitaires | JUnit 5 + Mockito + AssertJ | `src/test/java/.../service/*Test.java` | `target/surefire-reports` | stage *Tests unitaires* (`mvn test`) |
| Intégration | Spring Boot Test + MockMvc + H2 (mode MySQL) | `src/test/java/.../it/*IT.java` | `target/failsafe-reports` | stage *Tests d'intégration* (`mvn verify -DskipUTs=true`) |
| Smoke | bash + curl | `scripts/smoke-test.sh` | `smoke-report.txt` (archivé) | stage *Smoke tests*, sur Minikube |
| Couverture | JaCoCo (unitaires + intégration fusionnés) | — | `target/site/jacoco-merged` + SonarQube | à chaque build |

## Tests unitaires (11 scénarios, 2 services + 1 entité)
| ID | Composant | Scénario | Type |
|---|---|---|---|
| U1 | BookService | création : stock disponible = stock total | nominal |
| U2 | BookService | ISBN en double refusé, aucune écriture | erreur |
| U3 | BookService | livre inexistant → NotFoundException | erreur |
| U4 | BookService | suppression refusée si emprunts en cours | erreur |
| U5 | Book | impossible de rendre au-delà du stock total | erreur |
| U6 | LoanService | emprunt : stock −1, échéance J+14, métrique +1 | nominal |
| U7 | LoanService | plus d'exemplaire → refus, métrique « refusés » +1 | erreur |
| U8 | LoanService | limite de 3 emprunts simultanés | erreur |
| U9 | LoanService | adhérent inconnu → NotFoundException | erreur |
| U10 | LoanService | retour : stock restauré, double retour refusé | nominal + erreur |
| U11 | LoanService | détection du retard (horloge figée) | nominal |

Les dépôts JPA sont simulés (mocks). L'horloge est figée (`Clock.fixed`), ce qui rend les tests reproductibles quel que soit le jour d'exécution.

## Tests d'intégration (6 scénarios, API → service → JPA → BD)
| ID | Scénario | Résultat attendu |
|---|---|---|
| I1 | création → persistance → consultation d'un livre | 201 puis 200, ligne présente en base |
| I2 | emprunt de bout en bout | 201, stock en base à 0, emprunt visible côté adhérent |
| I3 | **échec contrôlé** : 2ᵉ emprunt du dernier exemplaire | 409, base inchangée (1 seul emprunt) |
| I4 | retour d'un emprunt | 200, stock en base restauré |
| I5 | **échec contrôlé** : données invalides | 400 |
| I6 | santé + métriques Prometheus | `UP`, `library_loans_created` exposé |

La base est isolée : H2 en mémoire, profil `test`. Le jeu de données est réinitialisé avant chaque test (`@BeforeEach`).

## Smoke tests post-déploiement
| ID | Vérification |
|---|---|
| S1 | `/actuator/health` = `UP` (avec attente jusqu'à 2 min) |
| S2 | création puis relecture d'un livre via l'API |
| S3 | `/actuator/prometheus` expose les métriques métier |

## Démonstration du blocage du pipeline
1. Créez une branche : `git checkout -b feature/demo-echec`.
2. Cassez une assertion, par exemple dans `LoanServiceTest.borrow_nominal` :
   remplacez `.isZero()` par `.isEqualTo(5)`.
3. Faites `git commit -am "demo: test en échec" && git push -u origin feature/demo-echec`, puis ouvrez une PR.
4. Résultat : le stage **Tests unitaires** passe au rouge. Le rapport JUnit montre le test en échec, et tous les stages suivants sont *skipped*. Pas de Sonar, de Nexus, d'image ni de déploiement. La PR est bloquée si la protection de branche est active.
5. Annulez le changement, poussez, et le pipeline repasse au vert.

On peut faire de même pour le **Quality Gate** : ajoutez une méthode avec un bug évident signalé par Sonar, par exemple une comparaison de `String` avec `==` dans du nouveau code non couvert.
