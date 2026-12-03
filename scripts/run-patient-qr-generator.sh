#!/usr/bin/env bash
set -euo pipefail

cd "$(dirname "$0")/../patient-qr-generator"
mvn -q compile dependency:build-classpath -Dmdep.outputFile=target/qr-classpath.txt
CLASSPATH="target/classes:$(cat target/qr-classpath.txt)"

java \
  -Dpatient.api.getAllUrl="${PATIENT_API_GET_ALL_URL:-http://localhost:8080/Am/api/patients}" \
  -Dpatient.api.findByIdUrlTemplate="${PATIENT_API_FIND_BY_ID_URL_TEMPLATE:-http://localhost:8080/Am/api/patient?idUtilisateur=%d}" \
  -Dpatient.qr.directory="/var/lib/antecedents-medical/cdn" \
  -Dpatient.qr.intervalSeconds="${PATIENT_QR_INTERVAL_SECONDS:-30}" \
  -cp "$CLASSPATH" com.Am.demo.qrcode.PatientQrCodeGenerator
