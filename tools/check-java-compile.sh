#!/bin/sh
# Optional, needs a JDK (javac) but NOT the Android SDK. Compiles every Java file and prints only the error kinds that are
# real source mistakes (duplicates / syntax). Missing-Android-class errors are expected without the SDK and are ignored here.
# A real build (./gradlew assembleRelease) is still the only proof that the app compiles.
cd "$(dirname "$0")/.." || exit 2
out=$(mktemp -d)
javac -proc:none -Xmaxerrs 100000 -d "$out" $(find app/src/main/java -name '*.java') 2>&1 \
  | grep -E "error:" | grep -E "duplicate case label|already defined|duplicate class|illegal start|expected|unclosed|reached end of file|not a statement|orphaned|unreachable" 
status=$?
rm -rf "$out"
if [ $status -eq 0 ]; then echo "FAILED: see above"; exit 1; fi
echo "OK: javac found no duplicate / syntax errors (Android-class errors ignored)"
