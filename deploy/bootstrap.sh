#!/usr/bin/env bash
#
# RiPick backend bootstrap for Oracle Cloud Always Free (Ampere A1 / aarch64)
# Target OS: Ubuntu 22.04 LTS (arm64)
#
# Usage:
#   sudo ./bootstrap.sh /path/to/procurement-backend.jar
#   sudo DUCKDNS_DOMAIN=ripick.duckdns.org ./bootstrap.sh /path/to/jar
#
# The script is idempotent: running it again re-installs/refreshes packages,
# keeps the existing database/storage, regenerates the systemd unit, and
# restarts the service.
#
# Optional environment variables:
#   DUCKDNS_DOMAIN   DuckDNS domain, e.g. ripick.duckdns.org. When empty the
#                    Caddy virtual host is not configured (Caddy is still installed).
#   ACME_EMAIL       Let's Encrypt account email (default: admin@example.com).
#   DEMO_DATA        true/false, seed demo data on an empty database (default true).
#   SETUP_UFW        1 to enable ufw with 22/80/443 (default 0; OCI security list
#                    must be opened first or SSH may be locked out).
#   JAR_SOURCE       Alternative to the first positional argument.
#   ALLOW_NON_AARCH64 1 to bypass the aarch64 guard (local smoke tests only).
#
set -Eeuo pipefail

APP_NAME="ripick-backend"
APP_USER="ripick"
APP_ROOT="/opt/ripick"
APP_DIR="${APP_ROOT}/app"
DATA_DIR="${APP_ROOT}/data"
STORAGE_DIR="${APP_ROOT}/storage"
LOG_DIR="${APP_ROOT}/logs"
JAR_NAME="app.jar"
ENV_FILE="${APP_DIR}/ripick.env"
SERVICE_FILE="/etc/systemd/system/${APP_NAME}.service"
SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"

log() { printf '[bootstrap] %s\n' "$*"; }
fail() { printf '[bootstrap] ERROR: %s\n' "$*" >&2; exit 1; }

trap 'fail "command failed at line ${LINENO}"' ERR

require_root() {
    [[ "${EUID}" -eq 0 ]] || fail "run this script as root (sudo ./bootstrap.sh <jar>)"
}

require_aarch64() {
    local arch
    arch="$(uname -m)"
    if [[ "${arch}" != "aarch64" && "${arch}" != "arm64" ]]; then
        if [[ "${ALLOW_NON_AARCH64:-0}" == "1" ]]; then
            log "WARNING: running on ${arch}; this script is intended for aarch64 only"
        else
            fail "this host is ${arch}; Oracle Always Free ARM deployments must be aarch64 (set ALLOW_NON_AARCH64=1 only for local tests)"
        fi
    fi
}

install_base_packages() {
    export DEBIAN_FRONTEND=noninteractive
    log "installing base packages"
    apt-get update -y
    apt-get install -y --no-install-recommends \
        ca-certificates curl gnupg lsb-release ufw
}

install_temurin_17() {
    local codename
    codename="$(. /etc/os-release && echo "${VERSION_CODENAME}")"
    log "configuring Adoptium apt repository (Temurin 17, arm64)"
    install -d -m 0755 /etc/apt/keyrings
    if [[ ! -s /etc/apt/keyrings/adoptium.asc ]]; then
        curl -fsSL https://packages.adoptium.net/artifactory/api/gpg/key/public \
            | gpg --dearmor -o /etc/apt/keyrings/adoptium.asc
        chmod 0644 /etc/apt/keyrings/adoptium.asc
    fi
    printf 'deb [arch=arm64 signed-by=/etc/apt/keyrings/adoptium.asc] https://packages.adoptium.net/artifactory/deb %s main\n' \
        "${codename}" > /etc/apt/sources.list.d/adoptium.list
    apt-get update -y
    log "installing temurin-17-jdk"
    apt-get install -y temurin-17-jdk
    local java_bin="/usr/lib/jvm/temurin-17-jdk-arm64/bin/java"
    [[ -x "${java_bin}" ]] || java_bin="$(command -v java)"
    "${java_bin}" -version
}

create_user_and_dirs() {
    log "creating ${APP_USER} user and ${APP_ROOT} layout"
    if ! id -u "${APP_USER}" >/dev/null 2>&1; then
        useradd --system --home "${APP_ROOT}" --shell /usr/sbin/nologin "${APP_USER}"
    fi
    install -d -o "${APP_USER}" -g "${APP_USER}" -m 0750 \
        "${APP_ROOT}" "${APP_DIR}" "${DATA_DIR}" "${STORAGE_DIR}" "${LOG_DIR}"
}

install_jar() {
    local source="${1:-${JAR_SOURCE:-}}"
    if [[ -n "${source}" ]]; then
        [[ -f "${source}" ]] || fail "jar not found: ${source}"
        log "installing jar from ${source}"
        install -o root -g "${APP_USER}" -m 0640 "${source}" "${APP_DIR}/${JAR_NAME}"
    elif [[ -f "${APP_DIR}/${JAR_NAME}" ]]; then
        log "using existing ${APP_DIR}/${JAR_NAME}"
    else
        fail "no jar supplied and ${APP_DIR}/${JAR_NAME} does not exist; pass the jar path or set JAR_SOURCE"
    fi
}

write_env_file() {
    if [[ ! -f "${ENV_FILE}" ]]; then
        local secret
        secret="$(head -c 64 /dev/urandom | base64 | tr -d '\n' | tr -d '=' | cut -c1-64)"
        log "generating ${ENV_FILE}"
        cat > "${ENV_FILE}" <<EOF
# RiPick runtime secrets and switches (read by systemd EnvironmentFile).
JWT_SECRET=${secret}
DEMO_DATA=${DEMO_DATA:-true}
EOF
    else
        log "keeping existing ${ENV_FILE}"
    fi
    chown root:"${APP_USER}" "${ENV_FILE}"
    chmod 0640 "${ENV_FILE}"
}

install_service() {
    [[ -f "${SCRIPT_DIR}/${APP_NAME}.service" ]] \
        || fail "missing ${SCRIPT_DIR}/${APP_NAME}.service (run bootstrap.sh from the deploy/ directory)"
    log "installing systemd unit ${SERVICE_FILE}"
    install -m 0644 "${SCRIPT_DIR}/${APP_NAME}.service" "${SERVICE_FILE}"
    systemctl daemon-reload
    systemctl enable --now "${APP_NAME}"
    systemctl restart "${APP_NAME}"
}

wait_for_health() {
    log "waiting for http://127.0.0.1:8080/api/health"
    local i
    for i in $(seq 1 30); do
        if curl -fsS --max-time 2 http://127.0.0.1:8080/api/health >/dev/null 2>&1; then
            log "health check OK"
            return 0
        fi
        sleep 2
    done
    systemctl --no-pager --lines=40 status "${APP_NAME}" || true
    fail "backend did not become healthy; inspect: journalctl -u ${APP_NAME} -n 100 --no-pager"
}

install_caddy() {
    if command -v caddy >/dev/null 2>&1; then
        log "caddy already installed: $(caddy version | head -n1)"
        return 0
    fi
    log "installing Caddy from the official apt repository"
    install -d -m 0755 /usr/share/keyrings
    curl -fsSL https://dl.cloudsmith.io/public/caddy/stable/gpg.key \
        | gpg --dearmor -o /usr/share/keyrings/caddy-stable-archive-keyring.gpg
    chmod 0644 /usr/share/keyrings/caddy-stable-archive-keyring.gpg
    curl -fsSL https://dl.cloudsmith.io/public/caddy/stable/debian.deb.txt \
        > /etc/apt/sources.list.d/caddy-stable.list
    apt-get update -y
    apt-get install -y caddy
}

configure_caddy() {
    local domain="${DUCKDNS_DOMAIN:-}"
    if [[ -z "${domain}" ]]; then
        log "DUCKDNS_DOMAIN is empty: skipping Caddy virtual host configuration"
        log "re-run with DUCKDNS_DOMAIN=<name>.duckdns.org after pointing the A record"
        return 0
    fi
    [[ -f "${SCRIPT_DIR}/Caddyfile" ]] || fail "missing ${SCRIPT_DIR}/Caddyfile"
    log "configuring Caddy reverse proxy for ${domain}"
    install -d -m 0755 /etc/caddy
    if id -u caddy >/dev/null 2>&1; then
        install -d -o caddy -g caddy -m 0750 /var/log/caddy
    fi
    cat > /etc/caddy/caddy.env <<EOF
DUCKDNS_DOMAIN=${domain}
ACME_EMAIL=${ACME_EMAIL:-admin@example.com}
EOF
    chmod 0600 /etc/caddy/caddy.env
    install -m 0644 "${SCRIPT_DIR}/Caddyfile" /etc/caddy/Caddyfile
    install -d -m 0755 /etc/systemd/system/caddy.service.d
    cat > /etc/systemd/system/caddy.service.d/override.conf <<'EOF'
[Service]
EnvironmentFile=-/etc/caddy/caddy.env
EOF
    systemctl daemon-reload
    (
        set -a
        # shellcheck disable=SC1091
        . /etc/caddy/caddy.env
        set +a
        caddy validate --config /etc/caddy/Caddyfile --adapter caddyfile
    )
    systemctl enable caddy
    systemctl restart caddy
    log "Caddy is serving https://${domain} -> 127.0.0.1:8080"
}

configure_ufw() {
    if [[ "${SETUP_UFW:-0}" != "1" ]]; then
        log "ufw not enabled by this run (set SETUP_UFW=1 to enable 22/80/443)"
        return 0
    fi
    log "configuring ufw (22/80/443)"
    ufw allow 22/tcp
    ufw allow 80/tcp
    ufw allow 443/tcp
    ufw --force enable
    ufw status verbose
}

main() {
    require_root
    require_aarch64
    install_base_packages
    install_temurin_17
    create_user_and_dirs
    install_jar "${1:-}"
    write_env_file
    install_service
    wait_for_health
    install_caddy
    configure_caddy
    configure_ufw
    log "done. backend: http://127.0.0.1:8080  data: ${DATA_DIR}  storage: ${STORAGE_DIR}"
    if [[ -n "${DUCKDNS_DOMAIN:-}" ]]; then
        log "public URL: https://${DUCKDNS_DOMAIN}/api/health"
    fi
}

main "$@"
