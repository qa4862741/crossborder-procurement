#!/usr/bin/env bash
#
# Point a DuckDNS hostname at this server's public IP.
# Run after provisioning the instance, and on a timer if the public IP can change.
#
# Usage:
#   DUCKDNS_DOMAIN=ripick DUCKDNS_TOKEN=xxxxxxxx-xxxx-xxxx-xxxx-xxxxxxxxxxxx \
#       ./duckdns-update.sh
#
# DUCKDNS_DOMAIN may include or omit the ".duckdns.org" suffix.
# DUCKDNS_IP may be set to pin a specific IPv4 address; by default DuckDNS
# records the public IP of the caller.
set -Eeuo pipefail

: "${DUCKDNS_DOMAIN:?set DUCKDNS_DOMAIN (e.g. ripick or ripick.duckdns.org)}"
: "${DUCKDNS_TOKEN:?set DUCKDNS_TOKEN from https://www.duckdns.org}"

subdomain="${DUCKDNS_DOMAIN%%.duckdns.org}"
ip="${DUCKDNS_IP:-}"

response="$(curl -fsS --max-time 15 \
    "https://www.duckdns.org/update?domains=${subdomain}&token=${DUCKDNS_TOKEN}&ip=${ip}")"

if [[ "${response}" == "OK" || "${response}" == "OK"$'\r' ]]; then
    printf 'DuckDNS updated: %s.duckdns.org -> %s\n' "${subdomain}" "${ip:-<auto>}"
else
    printf 'DuckDNS update failed: %s\n' "${response}" >&2
    exit 1
fi
