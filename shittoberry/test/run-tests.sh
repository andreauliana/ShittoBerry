#!/bin/sh
# Desktop test of the DSP engine. Needs: javac (8+), python3 + numpy.
set -e
cd "$(dirname "$0")/.."
rm -rf build/classes build/wav build/mid
mkdir -p build/classes build/wav build/mid
javac --release 8 -Xlint:all -d build/classes src/sg/Synth.java src/sg/Tones.java test/RenderDemo.java test/TonesDemo.java
java -cp build/classes RenderDemo build/wav
python3 test/analyze.py build/wav
java -cp build/classes TonesDemo build/mid
python3 test/check_midi.py build/mid
