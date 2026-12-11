#!/bin/bash
# Builds build/app-release.apk (and build/app-release.aab when bundletool is present)
# with the plain SDK tools, no Gradle.
#
# Signing: uses $KEYSTORE (default ~/.android/soundbar-keep-awake-upload.jks, password in
# the .pass file next to it, alias "upload"). Without it, falls back to the standard
# Android debug key (~/.android/debug.keystore, created if missing), which is fine for
# installing your own build.
set -euo pipefail
cd "$(dirname "$0")"
SDK=${ANDROID_HOME:-$HOME/Android/Sdk}
BT=$SDK/build-tools/${BUILD_TOOLS:-37.0.0}
JAR=$SDK/platforms/${PLATFORM:-android-36}/android.jar
BUNDLETOOL=${BUNDLETOOL:-$HOME/Android/bundletool.jar}
KS=${KEYSTORE:-$HOME/.android/soundbar-keep-awake-upload.jks}

if [ -f "$KS" ]; then
  PASS=$(cat "${KS%.jks}.pass")
  ALIAS=upload
else
  KS=$HOME/.android/debug.keystore
  PASS=android
  ALIAS=androiddebugkey
  if [ ! -f "$KS" ]; then
    mkdir -p "$HOME/.android"
    keytool -genkeypair -keystore "$KS" -storepass "$PASS" -keypass "$PASS" -alias "$ALIAS" \
      -keyalg RSA -keysize 2048 -validity 10000 -dname "CN=Android Debug,O=Android,C=US" >/dev/null
  fi
  echo "note: upload key not found, signing with the debug key"
fi

rm -rf build && mkdir -p build/classes build/dex build/gen
"$BT/aapt2" compile --dir res -o build/res.zip

# --- APK (binary resources) -------------------------------------------------
"$BT/aapt2" link -I "$JAR" --manifest AndroidManifest.xml --java build/gen \
  -o build/unsigned.apk build/res.zip
javac --release 17 -Xlint:-options -classpath "$JAR" -d build/classes \
  $(find src build/gen -name '*.java')
"$BT/d8" --release --min-api 29 --lib "$JAR" --output build/dex \
  $(find build/classes -name '*.class')
python3 - <<'PY'
import zipfile
zipfile.ZipFile('build/unsigned.apk', 'a', zipfile.ZIP_DEFLATED).write('build/dex/classes.dex', 'classes.dex')
PY
"$BT/zipalign" -f -p 4 build/unsigned.apk build/aligned.apk
"$BT/apksigner" sign --ks "$KS" --ks-pass "pass:$PASS" --key-pass "pass:$PASS" \
  --ks-key-alias "$ALIAS" --out build/app-release.apk build/aligned.apk
echo "built: build/app-release.apk"

# --- AAB (proto resources -> bundletool), only needed for Google Play ---------
[ -f "$BUNDLETOOL" ] || exit 0
"$BT/aapt2" link --proto-format -I "$JAR" --manifest AndroidManifest.xml \
  -o build/proto.apk build/res.zip
python3 - <<'PY'
import zipfile
src = zipfile.ZipFile('build/proto.apk')
out = zipfile.ZipFile('build/base.zip', 'w', zipfile.ZIP_DEFLATED)
for n in src.namelist():
    data = src.read(n)
    if n == 'AndroidManifest.xml': n = 'manifest/AndroidManifest.xml'
    out.writestr(n, data)
out.write('build/dex/classes.dex', 'dex/classes.dex')
out.close()
PY
java -jar "$BUNDLETOOL" build-bundle --modules=build/base.zip --output=build/app-release.aab
jarsigner -keystore "$KS" -storepass "$PASS" -keypass "$PASS" \
  -sigalg SHA256withRSA -digestalg SHA-256 build/app-release.aab "$ALIAS" >/dev/null
echo "built: build/app-release.aab"
