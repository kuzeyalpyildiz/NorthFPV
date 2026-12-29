#!/usr/bin/env bash
# Desktop JVM checks for controller input, dynamics, geometry and world traversal.
set -euo pipefail
cd "$(dirname "$0")"
out="$(mktemp -d)"
trap 'rm -rf "$out"' EXIT
base=src/studio/north/fpv
files=("$base"/{Atlas,Mesh,Scenery,Freestyle,Dynamics,RadioChannels,SwitchBank,MenuFit,Hangar,Session}.java tests/*.java)
if [ -n "${ECJ:-}" ]; then
    java -jar "$ECJ" -1.8 -proc:none -d "$out" "${files[@]}"
else
    javac -encoding UTF-8 -d "$out" "${files[@]}"
fi
for test in LayoutTest ChannelTest SwitchBankTest RadioTest BleTest NamedTest CustomTest WorkshopTest StressTest RaceTest DynamicsTest WorldTest World3Test FreestyleTest; do
    java -cp "$out" studio.north.fpv."$test"
done
