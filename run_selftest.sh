#!/bin/sh
# Compila o núcleo (Java puro) e roda o Selftest. Uso: ./run_selftest.sh [pasta_testdata]
set -e
rm -rf out && mkdir out
javac -d out $(find core cli -name '*.java')
java -cp out com.rotabot.cli.Selftest "${1:-testdata}"
