#!/bin/bash
# Builds Plain.apk with the Android command-line tools (no Gradle needed).
set -euo pipefail
cd "$(dirname "$0")"
export JAVA_HOME="${JAVA_HOME:-$(brew --prefix openjdk@17)/libexec/openjdk.jdk/Contents/Home}"
export PATH="$JAVA_HOME/bin:$PATH"
SDK=/opt/homebrew/share/android-commandlinetools
BT=$SDK/build-tools/35.0.0; JAR=$SDK/platforms/android-34/android.jar
OUT=$(mktemp -d); trap 'rm -rf "$OUT"' EXIT
mkdir "$OUT/test" "$OUT/classes" "$OUT/dex"
javac -d "$OUT/test" src/local/plain/Limit.java src/local/plain/Steps.java src/local/plain/Strict.java test/local/plain/Check.java
java -cp "$OUT/test" local.plain.Check
"$BT/aapt2" compile --dir res -o "$OUT/res.zip"
"$BT/aapt2" link -I "$JAR" --manifest AndroidManifest.xml -o "$OUT/app.apk" "$OUT/res.zip"
javac -Xlint:all,-options -source 11 -target 11 -classpath "$JAR" -d "$OUT/classes" src/local/plain/*.java
"$BT/d8" --release --min-api 29 --lib "$JAR" --output "$OUT/dex" "$OUT"/classes/local/plain/*.class
(cd "$OUT/dex" && zip -q "$OUT/app.apk" classes.dex)
"$BT/zipalign" -f 4 "$OUT/app.apk" "$OUT/aligned.apk"
# Keep this key: updates install over the old app only when signed with the same one.
[ -f signing.keystore ] || keytool -genkeypair -keystore signing.keystore -storepass android -keypass android \
  -alias app -keyalg RSA -keysize 2048 -validity 10000 -dname "CN=Plain" 2>/dev/null
"$BT/apksigner" sign --ks signing.keystore --ks-pass pass:android --out Plain.apk "$OUT/aligned.apk"
rm -f Plain.apk.idsig
"$BT/apksigner" verify Plain.apk && echo "Built $(pwd)/Plain.apk"
