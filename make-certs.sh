#!/bin/bash
# Creates the TLS certificate files for the chat server (Level 2).
#   certs/server-keystore.p12   server's private key + certificate (keep secret, never commit)
#   certs/server.cer            server's public certificate
#   certs/client-truststore.p12 the certificate clients trust
# Usage: ./make-certs.sh [server-ip]
#   Add the server laptop's IP for Level 4 so clients on other machines accept the certificate.
cd "$(dirname "$0")"
PASS="${CHAT_STORE_PASS:-changeit}"
SAN="dns:localhost,ip:127.0.0.1"
if [ -n "$1" ]; then SAN="$SAN,ip:$1"; fi

mkdir -p certs
rm -f certs/server-keystore.p12 certs/server.cer certs/client-truststore.p12

keytool -genkeypair -alias chatserver -keyalg RSA -keysize 2048 -validity 365 \
  -dname "CN=SecureChat Server, OU=CS2SNS, O=SecureChat Group, C=GB" \
  -ext "SAN=$SAN" \
  -keystore certs/server-keystore.p12 -storetype PKCS12 -storepass "$PASS"

keytool -exportcert -alias chatserver -keystore certs/server-keystore.p12 \
  -storepass "$PASS" -file certs/server.cer

keytool -importcert -noprompt -alias chatserver -file certs/server.cer \
  -keystore certs/client-truststore.p12 -storetype PKCS12 -storepass "$PASS"

echo "Certificates created in certs/ (SAN: $SAN)"