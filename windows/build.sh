#!/bin/bash
set -eu
cd "$(dirname "$0")"
mkdir -p classes
cp=$(printf '%s:' lib/*.jar)
if [ -n "${ECJ:-}" ]; then
 java -jar "$ECJ" -17 -proc:none -classpath "$cp" -d classes src/*.java
else
 javac --release 17 -encoding UTF-8 -cp "lib/*" -d classes src/*.java
fi
