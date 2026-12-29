#!/usr/bin/env bash
set -euo pipefail
cp_path=${1:?Supply the Minecraft 26.3 client classpath including Fabric Loader, Mixin, LWJGL, and Iris 1.12.3}
output=${2:-juru-frame-probe.jar}
here=$(cd "$(dirname "$0")" && pwd)
classes=$(mktemp -d)
trap 'rm -rf "$classes"' EXIT
javac -J-XX:TieredStopAtLevel=1 -J-XX:ActiveProcessorCount=1 --release 25 -proc:none -d "$classes" -cp "$cp_path" "$here"/src/*.java "$here"/src/mixin/*.java
jar --create --file "$output" -C "$classes" . -C "$here" fabric.mod.json -C "$here" juru_frame_probe.mixins.json
