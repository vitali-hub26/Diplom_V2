#!/usr/bin/env bash
set -eu
cd "$(dirname "$0")"
if [[ -e .env ]]; then echo "Файл .env уже существует."; exit 1; fi
umask 077
set -C
for key in DB_PASSWORD DB_ROOT_PASSWORD INITIAL_PASSWORD BOOTSTRAP_GIP BOOTSTRAP_ENGINEER BOOTSTRAP_ESTIMATOR BOOTSTRAP_DIRECTOR BOOTSTRAP_ADMIN; do
  printf '%s=%s\n' "$key" "$(openssl rand -hex 16)"
done > .env
echo "Пароли созданы в .env. Для входа manager используйте INITIAL_PASSWORD."
