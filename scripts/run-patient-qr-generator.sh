#!/usr/bin/env bash
set -euo pipefail

PROJECT_ROOT="$(cd "$(dirname "$0")/.." && pwd)"
cd "$PROJECT_ROOT/patient-qr-generator"
mvn -q compile dependency:build-classpath -Dmdep.outputFile=target/qr-classpath.txt
CLASSPATH="target/classes:$(cat target/qr-classpath.txt)"

java \
  -Dpatient.historyUrlTemplate="${PATIENT_HISTORY_URL_TEMPLATE:-http://localhost:8082/patient.php?idPatient=%d}" \
  -Dpatient.qr.directory="${PATIENT_QR_DIRECTORY:-/var/lib/antecedents-medical/cdn}" \
  -Drabbitmq.host="${RABBITMQ_HOST:-localhost}" \
  -Drabbitmq.port="${RABBITMQ_PORT:-5672}" \
  -Drabbitmq.username="${RABBITMQ_USERNAME:-guest}" \
  -Drabbitmq.password="${RABBITMQ_PASSWORD:-guest}" \
  -Drabbitmq.vhost="${RABBITMQ_VHOST:-/}" \
  -cp "$CLASSPATH" com.Am.demo.qrcode.PatientQrCodeGenerator
