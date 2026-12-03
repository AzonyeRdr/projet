#!/usr/bin/env bash
set -euo pipefail

if [[ $# -ne 4 ]]; then
  echo "Usage: $0 <email> <prenom> <nom> <mot-de-passe>" >&2
  exit 2
fi

mvn -q -DskipTests package dependency:build-classpath -Dmdep.outputFile=target/admin-classpath.txt
CLASSPATH="target/classes:$(cat target/admin-classpath.txt)"

java -cp "$CLASSPATH" com.Am.demo.cli.CreateDoctor "$1" "$2" "$3" "$4"
