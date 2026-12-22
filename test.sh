#!/bin/sh
set -eu
mkdir -p build/tests
java -m jdk.compiler/com.sun.tools.javac.Main -encoding UTF-8 -d build/tests src/VehicleProfile.java src/PidDecoder.java src/DiagnosticSession.java src/Safe.java src/Demo.java src/Guide.java src/Journal.java src/Scan.java tests/DecoderTest.java tests/SessionTest.java tests/GuideTest.java tests/ScanTest.java
java -cp build/tests garage.lexcontrol.reader.DecoderTest
java -cp build/tests garage.lexcontrol.reader.SessionTest
java -cp build/tests garage.lexcontrol.reader.GuideTest
java -cp build/tests garage.lexcontrol.reader.ScanTest
java -m jdk.compiler/com.sun.tools.javac.Main -encoding UTF-8 -d build/tests probe/Probe.java probe/History.java probe/Simulation.java probe/ProbeTest.java probe/HistoryTest.java
java -cp build/tests garage.lexcontrol.probe.ProbeTest
java -cp build/tests garage.lexcontrol.probe.HistoryTest
java -m jdk.compiler/com.sun.tools.javac.Main -encoding UTF-8 -cp build/tests -d build/tests pilot/Stationary.java pilot/Transmission.java pilot/Values.java pilot/Live.java pilot/Results.java pilot/StationaryTest.java pilot/LiveTest.java
java -cp build/tests garage.lexcontrol.probe.StationaryTest
java -cp build/tests garage.lexcontrol.probe.LiveTest
