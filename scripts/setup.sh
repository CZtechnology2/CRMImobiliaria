#!/usr/bin/env bash
# Prepara o ambiente de desenvolvimento local.
set -euo pipefail

cd "$(dirname "$0")/.."

if [ ! -f .env ]; then
  cp .env.example .env
  echo "Criado .env a partir de .env.example"
fi

docker compose up --build
