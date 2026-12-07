#!/bin/bash
# Starts the chat server with TLS. Usage: ./run-server.sh [port] [--plain]
cd "$(dirname "$0")"
PASS="${CHAT_STORE_PASS:-changeit}"
exec java -Djavax.net.ssl.keyStore=certs/server-keystore.p12 \
     -Djavax.net.ssl.keyStorePassword="$PASS" \
     -cp out chat.server.ChatServer "$@"