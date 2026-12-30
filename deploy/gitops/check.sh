#!/usr/bin/env bash
# Staging as it will be on the PC, with a Git server of its own instead of GitHub. Checks that
#   - gitops.ps1 up and Vault's first start are enough to get the whole application;
#   - a commit on the branch "staging" arrives without a command, and nobody using the page notices;
#   - a version that does not start leaves the old one at work, and the next commit repairs it;
#   - a change made by hand is put back;
#   - an environment takes only images signed by our workflow, or listed (tried on those really published);
#   - what staging runs reaches production with a pull request and goes back with another, timed, and nobody notices;
#   - metrics, logs and traces of both arrive in one place, each with its name; only a collector can write there and nobody
#     of an environment can read; Grafana has a name and a password of its own;
#   - the two environments cannot reach each other, and production goes off and on again with its data;
#   - the authority that browsers are asked to trust is good for our names only.
#
#   BACKEND_IMAGE=... EDGE_IMAGE=... FRONTEND_IMAGE=... deploy/gitops/check.sh <folder of uni-journey-frontend>
#
# The images are local ones, already imported in the cluster. It uses the real names (staging, platform), so it refuses
# a cluster that has them. At the end it removes everything (KEEP=1 leaves it). CI: chart.yml.
set -euo pipefail
frontend=$(cd "${1:?folder of uni-journey-frontend}" && pwd)
cd "$(dirname "$0")/../.."
backend=$PWD

context=k3d-unijourney
host=staging.unijourney.localhost
port=9418
work=$(mktemp -d)
k() { kubectl --context "$context" "$@"; }
cleanup() {
    [ -z "${server:-}" ] || kill "$server" 2> /dev/null || true
    if [ -z "${KEEP:-}" ] && [ -n "${mine:-}" ]; then
        # Flux first, or it would put back what the next lines remove. Its objects wait for it before they go: with
        # Flux away nobody would answer. Whole names: k3s has a kind "helmcharts" too
        k -n flux-system delete deployment --all > /dev/null || true
        for kind in {gitrepositories,helmcharts,ocirepositories}.source.toolkit.fluxcd.io kustomizations.kustomize.toolkit.fluxcd.io helmreleases.helm.toolkit.fluxcd.io; do
            k get "$kind" -A -o jsonpath='{range .items[*]}{.metadata.namespace} {.metadata.name}{"\n"}{end}' 2> /dev/null |
                while read -r namespace name; do
                    k -n "$namespace" patch "$kind" "$name" --type=merge -p '{"metadata":{"finalizers":null}}' > /dev/null
                done || true
        done
        k delete namespace flux-system --ignore-not-found --wait=false > /dev/null || true
        # the guard's own rules before the guard, or the API server would keep asking a program that is not there
        k delete validatingwebhookconfiguration policy.sigstore.dev validating.clusterimagepolicy.sigstore.dev --ignore-not-found > /dev/null || true
        k delete mutatingwebhookconfiguration policy.sigstore.dev defaulting.clusterimagepolicy.sigstore.dev --ignore-not-found > /dev/null || true
        k delete namespace staging production platform observability signatures signed-check --ignore-not-found --wait=false > /dev/null || true
        k delete clusterrolebinding platform-vault-token-review observability-prometheus --ignore-not-found > /dev/null || true
        k delete clusterrole/observability-prometheus clusterissuer/observability --ignore-not-found > /dev/null || true
        k -n cert-manager delete certificate/observability-ca issuer/observability-self-signed secret/observability-ca --ignore-not-found > /dev/null || true
    fi
    rm -rf "$work"
}
trap cleanup EXIT
fail() {
    echo "FAILED: $1"
    k -n flux-system get gitrepository,kustomization || true
    k get helmrelease -A || true
    k get pods -A
    k -n flux-system logs deployment/helm-controller --tail=15 || true
    k -n staging get events --field-selector type=Warning | tail -15
    exit 1
}
eventually() { # seconds, command
    local deadline=$((SECONDS + $1)); shift
    until "$@"; do [ "$SECONDS" -lt "$deadline" ] || return 1; sleep 2; done
}

for namespace in flux-system staging production platform observability signatures; do
    [ -z "$(k get namespace "$namespace" --ignore-not-found -o name)" ] || { echo "The cluster already has $namespace: not touched."; exit 1; }
done
mine=1

echo "== a Git server with the two repositories"
gateway=$(docker network inspect k3d-unijourney --format '{{(index .IPAM.Config 0).Gateway}}')
# a certificate for this run only, trusted by git (below) and by Flux (the Secret "git-server")
openssl req -x509 -newkey rsa:2048 -nodes -days 1 -subj "/CN=git-server" -addext "subjectAltName=IP:127.0.0.1,IP:$gateway" \
    -keyout "$work/git-server.key" -out "$work/git-server.crt" 2> /dev/null
python3 deploy/gitops/git-server.py "$work/remotes" "$port" "$work/git-server.crt" "$work/git-server.key" &
server=$!
export GIT_CONFIG_GLOBAL="$work/gitconfig"
git config --file "$GIT_CONFIG_GLOBAL" user.name check
git config --file "$GIT_CONFIG_GLOBAL" user.email check@unijourney.test
git config --file "$GIT_CONFIG_GLOBAL" "http.https://127.0.0.1:$port/.sslCAInfo" "$work/git-server.crt"
for repository in uni-journey-backend uni-journey-frontend; do
    git init --quiet --bare "$work/remotes/alexpetrus89/$repository"
    git -C "$work/remotes/alexpetrus89/$repository" config http.receivepack true
    git init --quiet "$work/$repository"
    source=$backend; [ "$repository" = uni-journey-backend ] || source=$frontend
    cp -r "$source/deploy" "$work/$repository/"
done
cluster="$work/uni-journey-backend/deploy/gitops/cluster/cluster.yaml"
sed -i "s|^  url: https://github.com/.*|&\n  secretRef: { name: git-server }|; s|https://github.com/|https://$gateway:$port/|" "$cluster"
cat >> "$cluster" << EOF
---
apiVersion: v1
kind: Secret
metadata: { name: git-server, namespace: flux-system }
data: { ca.crt: $(base64 -w0 < "$work/git-server.crt") }
EOF
# the images of this check are built here and signed by nobody: the environments do without the guard, tried apart below
sed -i '/policy.sigstore.dev\/include/d' "$work"/uni-journey-backend/deploy/gitops/{staging/staging,production/production,observability/observability}.yaml
# what staging.yml does after a merge
publish() { # repository, message, images.yaml
    git -C "$work/$1" add -A
    git -C "$work/$1" commit --quiet --allow-empty -m "$2"
    echo "$3" > "$work/images.yaml"
    (cd "$work/$1" && GH_TOKEN=none GITHUB_SERVER_URL="https://127.0.0.1:$port" GITHUB_REPOSITORY="alexpetrus89/$1" \
        no_proxy=127.0.0.1 deploy/gitops/write-branch.sh staging "$work/images.yaml")
}
publish uni-journey-backend "first" "{ backend: { image: '${BACKEND_IMAGE:?}' }, edge: { image: '${EDGE_IMAGE:?}' } }" || fail "write-branch.sh"
publish uni-journey-frontend "first" "image: '${FRONTEND_IMAGE:?}'" || fail "write-branch.sh"

echo "== Flux, and Vault's first start"
pwsh -NoProfile -File "$work/uni-journey-backend/deploy/gitops/gitops.ps1" up -Context "$context" || fail "gitops.ps1 up"
vault() { pwsh -NoProfile -File deploy/platform/vault.ps1 "$@" -Context "$context"; }
eventually 180 vault status > /dev/null 2>&1 || fail "Flux did not bring Vault"
vault init > "$work/init.log" || { grep -v -e "Unseal key" -e "Root token" "$work/init.log"; fail "vault.ps1 init"; }
VAULT_TOKEN=$(sed -n 's/^Root token: //p' "$work/init.log")
export VAULT_TOKEN
vault environment staging || fail "vault.ps1 environment"
vault grafana > "$work/grafana.log" || { grep -v "^Password" "$work/grafana.log"; fail "vault.ps1 grafana"; }
releases=6
released() { # everything Flux installs is in place and ready
    k get helmrelease -A -o json | jq -e --argjson releases "$releases" '(.items | length) == $releases and ([.items[]
        | (.status.observedGeneration == .metadata.generation) and any(.status.conditions[]?; .type == "Ready" and .status == "True")] | all)' > /dev/null
}
eventually 600 released || fail "not everything is ready after 10 minutes"
state=$(pwsh -NoProfile -File "$work/uni-journey-backend/deploy/gitops/gitops.ps1" status -Context "$context") || fail "gitops.ps1 status"
for word in gitrepository.source kustomization.kustomize backend vault-0; do
    grep -q "$word" <<< "$state" || fail "gitops.ps1 status does not show $word"
done

k -n staging get secret gateway-tls -o jsonpath='{.data.ca\.crt}' | base64 -d > "$work/ca.crt"
browse() { curl -sS --max-time 10 --noproxy '*' --cacert "$work/ca.crt" --resolve "$host:443:127.0.0.1" -b "$work/cookies" -c "$work/cookies" "$@"; }
status() { browse -o /dev/null -w '%{http_code}' "$@" 2> /dev/null || true; }
same_user() { [ "$(status "https://$host/api/v1/auth/me")" = 200 ]; }
page_answers() { [ "$(status "https://$host/")" = 200 ]; }
eventually 30 page_answers || fail "the page answers $(status "https://$host/")"
[ "$(status "https://$host/api/v1/csrf")" = 200 ] || fail "the backend does not answer"
token=$(awk '$6 == "__Host-XSRF-TOKEN" { print $7 }' "$work/cookies")
post() { status "https://$host/api/v1/$1" -H "X-XSRF-TOKEN: $token" -H "Content-Type: application/json" -d "$2"; }
post password/forgot '{"email":"dave.gahan@unijourney.test"}' > /dev/null
mail_arrives() { k get --raw /api/v1/namespaces/staging/services/mailpit:http/proxy/api/v1/messages 2> /dev/null | grep -q "dave.gahan@unijourney.test"; }
eventually 30 mail_arrives || fail "the e-mail did not reach Mailpit"
answer=$(post auth/login '{"username":"dave.gahan@unijourney.test","password":"UniJourney2026!"}')
[ "$answer" = 200 ] || fail "sign-in answers $answer"
echo "OK: installed from Git, page, sign-in, e-mail"

echo "== only signed images"
k create namespace signed-check > /dev/null
k label namespace signed-check policy.sigstore.dev/include=true > /dev/null
# asks, and starts nothing
admitted() { k -n signed-check run try --image="$1" --dry-run=server > "$work/admission" 2>&1; }
refused() { # image, words of the refusal
    if admitted "$1"; then fail "$1 was let in"; fi
    grep -q "$2" "$work/admission" || { cat "$work/admission"; fail "$1 was refused for another reason"; }
}
published() { curl -fsS --retry 3 "https://raw.githubusercontent.com/alexpetrus89/$1/staging/images.yaml" | sed -n 's/^ *image: //p'; }
ours="$(published uni-journey-backend) $(published uni-journey-frontend)"
[ "$(wc -w <<< "$ours")" = 3 ] || fail "three published images expected: $ours"
theirs=$(sed -n 's/^ *image: \([^ "]*@sha256:[0-9a-f]*\).*/\1/p' deploy/{data,platform,observability}/values.yaml | sort -u)
[ -n "$theirs" ] || fail "no image found in the charts"
for image in $ours $theirs; do
    # the first time, the guard is still fetching the authorities it trusts
    eventually 60 admitted "$image" || { cat "$work/admission"; fail "$image should be let in"; }
done
# in our repository, but the signature is on the whole and not on this part: for the guard, an image signed by nobody
backend_image=$(published uni-journey-backend | head -1)
part=$(docker buildx imagetools inspect --raw "$backend_image" | jq -r '.manifests[0].digest')
refused "${backend_image%@*}@$part" "failed policy: ours-backend"
refused "busybox@$part" "no matching policies"
refused "${backend_image%@*}:latest" "must be an image digest"
echo "OK: $(wc -w <<< "$ours $theirs") images let in; unsigned, unknown, without digest: refused"

echo "== a commit arrives by itself"
# the same image under another name is, for Kubernetes, another version
docker exec k3d-unijourney-server-0 ctr -n k8s.io images tag --force "docker.io/library/$FRONTEND_IMAGE" docker.io/library/uj-frontend:next > /dev/null
runs() { [ "$(k -n staging get pods -l app.kubernetes.io/name=frontend --field-selector status.phase=Running -o jsonpath='{.items[*].spec.containers[0].image}')" = "$1" ]; }
( while [ ! -e "$work/stop" ]; do status "https://$host/"; echo; sleep 0.2; done > "$work/answers" ) &
visitor=$!
start=$SECONDS
publish uni-journey-frontend "second" "image: uj-frontend:next"
eventually 240 runs uj-frontend:next || fail "the new version did not arrive"
echo "arrived after $((SECONDS - start)) seconds"
touch "$work/stop"; wait "$visitor"
[ "$(grep -vc '^200$' "$work/answers")" = 0 ] || fail "somebody noticed: $(sort "$work/answers" | uniq -c | tr '\n' ' ')"
echo "OK: $(wc -l < "$work/answers") pages in the meantime, none failed"

echo "== a version that does not start"
publish uni-journey-frontend "broken" "image: uj-frontend:missing"
stuck() { k -n staging get pods -l app.kubernetes.io/name=frontend -o json |
    jq -e 'any(.items[]; .spec.containers[0].image == "uj-frontend:missing" and (.status.containerStatuses[0].state.waiting.reason | test("Pull")))' > /dev/null 2>&1; }
eventually 180 stuck || fail "the broken version should be there, and wait"
page_answers || fail "a version that does not start took the page down"
released && fail "Flux says that all is well"
start=$SECONDS
publish uni-journey-frontend "repaired" "image: uj-frontend:next"
gone() { ! stuck && runs uj-frontend:next && released; }
eventually 480 gone || fail "the next commit did not repair it"
echo "OK: the old version stayed at work, repaired after $((SECONDS - start)) seconds"

echo "== a change made by hand"
k -n staging scale deployment frontend --replicas=0 > /dev/null
# Flux looks every 10 minutes: this asks it to look now
k -n staging annotate helmrelease frontend --overwrite "reconcile.fluxcd.io/requestedAt=$(date +%s)" > /dev/null
restored() { [ "$(k -n staging get deployment frontend -o jsonpath='{.spec.replicas}')" = 1 ] && released && page_answers; }
eventually 120 restored || fail "Flux left the change where it was"
echo "OK: put back"

echo "== production"
# what a person does: the workflow "Promote to production", then the pull request it prepared
as_github() { # repository, script, its arguments
    local repository=$1; shift
    (cd "$work/$repository" && GH_TOKEN=none GITHUB_SERVER_URL="https://127.0.0.1:$port" GITHUB_REPOSITORY="alexpetrus89/$repository" \
        no_proxy=127.0.0.1 "$@")
}
merge() { git -C "$work/remotes/alexpetrus89/$1" update-ref refs/heads/production refs/heads/promotion; }
for repository in uni-journey-backend uni-journey-frontend; do
    as_github "$repository" deploy/gitops/promote.sh > "$work/promotion" || fail "promote.sh"
    grep -q "/alexpetrus89/$repository/compare/production...promotion?quick_pull=1&title=production" "$work/promotion" || { cat "$work/promotion"; fail "no address for the pull request"; }
    merge "$repository"
done
as_github uni-journey-frontend deploy/gitops/promote.sh | grep -q "nothing to promote" || fail "the same version is proposed twice"
start=$SECONDS
exists() { k get namespace production > /dev/null 2>&1; }
eventually 180 exists || fail "Flux did not begin with production"
vault environment production || fail "vault.ps1 environment production"
releases=9
eventually 600 released || fail "production is not ready after 10 minutes"
echo "installed in $((SECONDS - start)) seconds"
token_of() { awk '$6 == "__Host-XSRF-TOKEN" { print $7 }' "$work/cookies"; }
k -n production get secret gateway-tls -o jsonpath='{.data.ca\.crt}' | base64 -d > "$work/ca.crt"
host=production.unijourney.localhost
rm "$work/cookies"
eventually 30 page_answers || fail "production's page answers $(status "https://$host/")"
[ "$(status "https://$host/api/v1/csrf")" = 200 ] || fail "production's backend does not answer"
token=$(token_of)
answer=$(post auth/login '{"username":"dave.gahan@unijourney.test","password":"UniJourney2026!"}')
[ "$answer" = 200 ] || fail "production: sign-in answers $answer"
[ "$(k -n production exec deployment/backend -c backend -- printenv SPRING_PROFILES_ACTIVE)" = prod,tls,kubernetes ] || fail "production runs with other profiles"
# a sign-in changes the token
status "https://$host/api/v1/csrf" > /dev/null
token=$(token_of)
post password/forgot '{"email":"dave.gahan@unijourney.test"}' > /dev/null
mail_in_production() { k get --raw /api/v1/namespaces/production/services/mailpit:http/proxy/api/v1/messages 2> /dev/null | grep -q "dave.gahan@unijourney.test"; }
eventually 30 mail_in_production || fail "production's e-mail did not reach its Mailpit"
reaches() { k -n "$1" exec deployment/backend -c backend -- nc -z -w 3 "$2" "$3" > /dev/null 2>&1; }
reaches production postgres.production 5432 || fail "the check itself is wrong: production does not reach its own database"
for door in "postgres 5432" "redis 6379" "backend 8081" "egress 3128"; do
    # shellcheck disable=SC2086
    set -- $door
    if reaches staging "$1.production" "$2"; then fail "staging reaches production's $1"; fi
    if reaches production "$1.staging" "$2"; then fail "production reaches staging's $1"; fi
done
echo "OK: the version tried in staging, apart from staging"

echo "== what the environments say of themselves"
inside=/api/v1/namespaces/observability/services
# Prometheus is asked from the node, as "kubectl port-forward" does: from a pod of an environment it is closed (below)
figure() { k get --raw "$inside/prometheus:9090/proxy/api/v1/query?query=$(jq -rn --arg query "$1" '$query | @uri')" 2> /dev/null | jq -r '.data.result[].value[1]' 2> /dev/null; }
at_least() { local value; value=$(figure "$2"); [ -n "$value" ] && [ "${value%%.*}" -ge "$1" ]; }
for environment in staging production; do
    eventually 90 at_least 1 "sum(up{job=\"spring-boot-actuator\", environment=\"$environment\"})" || fail "no metrics of the backend from $environment"
    eventually 60 at_least 5 "count(probe_success{job=\"tls-certificates\", environment=\"$environment\"} == 1)" || fail "a service of $environment does not answer its collector"
    eventually 60 at_least 1 "sum(probe_success{job=\"edge-availability\", environment=\"$environment\"})" || fail "the collector of $environment gets no page"
    # from the kubelet
    eventually 60 at_least 1000000 "max(container_memory_usage_bytes{environment=\"$environment\", name=\"unijourney-backend\"})" || fail "no memory figure of the containers of $environment"
    logged() { k get --raw "$inside/loki:3100/proxy/loki/api/v1/series?match%5B%5D=%7Benvironment%3D%22$environment%22%2Clevel%3D%22INFO%22%7D" 2> /dev/null | grep -q unijourney-backend; }
    eventually 60 logged || fail "no log of the backend from $environment"
    traced() { k get --raw "$inside/tempo:3200/proxy/api/search?limit=1&q=%7Bspan.environment%3D%22$environment%22%7D" 2> /dev/null | jq -e '.traces | length > 0' > /dev/null; }
    page_of() { curl -s --noproxy '*' -k --resolve "$environment.unijourney.localhost:443:127.0.0.1" -o /dev/null "https://$environment.unijourney.localhost/api/v1/degree-course/catalog"; }
    # production keeps one trace out of ten
    traces_arrive() { for _ in 1 2 3 4 5; do page_of; done; traced; }
    eventually 90 traces_arrive || fail "no trace from $environment"
done
silent=$(figure 'count(up == 0) or vector(0)')
[ "$silent" = 0 ] || fail "$silent sources do not answer Prometheus"

door=https://intake.observability:8443
k -n staging get secret collector-tls -o json | jq -r '.data | to_entries[] | "\(.key) \(.value)"' |
    while read -r file content; do base64 -d <<< "$content" > "$work/$file"; done
# "kubectl port-forward" comes from the node too: what is tried here is the certificate, not the network
k -n observability port-forward service/intake 18443:8443 > /dev/null 2>&1 &
forward=$!
knock() { curl -sS --max-time 10 --noproxy '*' --cacert "$work/ca.crt" --connect-to "intake.observability:8443:127.0.0.1:18443" -o /dev/null -w '%{http_code}' "$@" 2> /dev/null || true; }
with_ticket() { knock --cert "$work/tls.crt" --key "$work/tls.key" "$@"; }
door_open() { [ "$(with_ticket "$door/")" = 403 ]; }
eventually 20 door_open || fail "the door answers $(with_ticket "$door/")"
[ "$(knock -X POST "$door/loki/api/v1/push")" = 400 ] || fail "the door opens without a certificate"
[ "$(with_ticket "$door/loki/api/v1/query_range?query=%7Benvironment%3D%22production%22%7D")" = 403 ] || fail "a collector can read the logs"
[ "$(with_ticket "$door/api/v1/query?query=up")" = 403 ] || fail "a collector can read the metrics"
kill "$forward"
for target in "loki 3100" "prometheus 9090" "grafana 3000" "intake 8443"; do
    # shellcheck disable=SC2086
    set -- $target
    if reaches staging "$1.observability" "$2"; then fail "staging's backend reaches $1"; fi
done

host=grafana.unijourney.localhost
k -n observability get secret browser-ca -o jsonpath='{.data.tls\.crt}' | base64 -d > "$work/ca.crt"
[ "$(status "https://$host/api/search")" = 401 ] || fail "Grafana shows its dashboards to anybody"
sign_in() { status "https://$host/login" -H "Content-Type: application/json" -d "{\"user\":\"admin\",\"password\":\"$1\"}"; }
[ "$(sign_in admin)" = 401 ] || fail "Grafana takes its factory password"
[ "$(sign_in "$(sed -n 's/^Password: //p' "$work/grafana.log")")" = 200 ] || fail "Grafana refuses the password of Vault"
[ "$(browse "https://$host/api/search?type=dash-db" | jq length)" = 3 ] || fail "three dashboards expected"
broken=$(browse "https://$host/api/prometheus/grafana/api/v1/rules" | jq -r '[.data.groups[].rules[]] | if length < 10 then "too few" else .[] | select(.health == "error") | .name end')
[ -z "$broken" ] || fail "alerts that cannot be evaluated: $broken"
echo "OK: metrics, logs and traces of both, one door, Grafana"

echo "== the next version, and back"
host=production.unijourney.localhost
k -n production get secret gateway-tls -o jsonpath='{.data.ca\.crt}' | base64 -d > "$work/ca.crt"
serves() { [ "$(k -n production get deployment frontend -o jsonpath='{.spec.template.spec.containers[0].image} {.status.updatedReplicas} {.status.replicas} {.status.readyReplicas}')" = "$1 1 1 1" ]; }
serves uj-frontend:next || fail "production should run uj-frontend:next"
rm "$work/stop"
( while [ ! -e "$work/stop" ]; do status "https://$host/"; echo; sleep 0.2; done > "$work/answers" ) &
visitor=$!
publish uni-journey-frontend "third" "image: '$FRONTEND_IMAGE'"
as_github uni-journey-frontend deploy/gitops/promote.sh > /dev/null || fail "promote.sh"
sleep 70
serves uj-frontend:next || fail "production changed without a merged pull request"
start=$SECONDS
merge uni-journey-frontend
eventually 240 serves "$FRONTEND_IMAGE" || fail "the promotion did not arrive"
echo "promoted in $((SECONDS - start)) seconds"
# "Revert" on GitHub, and the merge of what it prepares
git -C "$work/uni-journey-frontend" fetch --quiet "$work/remotes/alexpetrus89/uni-journey-frontend" production
git -C "$work/uni-journey-frontend" checkout --quiet --detach FETCH_HEAD
git -C "$work/uni-journey-frontend" revert --no-edit HEAD > /dev/null
start=$SECONDS
git -C "$work/uni-journey-frontend" push --quiet "$work/remotes/alexpetrus89/uni-journey-frontend" HEAD:refs/heads/production
eventually 240 serves uj-frontend:next || fail "the way back did not arrive"
echo "went back in $((SECONDS - start)) seconds"
touch "$work/stop"; wait "$visitor"
[ "$(grep -vc '^200$' "$work/answers")" = 0 ] || fail "somebody noticed: $(sort "$work/answers" | uniq -c | tr '\n' ' ')"
echo "OK: $(wc -l < "$work/answers") pages in the meantime, none failed"

echo "== production off, and on"
gitops() { pwsh -NoProfile -File "$work/gitops.ps1" "$@" -Context "$context" > /dev/null; }
cp deploy/gitops/gitops.ps1 "$work/"
gitops stop production || fail "gitops.ps1 stop"
off() { [ -z "$(k -n production get pods -l 'app.kubernetes.io/name in (backend, postgres, kafka)' -o name)" ]; }
eventually 120 off || fail "production should be off"
# Flux applies its own objects again, as every ten minutes: production must stay off
k -n flux-system annotate kustomization.kustomize.toolkit.fluxcd.io cluster --overwrite "reconcile.fluxcd.io/requestedAt=$(date +%s)" > /dev/null
sleep 15
off || fail "Flux turned production on again"
page_answers && fail "the page answers with production off"
start=$SECONDS
gitops start production || fail "gitops.ps1 start"
on() { released && page_answers; }
eventually 480 on || fail "production does not come back"
eventually 60 same_user || fail "production lost its data"
echo "OK: back in $((SECONDS - start)) seconds, the user still signed in"

echo "== the authority that browsers trust"
host=staging.unijourney.localhost
k -n staging get secret browser-ca -o json > "$work/browser-ca.json"
jq -r '.data["tls.key"]' "$work/browser-ca.json" | base64 -d > "$work/browser-ca.key"
jq -r '.data["tls.crt"]' "$work/browser-ca.json" | base64 -d > "$work/browser-ca.crt"
forged() { # a certificate signed with the stolen key: accepted?
    openssl req -new -newkey rsa:2048 -nodes -keyout "$work/f.key" -subj "/CN=forged" -out "$work/f.csr" 2> /dev/null
    openssl x509 -req -in "$work/f.csr" -CA "$work/browser-ca.crt" -CAkey "$work/browser-ca.key" -days 1 -out "$work/f.crt" \
        -extfile <(echo "subjectAltName=$1") 2> /dev/null
    openssl verify -CAfile "$work/browser-ca.crt" "$work/f.crt" > /dev/null 2>&1
}
forged "DNS:$host" || fail "the check itself is wrong: a good name was refused"
for name in DNS:bank.example DNS:unijourney.localhost IP:127.0.0.1; do
    if forged "$name"; then fail "the authority can sign $name"; fi
done
echo "OK: it signs $host only"
