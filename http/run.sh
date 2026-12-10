#!/usr/bin/env bash
# Runs the .http files of this folder with the JetBrains HTTP Client CLI (Docker), using the "local"
# environment from http-client.env.json and http-client.private.env.json. Usage: ./http/run.sh [file.http]
set -euo pipefail
cd "$(dirname "$0")"
docker run --rm --network host -v "$PWD":/workdir jetbrains/intellij-http-client \
  --env-file http-client.env.json \
  --private-env-file http-client.private.env.json \
  --env local \
  "${1:-orders.http}"
