// =============================================================================
//  Pipeline CI/CD DevSecOps — library-app
//  Job Jenkins : "Multibranch Pipeline" branché sur le dépôt GitHub (webhook).
//  Toute étape en échec arrête le pipeline : les étapes aval ne sont pas exécutées.
// =============================================================================
pipeline {
    agent any

    options {
        timestamps()
        disableConcurrentBuilds()
        buildDiscarder(logRotator(numToKeepStr: '20'))
        timeout(time: 120, unit: 'MINUTES')
    }

    environment {
        APP_NAME      = 'library-app'
        NEXUS_URL     = 'http://nexus:8081'      // nom du conteneur sur le réseau Docker "devops"
        // >>> À ADAPTER : votre compte Docker Hub (dépôt public) <<<
        DOCKER_REPO   = 'chahir70/library-app'
        K8S_NAMESPACE = 'library'
        MVN           = 'mvn -B -ntp -s ci/settings.xml'
        TRIVY_DB_REPOSITORY = 'ghcr.io/aquasecurity/trivy-db:2,public.ecr.aws/aquasecurity/trivy-db:2'
        TRIVY_TIMEOUT = '15m'
    }

    stages {

        stage('Checkout & version') {
            steps {
                checkout scm
                script {
                    env.GIT_SHORT = sh(script: 'git rev-parse --short HEAD', returnStdout: true).trim()
                    // Build sur un tag vX.Y.Z => version release X.Y.Z ; sinon version SNAPSHOT du pom
                    if (env.TAG_NAME) {
                        env.APP_VERSION = env.TAG_NAME.replaceFirst(/^v/, '')
                        sh "${MVN} versions:set -DnewVersion=${env.APP_VERSION} -DgenerateBackupPoms=false"
                    } else {
                        env.APP_VERSION = sh(script: "${MVN} help:evaluate -Dexpression=project.version -q -DforceStdout",
                                             returnStdout: true).trim()
                    }
                    env.IMAGE_TAG = "${env.APP_VERSION}-${env.BUILD_NUMBER}-${env.GIT_SHORT}"
                    currentBuild.displayName = "#${env.BUILD_NUMBER} ${env.IMAGE_TAG}"
                    echo "Version applicative : ${env.APP_VERSION} | Image : ${env.DOCKER_REPO}:${env.IMAGE_TAG}"
                }
            }
        }

        stage('Build') {
            steps {
                sh "${MVN} clean compile"
            }
        }

        stage('Tests unitaires') {
            steps {
                sh "${MVN} test"
            }
            post {
                always {
                    junit testResults: 'target/surefire-reports/*.xml', allowEmptyResults: false
                }
            }
        }

        stage("Tests d'intégration") {
            steps {
                // verify = package + failsafe (*IT.java) sur base H2 isolée + rapport JaCoCo fusionné
                sh "${MVN} verify -DskipUTs=true"
            }
            post {
                always {
                    junit testResults: 'target/failsafe-reports/*.xml', allowEmptyResults: false
                    publishHTML(target: [reportName: 'Couverture JaCoCo', reportDir: 'target/site/jacoco-merged',
                                         reportFiles: 'index.html', keepAll: true, alwaysLinkToLastBuild: true,
                                         allowMissing: true])
                }
            }
        }

        stage('Analyse SonarQube') {
            steps {
                withSonarQubeEnv('sonarqube') {
                    sh "${MVN} org.sonarsource.scanner.maven:sonar-maven-plugin:4.0.0.4121:sonar " +
                       "-Dsonar.projectVersion=${env.APP_VERSION}"
                }
            }
        }

        stage('Quality Gate') {
            steps {
                // Bloquant : le pipeline s'arrête si le Quality Gate est rouge
                timeout(time: 10, unit: 'MINUTES') {
                    waitForQualityGate abortPipeline: true
                }
            }
        }

        stage('Mise à jour base NVD') {
            steps {
                withCredentials([string(credentialsId: 'nvd-api-key', variable: 'NVD_API_KEY')]) {
                    // Panne de l'API NVD = incident d'infrastructure : étape jaune, on garde la base locale
                    catchError(buildResult: 'SUCCESS', stageResult: 'UNSTABLE') {
                        retry(2) {
                            sh "${MVN} org.owasp:dependency-check-maven:update-only -DnvdApiKey=\$NVD_API_KEY"
                        }
                    }
                }
            }
        }

        stage('Scan dépendances (OWASP)') {
            steps {
                // Bloquant si une dépendance a un CVSS >= 7 (HIGH/CRITICAL), hors exceptions approuvées
                sh "${MVN} org.owasp:dependency-check-maven:check -DautoUpdate=false"
            }
            post {
                always {
                    dependencyCheckPublisher pattern: 'target/dependency-check-report.xml'
                    archiveArtifacts artifacts: 'target/dependency-check-report.*', allowEmptyArchive: true
                }
            }
        }

        stage('Publication Nexus') {
            when { anyOf { branch 'main'; branch 'develop'; buildingTag() } }
            steps {
                withCredentials([usernamePassword(credentialsId: 'nexus-credentials',
                                                  usernameVariable: 'NEXUS_USER', passwordVariable: 'NEXUS_PASS')]) {
                    // SNAPSHOT -> maven-snapshots ; version release (tag) -> maven-releases
                    sh "${MVN} deploy -DskipUTs=true -DskipITs=true -Dnexus.url=${NEXUS_URL}"
                }
            }
        }

        stage('Build image Docker') {
            steps {
                sh """
                    docker build \
                      --build-arg JAR_FILE=target/${APP_NAME}.jar \
                      --build-arg VERSION=${APP_VERSION} \
                      --build-arg REVISION=${GIT_SHORT} \
                      -t ${DOCKER_REPO}:${IMAGE_TAG} .
                """
            }
        }

        stage('Scan image (Trivy)') {
            steps {
                // 1) rapport complet archivé ; 2) contrôle bloquant HIGH/CRITICAL corrigeables
                sh """
                    trivy image --no-progress --pkg-types os --format table --output trivy-report.txt ${DOCKER_REPO}:${IMAGE_TAG}
                    trivy image --no-progress --pkg-types os --format json  --output trivy-report.json ${DOCKER_REPO}:${IMAGE_TAG}
                    trivy image --no-progress --pkg-types os --exit-code 1 --severity HIGH,CRITICAL --ignore-unfixed \
                          --ignorefile .trivyignore ${DOCKER_REPO}:${IMAGE_TAG}
                """
            }
            post {
                always {
                    archiveArtifacts artifacts: 'trivy-report.*', allowEmptyArchive: true
                }
            }
        }

        stage('Push registre') {
            when { anyOf { branch 'main'; branch 'develop'; buildingTag() } }
            steps {
                withCredentials([usernamePassword(credentialsId: 'dockerhub-credentials',
                                                  usernameVariable: 'REG_USER', passwordVariable: 'REG_PASS')]) {
                    sh '''
                        echo "$REG_PASS" | docker login -u "$REG_USER" --password-stdin
                        for i in 1 2 3; do docker push ${DOCKER_REPO}:${IMAGE_TAG} && break; [ "$i" = 3 ] && exit 1; echo "Push echoue, nouvel essai $i/3"; sleep 20; done
                        docker logout
                    '''
                }
            }
        }

        stage('Déploiement Kubernetes') {
            // Déploiement de démonstration uniquement depuis main ou un tag validé
            when { anyOf { branch 'main'; buildingTag() } }
            steps {
                withCredentials([
                    file(credentialsId: 'kubeconfig', variable: 'KUBECONFIG'),
                    usernamePassword(credentialsId: 'mysql-credentials', usernameVariable: 'DB_USER', passwordVariable: 'DB_PASS'),
                    string(credentialsId: 'mysql-root-password', variable: 'DB_ROOT_PASS'),
                    usernamePassword(credentialsId: 'grafana-admin', usernameVariable: 'GF_USER', passwordVariable: 'GF_PASS')
                ]) {
                    sh '''
                        set +x   # ne jamais afficher les secrets dans les logs
                        kubectl apply -f k8s/app/namespace.yaml -f k8s/monitoring/namespace.yaml

                        kubectl -n ${K8S_NAMESPACE} create secret generic library-db-secret \
                          --from-literal=username="$DB_USER" --from-literal=password="$DB_PASS" \
                          --from-literal=root-password="$DB_ROOT_PASS" \
                          --dry-run=client -o yaml | kubectl apply -f -
                        kubectl -n monitoring create secret generic grafana-admin \
                          --from-literal=admin-user="$GF_USER" --from-literal=admin-password="$GF_PASS" \
                          --dry-run=client -o yaml | kubectl apply -f -
                        set -x

                        kubectl apply -f k8s/app/configmap.yaml -f k8s/app/mysql.yaml
                        kubectl -n ${K8S_NAMESPACE} rollout status deployment/mysql --timeout=180s

                        sed "s|IMAGE_PLACEHOLDER|${DOCKER_REPO}:${IMAGE_TAG}|" k8s/app/app.yaml | kubectl apply -f -
                        kubectl -n ${K8S_NAMESPACE} annotate deployment/library-app \
                          kubernetes.io/change-cause="build ${BUILD_NUMBER} image ${IMAGE_TAG}" --overwrite

                        kubectl apply -f k8s/monitoring/
                    '''
                    script {
                        try {
                            sh "kubectl -n ${K8S_NAMESPACE} rollout status deployment/library-app --timeout=240s"
                        } catch (err) {
                            echo 'Déploiement en échec : retour automatique à la révision précédente'
                            sh "kubectl -n ${K8S_NAMESPACE} rollout undo deployment/library-app"
                            throw err
                        }
                    }
                }
            }
        }

        stage('Smoke tests') {
            when { anyOf { branch 'main'; buildingTag() } }
            steps {
                withCredentials([file(credentialsId: 'kubeconfig', variable: 'KUBECONFIG')]) {
                    script {
                        def nodeIp = sh(script: "kubectl get nodes -o jsonpath='{.items[0].status.addresses[?(@.type==\"InternalIP\")].address}'",
                                        returnStdout: true).trim()
                        try {
                            sh "bash scripts/smoke-test.sh http://${nodeIp}:30080 | tee smoke-report.txt"
                        } catch (err) {
                            echo 'Smoke tests KO : rollback vers l\'image précédente'
                            sh "kubectl -n ${K8S_NAMESPACE} rollout undo deployment/library-app"
                            throw err
                        }
                    }
                }
            }
            post {
                always {
                    archiveArtifacts artifacts: 'smoke-report.txt', allowEmptyArchive: true
                }
            }
        }
    }

    post {
        always {
            archiveArtifacts artifacts: 'target/*.jar', allowEmptyArchive: true, fingerprint: true
            sh "docker image rm ${DOCKER_REPO}:${IMAGE_TAG} || true"
        }
        success {
            echo "OK : ${APP_NAME} ${IMAGE_TAG} validé."
        }
        failure {
            echo 'ÉCHEC : voir le stage en rouge. Aucune étape aval n\'a été exécutée.'
        }
    }
}
