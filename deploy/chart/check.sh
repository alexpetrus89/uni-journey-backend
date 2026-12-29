#!/usr/bin/env bash
# Installs the charts of the backend and of the frontend in the local cluster (../cluster) and checks that
# the application answers a browser: Gateway -> nginx -> frontend and backend -> database.
#
#   BACKEND_IMAGE=... EDGE_IMAGE=... FRONTEND_IMAGE=... deploy/chart/check.sh <folder of uni-journey-frontend>
#
# The images are local ones, already imported in the cluster. Everything lives in two namespaces of its own,
# removed at the end (KEEP=1 leaves them). CI: chart.yml.
set -euo pipefail
frontend=$(cd "${1:?folder of uni-journey-frontend}" && pwd)
cd "$(dirname "$0")"

context=k3d-unijourney
app=chart-check
data=chart-check-data
host=unijourney.localhost
work=$(mktemp -d)
k() { kubectl --context "$context" "$@"; }
cleanup() {
    [ -n "${KEEP:-}" ] || k delete namespace "$app" "$data" --ignore-not-found --wait=false > /dev/null
    rm -rf "$work"
}
trap cleanup EXIT
fail() {
    echo "FAILED: $1"
    k -n "$app" get pods,gateway,httproute
    k -n "$app" get events --field-selector type=Warning | tail -15
    k -n "$app" logs deployment/backend --tail=40 || true
    k -n "$app" logs deployment/edge --tail=20 || true
    exit 1
}

restarts() {
    k -n "$app" get pods -l "app.kubernetes.io/name=$1" -o jsonpath='{.items[0].status.containerStatuses[0].restartCount}' | grep . || echo 0
}

k create namespace "$data" > /dev/null
k -n "$data" apply -f ci/dependencies.yaml > /dev/null
k create namespace "$app" > /dev/null
# Kubernetes itself refuses here a pod that is root, may gain privileges or shares something with the node
k label namespace "$app" pod-security.kubernetes.io/enforce=restricted > /dev/null

# One-day certificates: a CA, the two servers, the backend's identity towards Kafka
openssl req -x509 -newkey ec -pkeyopt ec_paramgen_curve:P-256 -noenc -days 1 -subj "/CN=chart check CA" \
    -addext "basicConstraints=critical,CA:TRUE,pathlen:0" -addext "keyUsage=critical,keyCertSign" \
    -keyout "$work/ca.key" -out "$work/ca.crt" 2> /dev/null
certificate() { # secret, usage, names
    openssl req -new -newkey ec -pkeyopt ec_paramgen_curve:P-256 -noenc -subj "/CN=$1" \
        -keyout "$work/tls.key" -out "$work/tls.csr" 2> /dev/null
    openssl x509 -req -in "$work/tls.csr" -CA "$work/ca.crt" -CAkey "$work/ca.key" -days 1 -sha256 \
        -extfile <(printf 'subjectAltName=%s\nextendedKeyUsage=%s\n' "$3" "$2") -out "$work/tls.crt" 2> /dev/null
    k -n "$app" create secret generic "$1" --type=kubernetes.io/tls \
        --from-file=tls.crt="$work/tls.crt" --from-file=tls.key="$work/tls.key" --from-file=ca.crt="$work/ca.crt" > /dev/null
}
certificate edge-tls serverAuth "DNS:edge,DNS:$host"
certificate backend-tls serverAuth "DNS:backend"
certificate backend-kafka-tls clientAuth "DNS:backend"
k -n "$app" create configmap internal-ca --from-file=ca.crt="$work/ca.crt" > /dev/null
k -n "$app" create secret generic backend-env \
    --from-literal=SPRING_DATASOURCE_USERNAME=postgres --from-literal=SPRING_DATASOURCE_PASSWORD=throwaway \
    --from-literal=MFA_ENCRYPTION_KEY="$(openssl rand -base64 32)" \
    --from-literal=EMAIL_USERNAME=check@unijourney.test --from-literal=MAIL_USERNAME=check --from-literal=MAIL_PASSWORD=check \
    --from-literal=GOOGLE_CLIENT_ID=check --from-literal=GOOGLE_CLIENT_SECRET=check \
    --from-literal=GITHUB_CLIENT_ID=check --from-literal=GITHUB_CLIENT_SECRET=check > /dev/null

k -n "$data" wait deployment --all --for=condition=Available --timeout=180s > /dev/null || fail "the throwaway services do not start"

helm --kube-context "$context" -n "$app" upgrade --install frontend "$frontend/deploy/chart" \
    --set image="${FRONTEND_IMAGE:?}" --set imagePullPolicy=Never > /dev/null || fail "the frontend's chart"
helm --kube-context "$context" -n "$app" upgrade --install backend . -f ci/values.yaml \
    --set backend.image="${BACKEND_IMAGE:?}" --set edge.image="${EDGE_IMAGE:?}" > /dev/null || fail "the backend's chart"
for deployment in frontend edge backend; do
    for attempt in $(seq 48); do
        if k -n "$app" rollout status "deployment/$deployment" --timeout=5s > /dev/null 2>&1; then break; fi
        [ "$attempt" -lt 48 ] || fail "$deployment is not ready after 4 minutes"
        # a pod that keeps falling will not get better: say so at once
        [ "$(restarts "$deployment")" -lt 2 ] || fail "$deployment keeps falling"
    done
done
echo "OK: installed, no pod is root"

browse() { curl -sS --noproxy '*' --cacert "$work/ca.crt" --resolve "$host:80:127.0.0.1" --resolve "$host:443:127.0.0.1" \
    -b "$work/cookies" -c "$work/cookies" "$@"; }
status() { browse -o /dev/null -w '%{http_code}' "$@" || true; }
# the Gateway learns a new route within seconds
for _ in $(seq 30); do [ "$(status "https://$host/")" = 200 ] && break; sleep 1; done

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
browse "https://$host/api/v1/auth/me" | grep -q "dave.gahan@unijourney.test" || fail "the session is not recognised"
echo "OK: sign-in, session, database"

# nginx's limits count addresses: it must see past Traefik
traefik=$(k -n kube-system get pod -l app.kubernetes.io/name=traefik -o jsonpath='{.items[0].status.podIP}')
log=$(k -n "$app" logs deployment/edge)
grep -q '"POST /api/v1/auth/login ' <<< "$log" || fail "nginx did not log the sign-in"
if grep -q "^$traefik " <<< "$log"; then fail "nginx takes Traefik for the client"; fi

for deployment in frontend edge backend; do
    if k -n "$app" exec "deployment/$deployment" -- touch /etc/probe 2> /dev/null; then fail "$deployment can write on its disk"; fi
    [ "$(restarts "$deployment")" = 0 ] || fail "$deployment was restarted"
done
echo "OK: client's address, read-only disks, no restarts"
