#!/usr/bin/env bash
# Abre la tienda. La primera vez (o si cambió el código) la prepara antes.
set -e
cd "$(dirname "$0")"
command -v javac >/dev/null || { echo "Falta Java. Instala el JDK 17 o más nuevo: https://adoptium.net"; exit 1; }
if [ ! -f bin/App.class ] || [ -n "$(find src lib -type f -newer bin/App.class -print -quit)" ]; then
  echo "Preparando la tienda..."
  mkdir -p bin
  javac -encoding UTF-8 -cp "lib/*" -d bin -sourcepath src src/App.java
  cp -r src/recursos bin/
  touch bin/App.class
fi
exec java -cp "bin:lib/*" App
