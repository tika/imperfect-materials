#!/bin/sh
# Print RSS and G1 heap usage of a JVM.  Usage: JCMD=/path/to/jcmd mem_probe.sh PID [gc]
# With "gc" as the second argument, runs a full GC first (live-set measurement).
set -eu
PID=$1
JCMD=${JCMD:-jcmd}
if [ "${2:-}" = "gc" ]; then
  "$JCMD" "$PID" GC.run >/dev/null
fi
RSS_KB=$(ps -o rss= -p "$PID" | tr -d ' ')
HEAP=$("$JCMD" "$PID" GC.heap_info | grep -E 'heap +total' | sed -E 's/.*committed ([0-9]+)K, used ([0-9]+)K.*/committed_mb=\1 used_mb=\2/')
COMMITTED=$(echo "$HEAP" | sed -E 's/committed_mb=([0-9]+).*/\1/')
USED=$(echo "$HEAP" | sed -E 's/.*used_mb=([0-9]+)/\1/')
echo "pid=$PID rss_mb=$((RSS_KB / 1024)) heap_committed_mb=$((COMMITTED / 1024)) heap_used_mb=$((USED / 1024))"
