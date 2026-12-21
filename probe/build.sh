set -eu
T=${TOOLS:-sdk/android-15}
A=${PLATFORM:-sdk/android-35/android.jar}
rm -rf build/probe/classes build/probe/dex
mkdir -p build/probe/classes build/probe/dex
"$T/aapt2" compile --dir res -o build/probe/res.zip
"$T/aapt2" link -I "$A" --manifest probe/AndroidManifest.xml -o build/probe/base.apk build/probe/res.zip
java -m jdk.compiler/com.sun.tools.javac.Main -source 8 -target 8 -bootclasspath "$T/core-lambda-stubs.jar:$A" -d build/probe/classes probe/Main.java probe/Probe.java probe/History.java probe/Simulation.java
"$T/d8" --min-api 26 --lib "$A" --output build/probe/dex build/probe/classes/garage/lexcontrol/probe/*.class
zip -qj build/probe/base.apk build/probe/dex/classes.dex
"$T/zipalign" -f 4 build/probe/base.apk build/probe/aligned.apk
if [ ! -f build/probe/test.p12 ];then
 keytool -genkeypair -keystore build/probe/test.p12 -alias test -storepass android -keypass android -keyalg RSA -keysize 2048 -validity 3650 -dname "CN=Lexus Control Local Test" 
fi
"$T/apksigner" sign --ks build/probe/test.p12 --ks-pass pass:android --out build/probe/RX-Adapter-Test.apk build/probe/aligned.apk
"$T/apksigner" verify --verbose build/probe/RX-Adapter-Test.apk
"$T/aapt2" dump permissions build/probe/RX-Adapter-Test.apk >build/probe/permissions.txt
cat build/probe/permissions.txt
sha256sum build/probe/RX-Adapter-Test.apk
