#!/bin/bash
# Starts a chat client with TLS. Usage: ./run-client.sh [host] [port] [--plain]
cd "$(dirname "$0")"
PASS="${CHAT_STORE_PASS:-changeit}"
exec java -Djavax.net.ssl.trustStore=certs/client-truststore.p12 \
     -Djavax.net.ssl.trustStorePassword="$PASS" \
     -cp out chat.client.ChatClient "$@"