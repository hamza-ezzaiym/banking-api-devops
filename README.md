# API bancaire : du code au déploiement

API de comptes et de virements en Java 21 / Spring Boot 4, avec toute la chaîne DevOps autour :
tests sur une vraie base, image Docker, CI/CD, Kubernetes, Ansible et supervision.

```mermaid
flowchart LR
  A[git push] --> B[Tests<br/>Testcontainers + MySQL]
  B --> C[Image Docker]
  C --> D[Scan Trivy]
  D --> E[Déploiement test<br/>cluster kind]
  E --> F[Test de bout en bout]
  F --> G[(Registre GHCR)]
  G --> H[Serveur<br/>Ansible]
  G --> I[Kubernetes<br/>Kustomize]
```

## Démarrage

```bash
cp .env.example .env    # puis choisir ses mots de passe
docker compose up -d --build --wait
set -a && source .env && set +a
./smoke-test.sh
```

API : http://localhost:8080 · Prometheus : http://localhost:9090 · Grafana : http://localhost:3000

![Grafana](docs/grafana.png)

## API

Authentification HTTP Basic. Erreurs au format `application/problem+json`.

| Méthode | Route | Rôle |
|---|---|---|
| POST | `/api/v1/accounts` | Ouvrir un compte |
| GET | `/api/v1/accounts/{id}` | Consulter un solde |
| GET | `/api/v1/accounts/{id}/transfers` | Historique paginé |
| POST | `/api/v1/transfers` | Virement (en-tête `Idempotency-Key` obligatoire) |

## Garanties sur l'argent

- **Pas de solde faux en cas de virements simultanés** : les deux comptes sont verrouillés
  (`SELECT ... FOR UPDATE`), toujours dans le même ordre pour éviter les interblocages.
- **Pas de double virement** : une requête renvoyée avec la même `Idempotency-Key` rend le premier résultat.
- **Dernier rempart en base** : contraintes `CHECK` (solde jamais négatif) et `UNIQUE` sur la clé.

Les deux premiers points sont testés avec des requêtes parallèles sur un vrai MySQL :

```bash
mvn verify    # Docker doit être démarré
```

## Déploiement

**Kubernetes en local**, avec [kind](https://kind.sigs.k8s.io) :

```bash
kind create cluster
docker build -t banking-api:local . && kind load docker-image banking-api:local
kubectl apply -k k8s/local
```

Le HPA a besoin de `metrics-server`, absent de kind par défaut.

**Serveur Ubuntu**, avec Ansible :

```bash
cd ansible
cp inventory.example.ini inventory.ini
cp vault.example.yml vault.yml    # remplir, puis : ansible-vault encrypt vault.yml
ansible-playbook -i inventory.ini site.yml --ask-vault-pass -e @vault.yml -e banking_image=<image>
```

## Organisation

| Chemin | Contenu |
|---|---|
| `src/` | Application, migrations Flyway, tests |
| `.github/workflows/ci.yml` | Pipeline GitHub Actions |
| `Jenkinsfile` | Pipeline équivalent pour Jenkins |
| `k8s/base` | Deployment, HPA, PodDisruptionBudget, NetworkPolicy |
| `k8s/local` | Environnement jetable avec MySQL |
| `ansible/` | Installation de Docker et déploiement sur un serveur |
| `monitoring/` | Prometheus, règles d'alerte testées, dashboard Grafana |

## Limites

Projet de démonstration : un seul utilisateur technique, une seule devise, pas de TLS intégré.
En production : OAuth2/OIDC, MySQL managé avec sauvegardes et un gestionnaire de secrets.
