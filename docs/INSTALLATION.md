# Installation complète — Windows 11 + Docker Desktop

Outils : Windows 11, **Docker Desktop** (moteur WSL2), **Git Bash**, VS Code et un compte GitHub.
Tout est gratuit, et aucune carte bancaire n'est demandée.
Toutes les commandes ci-dessous se tapent dans **Git Bash**, sauf mention contraire.

Ressources conseillées : 16 Go de RAM au minimum (32 Go, c'est confortable), et 40 Go de disque libres.

---

## 0. Préparer Windows (une seule fois)

### 0.1 Donner assez de mémoire à Docker Desktop
Docker Desktop (moteur WSL2) prend sa mémoire dans WSL. Créez le fichier `C:\Users\<vous>\.wslconfig` :
```ini
[wsl2]
memory=10GB
processors=6
swap=4GB
```
Puis, dans **PowerShell** : `wsl --shutdown`, et relancez Docker Desktop.
*(Avec 32 Go de RAM, vous pouvez mettre `memory=14GB`.)*

**PC de 16 Go** : fermez Chrome, les jeux et les launchers (Steam, Epic…) pendant le travail. Ils consomment plusieurs Go.

Dans Docker Desktop, ouvrez **Settings > General** et vérifiez que « Use the WSL 2 based engine » est coché.
**Settings > Kubernetes** doit rester **désactivé** : on utilise Minikube.

### 0.2 Installer Minikube et kubectl
Dans **PowerShell** :
```powershell
winget install Kubernetes.minikube
winget install Kubernetes.kubectl
```
Fermez puis rouvrez Git Bash, et vérifiez :
```bash
docker version && minikube version && kubectl version --client && git --version
```

### 0.3 Git : fins de ligne
Le fichier `.gitattributes` du projet force les fins de ligne LF, ce qui est indispensable pour que les scripts tournent dans Jenkins (Linux).
Configurez aussi :
```bash
git config --global core.autocrlf input
git config --global user.name "Prénom Nom"
git config --global user.email "vous@exemple.tn"

# Empêche Git Bash de transformer les chemins Linux (/var/...) en chemins Windows
echo 'export MSYS_NO_PATHCONV=1' >> ~/.bashrc && source ~/.bashrc
```

## 1. Dépôt GitHub (E01)
1. Sur GitHub, créez un dépôt **public**, par exemple `library-devops`, sans README.
2. Dézippez le projet, par exemple dans `C:\devops\library-devops`, et ouvrez-le dans VS Code.
3. Dans Git Bash, dans le dossier du projet :
```bash
git init
git add .
git commit -m "Initial commit: library-app + chaîne CI/CD"
git branch -M main
git remote add origin https://github.com/<votre-user>/library-devops.git
git push -u origin main
git checkout -b develop && git push -u origin develop
```
4. Ouvrez **GitHub > Settings > Collaborators** et ajoutez les membres de l'équipe.
5. Ouvrez **Settings > Branches > Add rule** pour `main` : cochez « Require a pull request before merging ».

## 2. Comptes gratuits (e-mail uniquement)
- **Docker Hub** (https://hub.docker.com) : créez un compte, un dépôt **public** `library-app` et un *Access Token* (Account settings > Personal access tokens).
  Dans le `Jenkinsfile`, remplacez `VOTRE_USER_DOCKERHUB` par votre identifiant Docker Hub, puis faites un commit et un push.
- **Clé NVD** : https://nvd.nist.gov/developers/request-an-api-key (la clé arrive par e-mail).
- **GitHub token** (si le dépôt est privé) : Settings > Developer settings > Personal access tokens > *Tokens (classic)*, avec la portée `repo`.

## 3. Démarrer Minikube (toujours AVANT l'outillage)
```bash
bash scripts/minikube-setup.sh
kubectl get nodes          # STATUS = Ready
```
Le script crée le fichier `kubeconfig-jenkins.yaml` (ignoré par Git). Il servira à l'étape 7.

## 4. Lancer Jenkins, SonarQube, Nexus et le relais webhook
1. Ouvrez https://smee.io, cliquez sur **Start a new channel** et copiez l'URL (par exemple `https://smee.io/AbCdEf123`).
2. Créez le fichier de configuration :
```bash
cp infra/.env.example infra/.env
# ouvrez infra/.env dans VS Code et collez votre URL smee
```
3. Lancez l'outillage :
```bash
cd infra
docker compose up -d --build      # 1er build de l'image Jenkins : 5 à 10 min
docker compose ps                 # 4 conteneurs "running"
cd ..
```

| Outil | URL (navigateur Windows) | Premier accès |
|---|---|---|
| Jenkins | http://localhost:8080 | `docker exec jenkins cat /var/jenkins_home/secrets/initialAdminPassword` |
| SonarQube | http://localhost:9000 | admin / admin, puis choisissez un nouveau mot de passe (attendez 2 à 3 min au 1er démarrage) |
| Nexus | http://localhost:8081 | admin / `docker exec nexus cat /nexus-data/admin.password` (attendez 2 à 3 min) |

## 5. Configuration SonarQube
1. Ouvrez **My Account > Security > Generate Tokens**, avec le type *Global Analysis Token*, et copiez le token.
2. Ouvrez **Administration > Configuration > Webhooks > Create** :
   - Name : `jenkins`
   - URL : `http://jenkins:8080/sonarqube-webhook/` (nom du conteneur, pas `localhost`)

   Sans ce webhook, le pipeline reste bloqué au stage Quality Gate.

## 6. Configuration Nexus
1. À l'assistant du 1er login : choisissez un nouveau mot de passe, puis **Disable anonymous access**.
2. Ouvrez **Settings (roue dentée) > Security > Users > Create local user** : `ci-deployer`, avec le rôle `nx-admin` (suffisant pour la démo).
3. Les dépôts `maven-releases` et `maven-snapshots` existent déjà.

## 7. Configuration Jenkins
1. Ouvrez http://localhost:8080, collez le mot de passe initial, choisissez **Install suggested plugins** et créez votre compte admin.
2. Ouvrez **Manage Jenkins > Credentials > System > Global credentials > Add Credentials** et créez :

| ID (exactement) | Kind | Contenu |
|---|---|---|
| `sonar-token` | Secret text | token SonarQube |
| `nexus-credentials` | Username with password | `ci-deployer` / son mot de passe |
| `dockerhub-credentials` | Username with password | user Docker Hub / access token |
| `nvd-api-key` | Secret text | clé NVD |
| `kubeconfig` | Secret file | téléversez `kubeconfig-jenkins.yaml` |
| `mysql-credentials` | Username with password | `library` / `DemoPass2026!` (fictif) |
| `mysql-root-password` | Secret text | `DemoRoot2026!` (fictif) |
| `grafana-admin` | Username with password | `admin` / `DemoGrafana2026!` (fictif) |
| `github-credentials` | Username with password | user GitHub / token (si dépôt privé) |

3. Ouvrez **Manage Jenkins > System > SonarQube servers**, cochez *Environment variables* et ajoutez :
   - Name : `sonarqube`
   - Server URL : `http://sonarqube:9000`
   - Token : `sonar-token`

   Enregistrez.
4. Créez le job : **New Item**, nom `library-app`, type **Multibranch Pipeline**.
   - Branch Sources : **GitHub**, credentials `github-credentials` (ou aucun si le dépôt est public), URL du dépôt.
   - Behaviours : ajoutez *Discover tags*.
   - Build strategies : ajoutez *Regular branches*, *Change requests* et *Tags*.
   - Build Configuration : `by Jenkinsfile`, Script Path `Jenkinsfile`.
   - Enregistrez. Jenkins scanne le dépôt et lance un build par branche.

Vérification rapide de l'accès au cluster depuis Jenkins :
```bash
docker cp kubeconfig-jenkins.yaml jenkins:/tmp/kc
docker exec jenkins kubectl --kubeconfig=/tmp/kc get nodes      # doit afficher "minikube Ready"
docker exec jenkins rm /tmp/kc
```

## 8. Webhook GitHub → smee → Jenkins
Ouvrez **GitHub > votre dépôt > Settings > Webhooks > Add webhook** :
- Payload URL : votre URL smee (`https://smee.io/AbCdEf123`)
- Content type : `application/json`
- Événements : *Let me select* > **Pushes** et **Pull requests**

Test :
```bash
git checkout develop
git commit --allow-empty -m "ci: test webhook"
git push
```
Dans les secondes qui suivent, un build `develop` démarre dans Jenkins, et `docker logs smee` affiche la requête reçue.

## 9. Premier pipeline complet
- Sur `develop`, les stages vont jusqu'au push Docker Hub, sans déploiement.
- Le 1er scan OWASP télécharge la base NVD et prend **10 à 20 min**. Les builds suivants vont vite.

Ouvrez ensuite une Pull Request `develop → main` sur GitHub et fusionnez-la. Le build `main` déploie sur Minikube :
```bash
kubectl get all -n library
kubectl get all -n monitoring
bash scripts/port-forward.sh       # laisser ouvert
```

| Service | URL |
|---|---|
| API (Swagger) | http://localhost:8090/swagger-ui.html |
| Grafana | http://localhost:3000 (credential `grafana-admin`), dossier *DevOps* |
| Prometheus | http://localhost:9090/alerts |

## 10. Release
```bash
git checkout main && git pull
git tag v1.0.0 && git push origin v1.0.0
```
Le build du tag publie `library-app-1.0.0.jar` dans `maven-releases` et déploie cette version.

---

## Chaque jour : ordre de démarrage
1. Lancez Docker Desktop.
2. `minikube start`
3. `cd infra && docker compose up -d`
4. Si vous en avez besoin : `bash scripts/port-forward.sh`

Pour arrêter : `cd infra && docker compose stop`, puis `minikube stop`.

> Si l'IP de Minikube change (après un `minikube delete`, par exemple), relancez `scripts/minikube-setup.sh`
> et remplacez le fichier du credential `kubeconfig` dans Jenkins.
