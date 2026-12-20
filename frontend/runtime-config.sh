#!/bin/sh
set -eu

api_base_url=${API_BASE_URL:-}
if ! printf '%s' "$api_base_url" | grep -Eq '^(https://[A-Za-z0-9.-]+(:[0-9]+)?|http://localhost:8080)$'; then
    echo "API_BASE_URL must be an HTTPS origin (or http://localhost:8080 for local Compose)" >&2
    exit 1
fi

printf 'window.__ROUND_FORGE_CONFIG__ = { apiBaseUrl: "%s" };\n' "$api_base_url" \
    > /usr/share/nginx/html/runtime-config.js
