#!/bin/sh
# Testes puros do Meta — sem Android SDK, sem emulador.
# Compila Rules + Summary + testes e roda tudo na JVM comum.
# Uso:  sh test.sh        (Linux/macOS)
#       test.sh           (se tiver permissão de execução)
set -e
cd "$(dirname "$0")"
rm -rf build/test
mkdir -p build/test
javac -encoding UTF-8 -d build/test \
  src/br/com/meta/Rules.java \
  src/br/com/meta/Summary.java \
  tests/RulesTest.java \
  tests/SummaryTest.java
java -cp build/test br.com.meta.RulesTest
java -cp build/test br.com.meta.SummaryTest
echo "Todos os testes puros passaram."
