#!/bin/sh
# Run the real-client smoke test on lavapipe; no display server or GPU device is mounted.
set -eu

if [ "$#" -ne 1 ] || [ "$1" != "--accept-eula" ]; then
    echo "Usage: sh tools/lab-engine/render-container.sh --accept-eula (https://www.minecraft.net/eula)" >&2
    exit 2
fi

root=$(CDPATH= cd -- "$(dirname -- "$0")/../.." && pwd)
artifacts="$root/build/lab/render-container"
gradle_cache="$root/build/lab/render-container-gradle"
mkdir -p "$artifacts" "$gradle_cache"
image=impmat-lab-render
docker build --platform linux/amd64 -t "$image" -f "$root/tools/lab-engine/Dockerfile.render" "$root/tools/lab-engine"
docker run --rm --init --platform linux/amd64 \
    --user "$(id -u):$(id -g)" \
    --mount "type=bind,src=$root,dst=/source,readonly" \
    --mount "type=bind,src=$artifacts,dst=/artifacts" \
    --mount "type=bind,src=$gradle_cache,dst=/gradle-cache" \
    "$image" sh -eu -c '
        workspace=$(mktemp -d)
        export HOME="$workspace/home"
        export GRADLE_USER_HOME="/gradle-cache"
        export XDG_RUNTIME_DIR="$workspace/xdg"
        mkdir -p "$HOME" "$workspace/repo"
        mkdir -m 700 "$XDG_RUNTIME_DIR"
        unset DISPLAY WAYLAND_DISPLAY
        for driver in /usr/share/vulkan/icd.d/lvp_icd*.json; do
            [ -f "$driver" ] || { echo "Mesa lavapipe ICD not found" >&2; exit 1; }
            export VK_DRIVER_FILES="$driver"
            break
        done
        vulkaninfo --summary > /artifacts/vulkaninfo.txt
        grep -q PHYSICAL_DEVICE_TYPE_CPU /artifacts/vulkaninfo.txt
        tar -C /source --exclude=./.git --exclude=./.gradle --exclude=./.claude --exclude=./build --exclude=./run -cf "$workspace/source.tar" .
        tar -C "$workspace/repo" -xf "$workspace/source.tar"
        cd "$workspace/repo"
        trap '"'"'if [ -d build/lab/frames ]; then cp -R build/lab/frames/. /artifacts/; fi'"'"' EXIT
        python3 tools/lab-engine/render_smoke.py --accept-eula
    '
