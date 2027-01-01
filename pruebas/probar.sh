#!/usr/bin/env bash
# Compila y corre las pruebas en una carpeta temporal: nunca toca tus datos.
set -e
raiz="$(cd "$(dirname "$0")/.." && pwd)"
tmp="$(mktemp -d)"
trap 'rm -rf "$tmp"' EXIT
javac -encoding UTF-8 -cp "$raiz/lib/*" -sourcepath "$raiz/src:$raiz/pruebas" -d "$tmp/bin" "$raiz/pruebas/PruebasTienda.java" "$raiz/src/App.java"
mkdir "$tmp/tienda" && cd "$tmp/tienda"
java -Djava.awt.headless=true -cp "$tmp/bin:$raiz/lib/*" PruebasTienda
