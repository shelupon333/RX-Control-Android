#!/bin/sh
set -eu
mkdir -p build/tests
javac -encoding UTF-8 -d build/tests src/VehicleProfile.java src/PidDecoder.java src/DiagnosticSession.java src/Safe.java tests/DecoderTest.java tests/SessionTest.java
java -cp build/tests garage.lexcontrol.reader.DecoderTest
java -cp build/tests garage.lexcontrol.reader.SessionTest
