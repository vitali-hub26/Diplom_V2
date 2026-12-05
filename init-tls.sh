#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
umask 077
command -v openssl >/dev/null || { echo 'Install OpenSSL (included in Git Bash on many Windows installations).'; exit 1; }
if [[ -f tls/ca.crt && -f tls/server/localhost.crt && -f tls/server/localhost.key ]]; then
  if openssl verify -CAfile tls/ca.crt tls/server/localhost.crt >/dev/null && openssl x509 -in tls/server/localhost.crt -checkend 86400 -noout >/dev/null; then
    echo 'TLS certificate already exists and is valid.'; exit 0
  fi
  echo 'TLS certificate expired or invalid. Move tls to a backup and run again.'; exit 1
fi
if [[ -e tls ]]; then echo 'Incomplete tls directory; move it to a backup before regenerating.'; exit 1; fi
mkdir -p tls/server
# Prevent Git Bash from interpreting OpenSSL subject arguments as Unix paths.
export MSYS2_ARG_CONV_EXCL='*'
export MSYS_NO_PATHCONV=1
openssl req -x509 -newkey rsa:3072 -nodes -sha256 -days 3650 -keyout tls/ca.key -out tls/ca.crt \
  -subj '/CN=Forma Local Development CA' -addext 'basicConstraints=critical,CA:TRUE,pathlen:0' -addext 'keyUsage=critical,keyCertSign,cRLSign'
openssl req -new -newkey rsa:2048 -nodes -keyout tls/server/localhost.key -out tls/localhost.csr -subj '/CN=localhost'
cat > tls/localhost.ext <<'EXT'
basicConstraints=critical,CA:FALSE
keyUsage=critical,digitalSignature,keyEncipherment
extendedKeyUsage=serverAuth
subjectAltName=DNS:localhost,IP:127.0.0.1
EXT
openssl x509 -req -in tls/localhost.csr -CA tls/ca.crt -CAkey tls/ca.key -CAcreateserial \
  -out tls/server/localhost.crt -days 365 -sha256 -extfile tls/localhost.ext
openssl verify -CAfile tls/ca.crt tls/server/localhost.crt
rm -f tls/localhost.csr tls/localhost.ext
# CA private key is not needed after issuance; do not retain a reusable signing key.
rm -f tls/ca.key tls/ca.srl
chmod 600 tls/server/localhost.key
printf '\nTrust ONLY tls/ca.crt in your local OS trust store. Never share localhost.key.\n'
