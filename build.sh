#!/bin/bash
# Needs (Ubuntu 24.04): openjdk aapt apksigner zipalign dalvik-exchange libandroid-23-java android-framework-res
set -euo pipefail
cd "$(dirname "$0")"; rm -rf build; mkdir -p build/{gen,stubs,classes}
J=/usr/lib/android-sdk/platforms/android-23/android.jar; R=/usr/share/android-framework-res/framework-res.apk
aapt package -f -M AndroidManifest.xml -S res -I $R -J build/gen -0 arsc -F build/u.apk
O="-nowarn -encoding UTF-8 -source 8 -target 8"
javac $O -bootclasspath $J -d build/stubs $(find stubs -name '*.java')
javac $O -bootclasspath build/stubs:$J -d build/classes $(find src build/gen -name '*.java')
dalvik-exchange --dex --min-sdk-version=26 --output=build/classes.dex build/classes
(cd build && aapt add -f u.apk classes.dex >/dev/null)
zipalign -f 4 build/u.apk build/a.apk
[ -f signing.env ] && . ./signing.env
export KS_PASS="${KS_PASS:?Set KS_PASS or put it in signing.env}"
[ -f thirdeye.keystore ] || keytool -genkeypair -keystore thirdeye.keystore -storepass "$KS_PASS" -keypass "$KS_PASS" -alias thirdeye -keyalg RSA -keysize 2048 -validity 10000 -dname "CN=Third Eye"
apksigner sign --ks thirdeye.keystore --ks-pass env:KS_PASS --out build/ThirdEye.apk build/a.apk
apksigner verify -v --min-sdk-version 26 build/ThirdEye.apk | head -5
