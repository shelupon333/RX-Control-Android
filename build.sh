set -eu
T=${TOOLS:-sdk/android-15}
A=${PLATFORM:-sdk/android-35/android.jar}
rm -rf build/classes build/dex
mkdir -p build/classes build/dex
"$T/aapt2" compile --dir res -o build/res.zip
"$T/aapt2" link -I "$A" --manifest AndroidManifest.xml -o build/base.apk build/res.zip
java -m jdk.compiler/com.sun.tools.javac.Main -source 8 -target 8 -bootclasspath "$T/core-lambda-stubs.jar:$A" -d build/classes src/Main.java src/Demo.java src/Guide.java src/Journal.java src/Scan.java src/VehicleProfile.java src/PidDecoder.java
"$T/d8" --min-api 26 --lib "$A" --output build/dex build/classes/garage/lexcontrol/reader/*.class
zip -qj build/base.apk build/dex/classes.dex
"$T/zipalign" -f 4 build/base.apk build/aligned.apk
if [ ! -f build/test.p12 ];then
 keytool -genkeypair -keystore build/test.p12 -alias test -storepass android -keypass android -keyalg RSA -keysize 2048 -validity 3650 -dname "CN=Lexus Control Local Test" 
fi
"$T/apksigner" sign --ks build/test.p12 --ks-pass pass:android --out build/LexusControl.apk build/aligned.apk
"$T/apksigner" verify --verbose build/LexusControl.apk
"$T/aapt2" dump permissions build/LexusControl.apk >build/permissions.txt
if grep -q 'uses-permission' build/permissions.txt; then
 echo "Unexpected permission in offline demo" >&2
 exit 1
fi
sha256sum build/LexusControl.apk
