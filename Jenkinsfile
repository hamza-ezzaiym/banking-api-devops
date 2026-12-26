// Agent requis : Docker, JDK 21, Maven, Ansible.
// Credentials : « registry » (utilisateur/mot de passe), « banking-vault » (fichier de variables Ansible),
// « banking-ssh » (clé SSH). L'inventaire est fourni par le fichier secret « banking-inventory ».
pipeline {
    agent any
    options {
        timeout(time: 30, unit: 'MINUTES')
        disableConcurrentBuilds()
    }
    parameters {
        string(name: 'REGISTRY', defaultValue: 'ghcr.io/hamza-ezzaiym', description: 'Registre Docker')
        booleanParam(name: 'DEPLOY', defaultValue: false, description: 'Déployer avec Ansible')
    }
    environment {
        IMAGE = "${params.REGISTRY}/banking-api-devops:${env.GIT_COMMIT}"
    }
    stages {
        stage('Tests') {
            steps { sh 'mvn -B verify' }
            post { always { junit 'target/failsafe-reports/*.xml' } }
        }
        stage('Image') {
            steps { sh 'docker build -t "$IMAGE" .' }
        }
        stage('Scan Trivy') {
            steps {
                sh '''docker run --rm -v /var/run/docker.sock:/var/run/docker.sock \
                      ghcr.io/aquasecurity/trivy:latest image \
                      --exit-code 1 --severity CRITICAL --ignore-unfixed "$IMAGE"'''
            }
        }
        stage('Publication') {
            when { branch 'main' }
            steps {
                withCredentials([usernamePassword(credentialsId: 'registry', usernameVariable: 'U', passwordVariable: 'P')]) {
                    sh 'echo "$P" | docker login "${REGISTRY%%/*}" -u "$U" --password-stdin && docker push "$IMAGE"'
                }
            }
        }
        stage('Déploiement') {
            when { allOf { branch 'main'; expression { params.DEPLOY } } }
            steps {
                withCredentials([
                    file(credentialsId: 'banking-vault', variable: 'VAULT'),
                    file(credentialsId: 'banking-inventory', variable: 'INVENTORY'),
                    sshUserPrivateKey(credentialsId: 'banking-ssh', keyFileVariable: 'KEY')
                ]) {
                    sh '''cd ansible && ansible-playbook -i "$INVENTORY" --private-key "$KEY" \
                          -e @"$VAULT" -e banking_image="$IMAGE" site.yml'''
                }
            }
        }
    }
}
