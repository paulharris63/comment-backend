#!/usr/bin/env bash
# Generates a self-signed PKCS12 keystore for LOCAL/DEV HTTPS testing only.
# Browsers and the Android app will not trust this by default — see the
# HTTPS section in README.md for what to do about that, and for the
# real-certificate (Let's Encrypt) path you'd use for anything beyond your
# own machine.
#
# Usage: ./generate-dev-cert.sh [hostname] [password]
set -euo pipefail

HOSTNAME="${1:-localhost}"
PASSWORD="${2:-changeit}"
OUT_DIR="$(dirname "$0")/src/main/resources"
OUT_FILE="$OUT_DIR/keystore.p12"

if [ -f "$OUT_FILE" ]; then
  echo "Refusing to overwrite existing $OUT_FILE. Delete it first if you want a new one."
  exit 1
fi

keytool -genkeypair \
  -alias comment-backend \
  -keyalg RSA \
  -keysize 2048 \
  -storetype PKCS12 \
  -keystore "$OUT_FILE" \
  -validity 825 \
  -storepass "$PASSWORD" \
  -keypass "$PASSWORD" \
  -dname "CN=$HOSTNAME, OU=Dev, O=CommentBackend, L=Local, ST=Local, C=US" \
  -ext "SAN=dns:$HOSTNAME,dns:localhost,ip:127.0.0.1"

echo ""
echo "Created $OUT_FILE for CN=$HOSTNAME"
echo "Run the server with:"
echo "  SERVER_SSL_ENABLED=true SERVER_SSL_KEYSTORE_PASSWORD=$PASSWORD mvn spring-boot:run"
