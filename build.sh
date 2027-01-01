#!/bin/bash
# Builds Plain with the Android command-line tools (no Gradle needed). Works on a Mac or Linux.
#   ./build.sh           Plain.apk, the real app
#   ./build.sh preview   Plain-preview.apk, which installs next to the real one so you can try changes safely
set -euo pipefail
cd "$(dirname "$0")"
if [ -z "${JAVA_HOME:-}" ] && command -v brew >/dev/null; then export JAVA_HOME="$(brew --prefix openjdk@17)/libexec/openjdk.jdk/Contents/Home"; fi
[ -z "${JAVA_HOME:-}" ] || export PATH="$JAVA_HOME/bin:$PATH"
SDK="${ANDROID_HOME:-/opt/homebrew/share/android-commandlinetools}"
BT=$SDK/build-tools/35.0.0; JAR=$SDK/platforms/android-34/android.jar
[ -e "$JAR" ] || { echo "No Android platform at $JAR. Set ANDROID_HOME to your Android SDK."; exit 1; }
OUT=$(mktemp -d); trap 'rm -rf "$OUT"' EXIT
mkdir "$OUT/test" "$OUT/classes" "$OUT/dex"
NAME=Plain; LINK=(); cp AndroidManifest.xml "$OUT/"
if [ "${1:-}" = preview ]; then
  NAME=Plain-preview; LINK=(--rename-manifest-package local.plain.preview)
  sed 's/label="Plain"/label="Plain preview"/; s/label="Plain settings"/label="Plain preview"/; s/label="Plain: /label="Plain preview: /' AndroidManifest.xml > "$OUT/AndroidManifest.xml"
fi

# The rules are plain Java with no Android in them, so they are checked here on every build.
javac -d "$OUT/test" src/local/plain/rules/*.java test/local/plain/rules/Check.java
java -cp "$OUT/test" local.plain.rules.Check

"$BT/aapt2" compile --dir res -o "$OUT/res.zip"
"$BT/aapt2" link -I "$JAR" --manifest "$OUT/AndroidManifest.xml" -A assets ${LINK[@]+"${LINK[@]}"} -o "$OUT/app.apk" "$OUT/res.zip"
javac -Xlint:all,-options,-deprecation -source 11 -target 11 -classpath "$JAR" -d "$OUT/classes" $(find src -name '*.java')
"$BT/d8" --release --min-api 29 --lib "$JAR" --output "$OUT/dex" $(find "$OUT/classes" -name '*.class')
(cd "$OUT/dex" && zip -q "$OUT/app.apk" classes.dex)
"$BT/zipalign" -f 4 "$OUT/app.apk" "$OUT/aligned.apk"
# Keep this key: updates install over the old app only when signed with the same one.
[ -f signing.keystore ] || keytool -genkeypair -keystore signing.keystore -storepass android -keypass android \
  -alias app -keyalg RSA -keysize 2048 -validity 10000 -dname "CN=Plain" 2>/dev/null
"$BT/apksigner" sign --ks signing.keystore --ks-pass pass:android --out "$NAME.apk" "$OUT/aligned.apk"
rm -f "$NAME.apk.idsig"
"$BT/apksigner" verify "$NAME.apk" && echo "Built $(pwd)/$NAME.apk"
