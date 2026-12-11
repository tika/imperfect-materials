#!/bin/sh
# Boot the server directly with extra JVM args, sample memory at Done+2s and Done+60s,
# check that it still ticks (gametime advances), then stop it.
# Usage: JCMD=... mem_run.sh CMDFILE LABEL "EXTRA JVM ARGS"
set -u
CMDFILE=$1; LABEL=$2; export EXTRA=$3
HERE=$(cd "$(dirname "$0")" && pwd)
LOG=/tmp/labspike/mem_$LABEL.log
STOP_WAIT=30 python3 -I "$HERE/time_boot.py" "$LOG" --keep 75 -- "$HERE/run_server_direct.sh" "$CMDFILE" > /tmp/labspike/mem_$LABEL.out 2>&1 &
i=0
while ! grep -q 'Done (' "$LOG" 2>/dev/null; do
  sleep 0.5; i=$((i + 1))
  if [ $i -gt 240 ] || grep -qE 'OutOfMemoryError|Exception in thread "main"' "$LOG" 2>/dev/null; then
    echo "$LABEL: no Done line"; grep -m3 -E 'OutOfMemory|Error' "$LOG" | cut -c1-200; wait; exit 1
  fi
done
PID=$(for p in $(pgrep -f net.neoforged.devlaunch.Main); do lsof -a -p "$p" -d cwd -Fn | grep -q "$(cd "$HERE/../../run" && pwd)\$" && echo "$p"; done | head -1)
echo "$LABEL boot: $(grep -m1 'DONE' /tmp/labspike/mem_$LABEL.out 2>/dev/null || grep -m1 'Done (' "$LOG" | cut -c1-12)"
sleep 2; echo "$LABEL done+2s: $("$HERE/mem_probe.sh" "$PID")"
sleep 58; echo "$LABEL done+60s: $("$HERE/mem_probe.sh" "$PID")"
T1=$(python3 -I "$HERE/rcon.py" time query gametime | sed -E "s/.*reply='([^']*)'.*/\1/")
sleep 5
T2=$(python3 -I "$HERE/rcon.py" time query gametime | sed -E "s/.*reply='([^']*)'.*/\1/")
echo "$LABEL gametime: $T1 -> $T2"
echo "$LABEL done+67s after full GC: $("$HERE/mem_probe.sh" "$PID" gc)"
grep -cE "Can't keep up" "$LOG" | sed "s/^/$LABEL cant-keep-up lines: /"
wait
grep -m1 DONE /tmp/labspike/mem_$LABEL.out
