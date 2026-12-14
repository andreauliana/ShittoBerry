#!/bin/sh
# Desktop test of the DSP engine. Needs: javac (8+), python3 + numpy.
set -e
cd "$(dirname "$0")/.."
rm -rf build/classes build/wav
mkdir -p build/classes build/wav
javac --release 8 -Xlint:all -d build/classes src/sg/Synth.java test/RenderDemo.java
java -cp build/classes RenderDemo build/wav
python3 test/analyze.py build/wav
