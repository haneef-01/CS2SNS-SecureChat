#!/bin/bash
# Manages chat accounts (Level 3). Usage: ./add-user.sh <username>   (or: list | remove <username>)
cd "$(dirname "$0")"
if [ "$1" = "list" ] || [ "$1" = "remove" ]; then
  exec java -cp out chat.server.UserAdmin "$@"
fi
exec java -cp out chat.server.UserAdmin add "$@"
