#!/bin/sh
set -e
cd "$(dirname "$0")/.."
rm -rf build/core-check && mkdir -p build/core-check
javac -source 8 -target 8 -Xlint:-options -proc:none -d build/core-check \
  $(find tools/gson-2.2.4-stubs -name '*.java') $(find core/src/main -name '*.java')
echo "core OK (Java 8 language level, Gson 2.2.4 API)"
