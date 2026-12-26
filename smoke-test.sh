#!/usr/bin/env bash
# Vérifie une API déployée : ouvre deux comptes, fait un virement, contrôle le solde.
# Usage : API_USER=... API_PASSWORD=... ./smoke-test.sh http://localhost:8080
set -euo pipefail
url="${1:-http://localhost:8080}/api/v1"

call() {
  curl -fsS --retry 10 --retry-connrefused --retry-delay 2 \
    -u "$API_USER:$API_PASSWORD" -H 'Content-Type: application/json' "$@"
}

a=$(call "$url/accounts" -d '{"owner":"Alice","initialBalance":100}' | jq -r .id)
b=$(call "$url/accounts" -d '{"owner":"Bob","initialBalance":0}' | jq -r .id)
call "$url/transfers" -H "Idempotency-Key: smoke-$a" \
  -d "{\"sourceId\":\"$a\",\"targetId\":\"$b\",\"amount\":25}" > /dev/null

call "$url/accounts/$b" | jq -e '.balance == 25' > /dev/null
echo "OK : virement effectué, solde vérifié"
