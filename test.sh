#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
mkdir -p build/tests
javac --release 8 -d build/tests src/Policy.java tests/PolicyTest.java
java -ea -cp build/tests dev.naycoma.homeassistfix.PolicyTest
