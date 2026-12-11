#!/bin/sh
# Lab spike: run the dedicated server under Azul Zulu CRaC (Linux arm64) in a container.
# Usage: [CRAC_EXTRA="-XX:..."] crac_linux.sh ZULU_HOME ENGINE [docker-args...]
#   Starts container "labcrac" running the server from /tmp/labspike/run3 with
#   -XX:CRaCCheckpointTo=/tmp/labspike/cr-img and the resource policy in /tmp/labspike/crac-policy.yaml.
# Paths are mounted at identical locations so the captured classpath works unchanged.
set -eu
ZULU=$1; ENGINE=$2; shift 2
W=$(cd "$(dirname "$0")/../.." && pwd)
docker rm -f labcrac >/dev/null 2>&1 || true
exec docker run -d -i --name labcrac "$@" \
  -v "$ZULU":/opt/zulu:ro \
  -v "$HOME/.gradle/caches":"$HOME/.gradle/caches":ro \
  -v "$W":"$W":ro \
  -v /private/tmp/labspike:/tmp/labspike \
  -w /tmp/labspike/run3 \
  debian:bookworm-slim \
  sh -c "exec \$(cat /tmp/labspike/server_cmd_linux.txt | sed 's|^/opt/zulu/bin/java |/opt/zulu/bin/java -XX:CRaCEngine=$ENGINE ${CRAC_EXTRA:-} -XX:CRaCCheckpointTo=/tmp/labspike/cr-img -Djdk.crac.resource-policies=/tmp/labspike/crac-policy.yaml |')"
