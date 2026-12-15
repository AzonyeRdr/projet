#!/usr/bin/env bash
set -euo pipefail

cd "$(dirname "$0")/.."

export MEDICAL_API_BASE_URL="${MEDICAL_API_BASE_URL:-http://127.0.0.1:8080/Am}"

exec php -S "${PATIENT_PHP_BIND:-0.0.0.0:8082}" -t php-public/public
