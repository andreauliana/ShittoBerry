#!/bin/sh
# Desktop test of the DSP engine. Needs: javac (8+), python3 + numpy.
set -e
cd "$(dirname "$0")/.."
rm -rf build/classes build/wav build/mid
mkdir -p build/classes build/wav build/mid
javac --release 8 -Xlint:all -d build/classes src/sg/Synth.java src/sg/Tones.java src/sg/Gen.java test/RenderDemo.java test/TonesDemo.java test/GenDemo.java test/CpuDemo.java test/SeqDemo.java
java -cp build/classes RenderDemo build/wav
python3 test/analyze.py build/wav
java -cp build/classes TonesDemo build/mid
python3 test/check_midi.py build/mid
java -cp build/classes GenDemo build/wav
java -cp build/classes CpuDemo
java -cp build/classes SeqDemo
