#!/usr/bin/env bash
# This end-to-end smoke test creates one new demo account in the local database.
set -euo pipefail
cd "$(dirname "$0")"
base=https://localhost:8443
T=$(mktemp -d)
trap 'rm -rf "$T"' EXIT
request() { curl --silent --show-error --cacert tls/ca.crt --cookie "$T/cookies" --cookie-jar "$T/cookies" "$@"; }
check() { if [[ "$1" != "$2" ]]; then echo "FAIL: $3 (expected $2, got $1)"; exit 1; fi; echo "OK: $3 ($1)"; }
check "$(request -o "$T/page" -w '%{http_code}' "$base/")" 200 'HTTPS public page'
check "$(curl -sS -o /dev/null -w '%{http_code}' http://localhost:8088/)" 308 'HTTP redirect'
check "$(curl -sS -o /dev/null -w '%{http_code}' -X POST http://localhost:8088/api/register)" 403 'HTTP registration rejected (empty request)'
check "$(request -o /dev/null -w '%{http_code}' "$base/api/home")" 401 'Anonymous cannot access workspace'
request --fail -D "$T/headers" "$base/api/csrf" > "$T/csrf"
grep -i '^set-cookie:.*JSESSIONID' "$T/headers" | grep -qi 'secure' || { echo 'Missing Secure cookie'; exit 1; }
grep -i '^set-cookie:.*JSESSIONID' "$T/headers" | grep -qi 'httponly' || { echo 'Missing HttpOnly cookie'; exit 1; }
grep -i '^set-cookie:.*JSESSIONID' "$T/headers" | grep -qi 'samesite=lax' || { echo 'Missing SameSite=Lax'; exit 1; }
echo 'OK: Secure, HttpOnly, SameSite=Lax'
token() { sed -n 's/.*"token":"\([^"]*\)".*/\1/p' "$T/csrf"; }
login="verify_$(date +%s)_${RANDOM}"
pass="$(openssl rand -hex 16)"
printf '{"name":"Demo verification","login":"%s","password":"%s","job":"ADMIN"}' "$login" "$pass" > "$T/register.json"
check "$(request -o /dev/null -w '%{http_code}' -H 'Content-Type: application/json' --data-binary @"$T/register.json" "$base/api/register")" 403 'Registration requires CSRF'
request --fail "$base/api/csrf" > "$T/csrf"
check "$(request -o "$T/registered" -w '%{http_code}' -H 'Content-Type: application/json' -H "X-CSRF-TOKEN: $(token)" --data-binary @"$T/register.json" "$base/api/register")" 201 'New account'
if grep -qi 'password' "$T/registered"; then echo 'FAIL: password in response'; exit 1; fi
printf 'username=%s&password=%s' "$login" "$pass" > "$T/login.txt"
request --fail "$base/api/csrf" > "$T/csrf"
check "$(request -o /dev/null -w '%{http_code}' -H 'Content-Type: application/x-www-form-urlencoded' -H "X-CSRF-TOKEN: $(token)" --data-binary @"$T/login.txt" "$base/api/login")" 204 'Login'
check "$(request -o "$T/home" -w '%{http_code}' "$base/api/home")" 200 'Authenticated workspace'
grep -q '"job":"WORKER"' "$T/home" && grep -q '"projects":\[\]' "$T/home" && grep -q '"staff":\[\]' "$T/home" || { echo 'FAIL: new account privileges'; exit 1; }
echo 'OK: no escalation, no projects, no staff directory'
request --fail "$base/api/csrf" > "$T/csrf"
check "$(request -o /dev/null -w '%{http_code}' -X POST -H "X-CSRF-TOKEN: $(token)" "$base/api/logout")" 204 'Logout'
check "$(request -o /dev/null -w '%{http_code}' "$base/api/home")" 401 'Session closed'
echo "Smoke test passed. Demo account $login remains in the database; its random password was discarded."
