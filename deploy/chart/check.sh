#!/usr/bin/env bash
# Installs a whole environment in the local cluster (../cluster), as it will be in staging: cert-manager, Vault
# (../platform), the databases (../data), the charts of the backend and of the frontend. Then checks that
#   - the application answers a browser: Gateway -> nginx -> frontend and backend -> database;
#   - no password is in the cluster outside Vault;
#   - a renewed certificate comes into use by itself;
#   - RESTART=1: data and sessions outlive a restart of the whole cluster, and one key is enough to come back.
#
#   BACKEND_IMAGE=... EDGE_IMAGE=... FRONTEND_IMAGE=... deploy/chart/check.sh <folder of uni-journey-frontend>
#
# The images are local ones, already imported in the cluster. Everything lives in two namespaces of its own,
# removed at the end (KEEP=1 leaves them); cert-manager stays. Needs kubectl, helm, pwsh. CI: chart.yml.
set -euo pipefail
frontend=$(cd "${1:?folder of uni-journey-frontend}" && pwd)
cd "$(dirname "$0")"

context=k3d-unijourney
app=chart-check
platform=chart-check-platform
host=unijourney.localhost
work=$(mktemp -d)
k() { kubectl --context "$context" "$@"; }
h() { helm --kube-context "$context" "$@"; }
cleanup() {
    if [ -z "${KEEP:-}" ]; then
        k delete namespace "$app" "$platform" --ignore-not-found --wait=false > /dev/null
        k delete clusterrolebinding "$platform-vault-token-review" --ignore-not-found > /dev/null
    fi
    rm -rf "$work"
}
trap cleanup EXIT
fail() {
    echo "FAILED: $1"
    k get pods -A
    k -n "$app" get gateway,httproute,certificate
    k -n "$app" get events --field-selector type=Warning | tail -15
    for pod in $(k -n "$app" get pods -o jsonpath='{range .items[?(@.status.phase!="Succeeded")]}{.metadata.name}{"\n"}{end}'); do
        echo "--- $pod"
        k -n "$app" logs "$pod" --all-containers --tail=25 2> /dev/null || true
    done
    exit 1
}
eventually() { # seconds, command
    local deadline=$((SECONDS + $1)); shift
    until "$@"; do [ "$SECONDS" -lt "$deadline" ] || return 1; sleep 2; done
}

echo "== cert-manager"
version=v1.22.0
sha256=31988d40b809e2a07393c3fbcb954601bc262fb50e2c6bfb394f8acf57a348fd
if ! k get namespace cert-manager > /dev/null 2>&1; then
    curl -fsSL --retry 3 -o "$work/cert-manager.yaml" \
        "https://github.com/cert-manager/cert-manager/releases/download/$version/cert-manager.yaml"
    echo "$sha256  $work/cert-manager.yaml" | sha256sum --check --quiet || fail "cert-manager is not the file its authors published"
    k apply -f "$work/cert-manager.yaml" > /dev/null
fi
k -n cert-manager wait deployment --all --for=condition=Available --timeout=180s > /dev/null || fail "cert-manager does not start"

echo "== Vault, databases, application"
for namespace in "$platform" "$app"; do
    k create namespace "$namespace" > /dev/null
    # Kubernetes itself refuses here a pod that is root, may gain privileges or shares something with the node
    k label namespace "$namespace" pod-security.kubernetes.io/enforce=restricted > /dev/null
done
# the webhook that checks cert-manager's objects takes a moment to be reachable
eventually 60 h -n "$platform" upgrade --install platform ../platform > "$work/helm.log" 2>&1 || { cat "$work/helm.log"; fail "the platform's chart"; }
h -n "$app" upgrade --install data ../data --set "vault.address=https://vault.$platform:8200" > /dev/null || fail "the data chart"
h -n "$app" upgrade --install frontend "$frontend/deploy/chart" \
    --set image="${FRONTEND_IMAGE:?}" --set imagePullPolicy=Never > /dev/null || fail "the frontend's chart"
h -n "$app" upgrade --install backend . -f ci/values.yaml \
    --set backend.image="${BACKEND_IMAGE:?}" --set edge.image="${EDGE_IMAGE:?}" > /dev/null || fail "the backend's chart"

vault() { pwsh -NoProfile -File ../platform/vault.ps1 "$@" -Context "$context" -Namespace "$platform"; }
eventually 120 vault status > /dev/null 2>&1 || fail "Vault does not start"
vault init > "$work/init.log" || { grep -v -e "Unseal key" -e "Root token" "$work/init.log"; fail "vault.ps1 init"; }
VAULT_UNSEAL_KEY=$(sed -n 's/^Unseal key: //p' "$work/init.log")
VAULT_TOKEN=$(sed -n 's/^Root token: //p' "$work/init.log")
export VAULT_UNSEAL_KEY VAULT_TOKEN
vault environment "$app" || fail "vault.ps1 environment"

ready() { # everything of the environment, at the state its charts ask for
    k -n "$app" get statefulset,deployment -o json | jq -e '[.items[]
        | (.status.observedGeneration == .metadata.generation) and (.status.readyReplicas == .spec.replicas) and (.status.updatedReplicas == .spec.replicas)
          and ((.status.replicas // 0) == .spec.replicas)] | all' > /dev/null
}
eventually 300 ready || fail "not everything is ready after 5 minutes"
k -n "$app" wait job --all --for=condition=Complete --timeout=60s > /dev/null || fail "Kafka's rules were not written"
echo "OK: installed, no pod is root"

browse() { curl -sS --noproxy '*' --cacert "$work/ca.crt" --resolve "$host:80:127.0.0.1" --resolve "$host:443:127.0.0.1" \
    -b "$work/cookies" -c "$work/cookies" "$@"; }
status() { browse -o /dev/null -w '%{http_code}' "$@" 2> /dev/null || true; }
page_answers() { [ "$(status "https://$host/")" = 200 ]; }
k -n "$app" get secret edge-tls -o jsonpath='{.data.ca\.crt}' | base64 -d > "$work/ca.crt"
# the Gateway learns a new route within seconds
eventually 30 page_answers || fail "the page answers $(status "https://$host/")"

page=$(browse -D "$work/headers" "https://$host/") || fail "the page does not load"
grep -q "<app-root" <<< "$page" || fail "the page is not the application"
grep -qi "^content-security-policy: " "$work/headers" || fail "the page has no security headers: it did not pass through nginx"
[ "$(status "http://$host/")" = 301 ] || fail "HTTP does not lead to HTTPS"
[ "$(status "http://$host/api/v1/csrf")" = 403 ] || fail "the API answers over HTTP"
echo "OK: page, headers, HTTPS"

[ "$(status "https://$host/api/v1/csrf")" = 200 ] || fail "the backend does not answer"
token=$(awk '$6 == "__Host-XSRF-TOKEN" { print $7 }' "$work/cookies")
# an account of the dev seed (db/seed): it exists only where the seed is loaded
answer=$(status "https://$host/api/v1/auth/login" -H "X-XSRF-TOKEN: $token" -H "Content-Type: application/json" \
    -d '{"username":"dave.gahan@unijourney.test","password":"UniJourney2026!"}')
[ "$answer" = 200 ] || fail "sign-in answers $answer"
signed_in() { browse "https://$host/api/v1/auth/me" 2> /dev/null | grep -q "dave.gahan@unijourney.test"; }
signed_in || fail "the session is not recognised"
echo "OK: sign-in, session, database"

# nginx's limits count addresses: it must see past Traefik
traefik=$(k -n kube-system get pod -l app.kubernetes.io/name=traefik -o jsonpath='{.items[0].status.podIP}')
log=$(k -n "$app" logs deployment/edge)
grep -q '"POST /api/v1/auth/login ' <<< "$log" || fail "nginx did not log the sign-in"
if grep -q "^$traefik " <<< "$log"; then fail "nginx takes Traefik for the client"; fi
for workload in deployment/frontend deployment/edge deployment/backend statefulset/postgres statefulset/redis statefulset/kafka statefulset/rabbitmq; do
    if k -n "$app" exec "$workload" -- touch /etc/probe 2> /dev/null; then fail "$workload can write on its disk"; fi
done
echo "OK: client's address, read-only disks"

# the relay is signed in to RabbitMQ, Kafka knows the backend by its certificate
k -n "$app" exec rabbitmq-0 -- rabbitmqctl -q list_stomp_connections protocol user ssl 2> /dev/null | grep -qE 'STOMP.*uni-journey-backend.*true' \
    || fail "the backend is not connected to RabbitMQ over TLS"
groups=$(k -n "$app" exec kafka-0 -c kafka -- /opt/kafka/bin/kafka-consumer-groups.sh --bootstrap-server kafka:9092 \
    --command-config /etc/kafka/client-ssl.properties --list 2> /dev/null)
grep -q "^unijourney-domain-events-consumer$" <<< "$groups" || fail "the backend does not read from Kafka"
database() { k -n "$app" exec postgres-0 -c postgres -- psql -U postgres -d uni_journey -Atc "$1"; }
[ "$(database "select count(*) from pg_stat_activity where usename like 'v-%'")" -gt 0 ] || fail "the backend does not use a short-lived user"
echo "OK: RabbitMQ, Kafka, a database user made by Vault"

# Secrets of Kubernetes hold certificates only (and Helm's notes). No password in a pod's description either
others=$(k -n "$app" get secret -o jsonpath='{range .items[*]}{.type}{"\n"}{end}' | grep -v -e '^kubernetes.io/tls$' -e '^helm.sh/release.v1$' || true)
[ -z "$others" ] || fail "a Secret holds something other than a certificate: $others"
k -n "$app" get all,configmap,secret -o json > "$work/everything.json"
k -n "$app" get secret -l owner=helm -o json | jq -r '.items[].data.release' | base64 -d | base64 -d | gunzip >> "$work/everything.json" 2> /dev/null || true
for secret in postgres/password redis/users.acl; do
    value=$(k -n "$app" exec "${secret%/*}-0" -c "${secret%/*}" -- sh -c "cat /secrets/${secret#*/} 2> /dev/null || cat /run/secrets/postgres/${secret#*/}" | grep -oE '[A-Za-z0-9_-]{43}' | head -1)
    [ -n "$value" ] || fail "the password of ${secret%/*} is not where it should be"
    if grep -qF "$value" "$work/everything.json"; then fail "the password of ${secret%/*} is in the cluster outside Vault"; fi
done
echo "OK: passwords are in Vault only"

echo "== certificates renewed"
edge_serial() { echo | openssl s_client -connect 127.0.0.1:443 -servername "$host" 2> /dev/null | openssl x509 -noout -serial; }
in_secret() { k -n "$1" get secret "$2" -o jsonpath='{.data.tls\.crt}' | base64 -d | openssl x509 -noout -serial; }
# what "cmctl renew" does: tells cert-manager that the time has come
renew() { k -n "$1" patch certificate "$2" --subresource=status --type=merge -p '{"status":{"conditions":[
    {"type":"Ready","status":"True","reason":"Ready","lastTransitionTime":"2026-01-01T00:00:00Z"},
    {"type":"Issuing","status":"True","reason":"ManuallyTriggered","message":"check.sh","lastTransitionTime":"2026-01-01T00:00:00Z"}]}}' > /dev/null; }
renewed() { [ "$(in_secret "$1" "$2")" != "$3" ]; }
vault_before=$(k -n "$platform" get pod vault-0 -o jsonpath='{.status.containerStatuses[*].restartCount}')
declare -A before
for name in postgres redis kafka rabbitmq edge-tls backend-tls; do
    before[$name]=$(in_secret "$app" "${name%-tls}-tls")
    renew "$app" "$name"
done
before[vault]=$(in_secret "$platform" vault-tls)
renew "$platform" vault
for name in "${!before[@]}"; do
    namespace=$app; [ "$name" != vault ] || namespace=$platform
    eventually 60 renewed "$namespace" "${name%-tls}-tls" "${before[$name]}" || fail "cert-manager did not renew $name"
done
# in use, not only written: asked to the service itself
in_use() { [ "$(k -n "$app" exec rabbitmq-0 -c rabbitmq -- sh -c "echo | openssl s_client $3 -connect $1 -servername ${1%%[.:]*} 2> /dev/null | openssl x509 -noout -serial" 2> /dev/null)" = "$(in_secret "$2" "${1%%[.:]*}-tls")" ]; }
at_the_gateway() { [ "$(edge_serial)" = "$(in_secret "$app" edge-tls)" ]; }
eventually 180 in_use postgres:5432 "$app" "-starttls postgres" || fail "PostgreSQL still shows the old certificate"
for service in redis:6379 kafka:9092 rabbitmq:61614 backend:8081 edge:443; do
    eventually 180 in_use "$service" "$app" "" || fail "$service still shows the old certificate"
done
eventually 180 in_use "vault.$platform:8200" "$platform" "" || fail "Vault still shows the old certificate"
eventually 60 at_the_gateway || fail "the Gateway still shows the old certificate"
[ "$(k -n "$platform" get pod vault-0 -o jsonpath='{.status.containerStatuses[*].restartCount}')" = "$vault_before" ] || fail "Vault was restarted: it would be sealed"
eventually 240 ready || fail "not everything came back after the renewal"
eventually 60 signed_in || fail "the session did not outlive the renewal"
echo "OK: seven certificates renewed and in use, Vault never closed, the user still signed in"

[ -n "${RESTART:-}" ] || exit 0
echo "== restart of the whole cluster"
records=$(database "select count(*) from audit.audit_event")
[ "$records" -gt 0 ] || fail "the sign-in left no trace in the database"
# as a person does in the evening and in the morning
pwsh -NoProfile -File ../cluster/cluster.ps1 stop > /dev/null 2>&1 || fail "cluster.ps1 stop"
pwsh -NoProfile -File ../cluster/cluster.ps1 up > /dev/null || fail "cluster.ps1 up"
vault_sealed() { vault status 2> /dev/null | grep -q "sealed: True"; }
eventually 180 vault_sealed || fail "Vault should be there, and sealed"
[ "$(k -n "$app" get pod postgres-0 -o jsonpath='{.status.containerStatuses[0].ready}')" = false ] || fail "PostgreSQL started without Vault"
vault unseal || fail "vault.ps1 unseal"
eventually 300 ready || fail "not everything came back after the restart"
eventually 60 signed_in || fail "the session did not outlive the restart"
[ "$(database "select count(*) from audit.audit_event")" -ge "$records" ] || fail "the database lost data"
echo "OK: one key, and everything came back by itself with its data"
