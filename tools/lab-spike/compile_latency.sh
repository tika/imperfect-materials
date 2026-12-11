#!/bin/sh
# Time `./gradlew compileJava` after a one-line method-body change, then restore the file.
# Usage: compile_latency.sh N [extra gradle args...]
# Each iteration: set a fresh random constant in MaterialGrade.fromPurity, compile, flip it back, compile.
set -eu
N=$1; shift
ROOT=$(cd "$(dirname "$0")/../.." && pwd)
F="$ROOT/src/main/java/me/swpie/impat/foundation/utils/MaterialGrade.java"
cd "$ROOT"
cp "$F" /tmp/labspike/MaterialGrade.java.orig
trap 'cp /tmp/labspike/MaterialGrade.java.orig "$F"' EXIT
t() { s=$(python3 -c 'import time;print(time.monotonic())'); ./gradlew -q compileJava "$@" >/tmp/labspike/compile_out.txt 2>&1 || { cat /tmp/labspike/compile_out.txt; exit 1; }; e=$(python3 -c 'import time;print(time.monotonic())'); python3 -c "print(f'{$e-$s:.2f}')"; }
echo "noop: $(t "$@")"
i=0
while [ $i -lt "$N" ]; do
  # A unique constant each time so the Gradle build cache cannot serve the result.
  V=$(python3 -c 'import random;print(f"0.{random.randint(10**6, 10**7 - 1)}")')
  sed -i '' "s/purity >= 0.60F) return C;/purity >= ${V}F) return C;/" "$F"
  echo "edit$i: $(t "$@")"
  cp /tmp/labspike/MaterialGrade.java.orig "$F"
  echo "revert$i: $(t "$@")"
  i=$((i + 1))
done
echo "noop: $(t "$@")"
