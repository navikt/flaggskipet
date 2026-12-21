#!/usr/bin/env bash
# Kjør fra repoets rot etter ./gradlew build på en isolert runner.
set -euo pipefail

fail() { echo "$1" >&2; exit 1; }
[[ -s build/libs/app.jar && ! -L build/libs/app.jar ]] || fail "Mangler build/libs/app.jar etter bygg."

# PostgreSQL 18.7 Alpine, felles manifest for Linux amd64 og arm64.
image=postgres@sha256:8b91ad9fee480dd9c050dd82285299bd6922db2a7cf19afb00fdb936ec561ce5
db="flaggskipet-test-$(openssl rand -hex 10)"
app_pid=
cleanup() {
  if [[ -n ${app_pid:-} ]]; then
    kill "$app_pid" 2>/dev/null || true
    wait "$app_pid" 2>/dev/null || true
  fi
  timeout 10 docker rm -f "$db" >/dev/null 2>&1 || true
}
trap cleanup EXIT
trap 'exit 130' INT
trap 'exit 143' TERM

password=$(openssl rand -hex 24)
POSTGRES_PASSWORD="$password" timeout 90 docker run --rm --detach --name "$db" \
  -p 127.0.0.1::5432 -e POSTGRES_USER=flaggskipet -e POSTGRES_PASSWORD "$image" >/dev/null
binding=$(timeout 5 docker port "$db" 5432/tcp)
[[ $binding =~ ^127\.0\.0\.1:[0-9]+$ ]] || fail "Uventet databaseadresse."
deadline=$((SECONDS + 30))
until timeout 3 docker exec "$db" pg_isready -h 127.0.0.1 -U flaggskipet >/dev/null; do
  (( SECONDS < deadline )) || fail "PostgreSQL ble ikke klar."
  sleep 1
done

# Appen får kun lokal testkonfigurasjon. Ingen eksterne tjenester er tilgjengelige på disse adressene.
port=$(python3 -I -c 'import socket; s = socket.socket(); s.bind(("127.0.0.1", 0)); print(s.getsockname()[1])')
local_url=http://127.0.0.1:1
timeout --kill-after=5 90 env -i PATH="$PATH" \
  FLAGGSKIPET_DB_HOST=127.0.0.1 FLAGGSKIPET_DB_PORT="${binding##*:}" FLAGGSKIPET_DB_DATABASE=flaggskipet \
  FLAGGSKIPET_DB_USERNAME=flaggskipet FLAGGSKIPET_DB_PASSWORD="$password" \
  EREG_API_URL="$local_url" AAREG_API_URL="$local_url" AAREG_TARGET=local \
  NAIS_TOKEN_INTROSPECTION_ENDPOINT="$local_url" NAIS_TOKEN_EXCHANGE_ENDPOINT="$local_url" \
  TILTAKSPAKKE_2_VISIBLE=true java -jar build/libs/app.jar -host=127.0.0.1 -port="$port" >/dev/null 2>&1 &
app_pid=$!

expect_status() {
  local code
  code=$(curl -q --noproxy '*' --silent --max-time 5 --output /dev/null --write-out '%{http_code}' \
    --request "$1" "http://127.0.0.1:$port$2") || return 1
  [[ $code == "$3" ]]
}
deadline=$((SECONDS + 45))
until expect_status GET /internal/health/is_ready 200; do
  kill -0 "$app_pid" 2>/dev/null || fail "Flaggskipet stoppet under oppstart."
  (( SECONDS < deadline )) || fail "Flaggskipet ble ikke klar med testdatabasen."
  sleep 1
done
expect_status GET /internal/health/is_alive 200 || fail "Forventet 200 på is_alive."
for path in /api/v1/tiltakspakker/vurdering{,/person}; do
  expect_status POST "$path" 401 || fail "Forventet 401 på $path uten token."
done
echo "Oppstart, database, helsesjekker og avvisning av kall uten token besto."
