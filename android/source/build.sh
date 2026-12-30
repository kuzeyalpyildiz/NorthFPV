#!/usr/bin/env bash
# Build with Android SDK 35 and Java 17+ or ECJ 3.48.
set -euo pipefail
cd "$(dirname "$0")"
: "${ANDROID_HOME:?Set ANDROID_HOME to the Android SDK directory}"
BT="${BUILD_TOOLS:-$ANDROID_HOME/build-tools/35.0.0}"
API="$ANDROID_HOME/platforms/android-35/android.jar"
API="${ANDROID_JAR:-$API}"
d="$(mktemp -d)"
trap 'rm -rf "$d"' EXIT
mkdir -p "$d/classes" "$d/dex"
if [ -n "${ECJ:-}" ]; then
    java -jar "$ECJ" -1.8 -proc:none -classpath "$API" -d "$d/classes" src/studio/north/fpv/*.java
else
    javac -encoding UTF-8 -source 8 -target 8 -classpath "$API" -d "$d/classes" src/studio/north/fpv/*.java
fi
"$BT/d8" --min-api 26 --lib "$API" --output "$d/dex" "$d/classes/studio/north/fpv/"*.class
"$BT/aapt2" compile --dir res -o "$d/res.zip"
"$BT/aapt2" link -I "$API" --manifest AndroidManifest.xml -A assets -o "$d/app.apk" "$d/res.zip"
zip -qj "$d/app.apk" "$d/dex/classes.dex"
(cd native && zip -qr "$d/app.apk" lib)
"$BT/zipalign" -f 4 "$d/app.apk" "$d/aligned.apk"
KEY="${SIGNING_KEY:-$HOME/.northfpv/build.jks}"
if [ ! -f "$KEY" ]; then
    mkdir -p "$(dirname "$KEY")"
    keytool -genkeypair -alias northfpv -keyalg RSA -keysize 3072 -validity 9000 -dname "CN=North FPV local build" -keystore "$KEY" -storepass:env BUILD_PASSWORD -keypass:env BUILD_PASSWORD
fi
"$BT/apksigner" sign --ks "$KEY" --ks-pass env:BUILD_PASSWORD --out NorthFPV-hotfix.apk "$d/aligned.apk"
"$BT/apksigner" verify --verbose NorthFPV-hotfix.apk
"$BT/zipalign" -c 4 NorthFPV-hotfix.apk
