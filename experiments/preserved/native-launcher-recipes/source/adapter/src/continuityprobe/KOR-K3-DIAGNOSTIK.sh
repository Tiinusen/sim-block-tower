#!/usr/bin/env bash
# Linux/JDK21+, diagnostic-only. Never starts Minecraft or activates G-U0.
set -euo pipefail
cd "$(dirname "$0")/../../.."
build=$(mktemp -d)
trap 'rm -rf "$build"' EXIT
find src -name '*.java' > "$build/sources"
javac --release 21 -d "$build" @"$build/sources"
p=adapter/src/continuityprobe
javac --release 21 -cp "$build" -d "$build" "$p"/java/com/simblocktower/k3/{MutationEpoch,CellMutationWatch,RegionContinuity,OccurrenceObservation,ObservedRentInputs,RejoinMutationTrace,IndependentBatch}.java $(find "$p/test" -name '*.java')
for suite in com.simblocktower.k3.ContinuityModelCheck com.simblocktower.foundation.OccurrenceEconomyCheck com.simblocktower.k3.RejoinTraceCheck com.simblocktower.k3.IndependentBatchCheck; do
  java -cp "$build" "$suite"
done
