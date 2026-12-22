set -eu
T=${TOOLS:-sdk/android-15}
A=${PLATFORM:-sdk/android-35/android.jar}
rm -rf build/pilot/classes build/pilot/dex
mkdir -p build/pilot/classes build/pilot/dex
"$T/aapt2" compile --dir res -o build/pilot/res.zip
"$T/aapt2" link -I "$A" --manifest pilot/AndroidManifest.xml -o build/pilot/base.apk build/pilot/res.zip
java -m jdk.compiler/com.sun.tools.javac.Main -source 8 -target 8 -bootclasspath "$T/core-lambda-stubs.jar:$A" -d build/pilot/classes probe/Main.java probe/Probe.java probe/History.java probe/Simulation.java pilot/Pilot.java pilot/Stationary.java pilot/Transmission.java pilot/Values.java pilot/Live.java pilot/Results.java
"$T/d8" --min-api 26 --lib "$A" --output build/pilot/dex build/pilot/classes/garage/lexcontrol/probe/*.class
zip -qj build/pilot/base.apk build/pilot/dex/classes.dex
"$T/zipalign" -f 4 build/pilot/base.apk build/pilot/aligned.apk
if [ ! -f build/pilot/test.p12 ];then
 keytool -genkeypair -keystore build/pilot/test.p12 -alias test -storepass android -keypass android -keyalg RSA -keysize 2048 -validity 3650 -dname "CN=Lexus Control Local Test" 
fi
"$T/apksigner" sign --ks build/pilot/test.p12 --ks-pass pass:android --out build/pilot/RX-Control-Pilot.apk build/pilot/aligned.apk
"$T/apksigner" verify --verbose build/pilot/RX-Control-Pilot.apk
"$T/aapt2" dump permissions build/pilot/RX-Control-Pilot.apk >build/pilot/permissions.txt
cat build/pilot/permissions.txt
sha256sum build/pilot/RX-Control-Pilot.apk
