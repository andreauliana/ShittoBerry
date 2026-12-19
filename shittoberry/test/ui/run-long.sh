#!/bin/sh
# Long run of the real app on the desktop: sh test/ui/run-long.sh [seconds per phase, default 300 = 30 min]
set -e
cd "$(dirname "$0")/../.."
rm -rf build/ui-long && mkdir -p build/ui-long
javac -source 8 -target 8 -nowarn -d build/ui-long -sourcepath test/ui/stubs:src $(ls src/sg/*.java | grep -v "Battery\|Light") test/ui/LongRun.java
java -Djava.awt.headless=true -cp build/ui-long LongRun ${1:-300}
