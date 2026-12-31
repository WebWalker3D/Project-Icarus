#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
temp=$(mktemp -d)
trap 'rm -rf "$temp"' EXIT
src=app/java/de/mini4k/bruecke
java -m jdk.compiler/com.sun.tools.javac.Main -source 8 -target 8 -Xlint:-options -d "$temp" \
    "$src"/{Observation,ObservationBridge,BildTeiler,TsPacker,Steuerung,Notfall,Duml,Plan,Gimbal,Reserve,Freigabe,Flieger,Wache,MissionVideo}.java tests/BridgeTest.java tests/Regression.java
java -ea -cp "$temp" de.mini4k.bruecke.Regression
python3 tests/check.py "$temp"
