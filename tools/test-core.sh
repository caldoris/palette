#!/bin/sh
set -e
cd "$(dirname "$0")/.."
sh tools/check-core.sh
rm -rf build/core-test && mkdir -p build/core-test
javac -Xlint:-options -proc:none -d build/core-test \
  $(find core/src/test/gson-lite -name '*.java') $(find core/src/main -name '*.java') $(find core/src/test/java -name '*.java')
java -cp build/core-test caldoris.palette.core.CoreSelfTest | tee build/core-test/out.txt
ROOT=$(cat build/core-test/out.txt | grep '^ROOT=' | cut -d= -f2-)
echo "waiting for the restart-time jar swap..."
sleep 1
FAIL=0
i=0
while [ $i -lt 40 ]; do
  FAIL=0
  while read kind path size; do
    if [ "$kind" = absent ]; then
      [ -e "$path" ] && FAIL=1
    else
      [ -f "$path" ] || FAIL=1
      [ -f "$path" ] && [ "$(wc -c < "$path" | tr -d ' ')" = "$size" ] || FAIL=1
    fi
  done < "$ROOT/expected.txt"
  [ $FAIL = 0 ] && break
  i=$((i+1))
  sleep 0.5
done
if [ $FAIL = 0 ]; then echo "swap OK: old jars replaced after the test JVM exited"; else echo "FAIL: jar swap did not complete"; cat "$ROOT/game/palette/updates/swap.log" 2>/dev/null; ls -la "$ROOT/game/mods"; exit 1; fi
