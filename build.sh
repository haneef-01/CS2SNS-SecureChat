#!/bin/bash
# Compiles all sources into ./out
cd "$(dirname "$0")"
mkdir -p out
javac -d out $(find src -name "*.java") && echo "Build OK"