#!/usr/bin/env bash
# A release while people work. On an environment that runs the previous version, with a steady traffic of pages,
# reads, bookings and live notifications (release.js):
#   1. the new version goes live, and its migrations run while the old one still answers;
#   2. the frontend's pods change;
#   3. the previous version comes back, on the database the new one has already changed.
# Nobody may notice: no request lost, no confirmed write missing, no notification lost.
#
#   PREVIOUS_BACKEND_IMAGE=... PREVIOUS_EDGE_IMAGE=... BACKEND_IMAGE=... EDGE_IMAGE=... FRONTEND_IMAGE=... \
#       deploy/release/check.sh <folder of uni-journey-frontend>
#
# The environment is the one of ../chart/check.sh, installed here and removed at the end (KEEP=1 leaves it; if it
# is already there, it is used as it is). Needs what that script needs, plus Docker. CI: release-check.yml.
set -euo pipefail
frontend=$(cd "${1:?folder of uni-journey-frontend}" && pwd)
cd "$(dirname "$0")"

context=k3d-unijourney
app=chart-check
platform=chart-check-platform
seconds=${LOAD_SECONDS:-150}
# the same k6 as the load tests
k6=$(sed -n 's/^ *image: \(grafana\/k6:.*\)/\1/p' ../../maintenance/load/compose.yaml)
work=$(mktemp -d)
k() { kubectl --context "$context" -n "$app" "$@"; }
cleanup() {
    docker rm --force unijourney-release-load > /dev/null 2>&1 || true
    if [ -z "${KEEP:-}" ]; then
        kubectl --context "$context" delete namespace "$app" "$platform" --ignore-not-found --wait=false > /dev/null
        kubectl --context "$context" delete clusterrolebinding "$platform-vault-token-review" --ignore-not-found > /dev/null
    fi
    rm -rf "$work"
}
trap cleanup EXIT
fail() {
    echo "FAILED: $1"
    echo "--- refused or lost until now, by kind"
    docker logs unijourney-release-load 2>&1 | sed -n 's/.*level=error msg="[^ ]* \(.*\)" source=console/\1/p' | cut -c1-120 | sort | uniq -c | sort -rn | head || true
    k get pods
    k get events --field-selector type=Warning | tail -10
    for pod in $(k get pods -l app.kubernetes.io/name=backend -o name); do
        echo "--- $pod"
        k logs "$pod" --tail=30 2> /dev/null || true
    done
    exit 1
}

version() { # backend's image, edge's image
    helm --kube-context "$context" -n "$app" upgrade backend ../chart -f ../chart/ci/values.yaml \
        --set backend.imagePullPolicy=IfNotPresent --set edge.imagePullPolicy=IfNotPresent \
        --set backend.image="$1" --set edge.image="$2" > /dev/null || fail "the backend's chart"
    settled backend edge
}
settled() { # deployments: the new pods answer and the old ones are gone
    local name deadline=$((SECONDS + 200))
    for name in "$@"; do
        k rollout status "deployment/$name" --timeout=180s > /dev/null || fail "$name does not get ready"
        until [ "$(k get pods -l "app.kubernetes.io/name=$name" --no-headers | wc -l)" = 1 ]; do
            [ "$SECONDS" -lt "$deadline" ] || fail "an old pod of $name does not go away"
            sleep 1
        done
    done
}
database() { k exec -i postgres-0 -c postgres -- psql -qAt -U postgres -d uni_journey "$@"; }
schema() { database -c "select max(version::int) from public.flyway_schema_history where success and version::int < 1000"; }

echo "== the previous version"
if k get deployment backend > /dev/null 2>&1; then
    version "${PREVIOUS_BACKEND_IMAGE:?}" "${PREVIOUS_EDGE_IMAGE:?}"
else
    BACKEND_IMAGE=${PREVIOUS_BACKEND_IMAGE:?} EDGE_IMAGE=${PREVIOUS_EDGE_IMAGE:?} PULL_POLICY=IfNotPresent KEEP=1 INSTALL_ONLY=1 \
        ../chart/check.sh "$frontend"
fi
if [ "$(database -c "select count(*) from auth.users where username like 'load%@load.test'")" = 0 ]; then
    database < ../../maintenance/load/students.sql > /dev/null || fail "students.sql"
fi
before=$(schema)

echo "== traffic for $seconds seconds"
docker run --detach --name unijourney-release-load --network host --volume "$PWD/release.js:/release.js:ro" \
    --env HOST=unijourney.localhost --env "SECONDS=$seconds" "$k6" run --quiet --no-color /release.js > /dev/null
end=$((SECONDS + seconds))
sleep 15
version "${BACKEND_IMAGE:?}" "${EDGE_IMAGE:?}"
echo "OK: the new version is live, schema $before -> $(schema)"
k rollout restart deployment/frontend > /dev/null
settled frontend
echo "OK: the frontend's pods have changed"
version "$PREVIOUS_BACKEND_IMAGE" "$PREVIOUS_EDGE_IMAGE"
echo "OK: the previous version is back, on schema $(schema)"
# an update after the end of the traffic would have proved nothing
[ "$SECONDS" -lt "$end" ] || fail "the updates took longer than the traffic: LOAD_SECONDS"

result=$(docker wait unijourney-release-load)
docker logs unijourney-release-load > "$work/k6.log" 2>&1
grep "level=error" "$work/k6.log" | cut -c1-240 | head -30 || true
grep -E "^ +(live_|notification|requests_|writes_|http_reqs|http_req_duration)[a-z_]*\.+:" "$work/k6.log" || true
[ "$result" = 0 ] || fail "somebody noticed the release"
echo "OK: nobody noticed"
