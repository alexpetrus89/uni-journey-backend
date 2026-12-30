#!/usr/bin/env bash
# Staging as it will be on the PC, with a Git server of its own instead of GitHub. Checks that
#   - gitops.ps1 up and Vault's first start are enough to get the whole application;
#   - a commit on the branch "staging" arrives without a command, and nobody using the page notices;
#   - a version that does not start leaves the old one at work, and the next commit repairs it;
#   - a change made by hand is put back;
#   - an environment takes only images signed by our workflow, or listed (tried on those really published);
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
        k delete namespace staging platform signatures signed-check --ignore-not-found --wait=false > /dev/null || true
        k delete clusterrolebinding platform-vault-token-review --ignore-not-found > /dev/null || true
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

for namespace in flux-system staging platform signatures; do
    [ -z "$(k get namespace "$namespace" --ignore-not-found -o name)" ] || { echo "The cluster already has $namespace: not touched."; exit 1; }
done
mine=1

echo "== a Git server with the two repositories"
gateway=$(docker network inspect k3d-unijourney --format '{{(index .IPAM.Config 0).Gateway}}')
python3 deploy/gitops/git-server.py "$work/remotes" "$port" &
server=$!
export GIT_CONFIG_GLOBAL="$work/gitconfig"
git config --file "$GIT_CONFIG_GLOBAL" user.name check
git config --file "$GIT_CONFIG_GLOBAL" user.email check@unijourney.test
for repository in uni-journey-backend uni-journey-frontend; do
    git init --quiet --bare "$work/remotes/alexpetrus89/$repository"
    git -C "$work/remotes/alexpetrus89/$repository" config http.receivepack true
    git init --quiet "$work/$repository"
    source=$backend; [ "$repository" = uni-journey-backend ] || source=$frontend
    cp -r "$source/deploy" "$work/$repository/"
done
sed -i "s|https://github.com/|http://$gateway:$port/|" "$work/uni-journey-backend/deploy/gitops/cluster/cluster.yaml"
# the images of this check are built here and signed by nobody: staging does without the guard, tried apart below
sed -i '/policy.sigstore.dev\/include/d' "$work/uni-journey-backend/deploy/gitops/staging/staging.yaml"
# what staging.yml does after a merge
publish() { # repository, message, images.yaml
    git -C "$work/$1" add -A
    git -C "$work/$1" commit --quiet --allow-empty -m "$2"
    echo "$3" > "$work/images.yaml"
    (cd "$work/$1" && GH_TOKEN=none GITHUB_SERVER_URL="http://127.0.0.1:$port" GITHUB_REPOSITORY="alexpetrus89/$1" \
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
released() { # everything Flux installs is in place and ready
    k get helmrelease -A -o json | jq -e '(.items | length) == 5 and ([.items[]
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
theirs=$(sed -n 's/^ *image: \([^ "]*@sha256:[0-9a-f]*\).*/\1/p' deploy/data/values.yaml deploy/platform/values.yaml | sort -u)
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

echo "== the authority that browsers trust"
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
