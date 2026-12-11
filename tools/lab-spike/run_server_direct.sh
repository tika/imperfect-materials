#!/bin/sh
# Launch the dedicated server JVM directly (no Gradle), reusing a command line captured
# from a `./gradlew runServer` run with: ps -ww -o command= -p <server pid> > CMDFILE
#
# Usage: JAVA=/path/to/bin/java EXTRA="-Xmx1G ..." run_server_direct.sh CMDFILE
# Runs in $RUN_DIR (default <worktree>/run, the Gradle run directory). JAVA defaults to the captured binary.
set -eu
CMDFILE=$1
HERE=$(cd "$(dirname "$0")/../.." && pwd)
cd "${RUN_DIR:-$HERE/run}"
# shellcheck disable=SC2046
set -- $(cat "$CMDFILE")
CAPTURED_JAVA=$1
shift
exec "${JAVA:-$CAPTURED_JAVA}" ${EXTRA:-} "$@"
