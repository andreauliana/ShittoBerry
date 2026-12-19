#!/bin/sh
# Running check of the real app on the desktop: SynthScreen with stand-in RIM / MMAPI / RMS classes
# (test/ui/stubs), keys pressed one by one, players and memory recorded. Needs javac 8+.
set -e
cd "$(dirname "$0")/../.."
rm -rf build/ui && mkdir -p build/ui
javac -source 8 -target 8 -nowarn -d build/ui -sourcepath test/ui/stubs:src $(ls src/sg/*.java | grep -v "Battery\|Light") test/ui/UiCheck.java
java -Djava.awt.headless=true -cp build/ui UiCheck
