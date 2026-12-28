#!/usr/bin/env bash
# Compila o APK da Locadora sem Gradle/AndroidX: aapt2 + javac + d8 + zipalign + apksigner.
# Uso local:  ./build.sh            (usa tools/ se existir)
# Uso no CI:  JAVA_HOME e ANDROID_SDK_ROOT definidos pelo ambiente (GitHub Actions).
set -euo pipefail
cd "$(dirname "$0")"

if [ -d tools/jdk ]; then export JAVA_HOME="$PWD/tools/jdk"; fi
if [ -d tools/android-sdk ]; then export ANDROID_SDK_ROOT="$PWD/tools/android-sdk"; fi
: "${JAVA_HOME:?JAVA_HOME não definido}"
: "${ANDROID_SDK_ROOT:?ANDROID_SDK_ROOT não definido}"

BT="$(ls -d "$ANDROID_SDK_ROOT"/build-tools/*/ | sort -V | tail -1)"
PLATFORM="$(ls -d "$ANDROID_SDK_ROOT"/platforms/android-*/ | sort -V | tail -1)"
ANDROID_JAR="${PLATFORM}android.jar"
export PATH="$JAVA_HOME/bin:$PATH"

VERSION_NAME="${VERSION_NAME:-1.4.1}"
OUT="dist/locadora-${VERSION_NAME}.apk"
mkdir -p build/gen build/classes build/dex dist

if [ ! -f app/res/mipmap-xxxhdpi/ic_launcher.png ]; then
  python3 tools-src/gerar-icones.py app/res
fi
if [ ! -f app/assets/assistidos.json ]; then
  echo '{"titulos":[]}' > app/assets/assistidos.json
fi

echo "== aapt2 compile/link =="
"$BT/aapt2" compile --dir app/res -o build/res.zip
"$BT/aapt2" link -o build/unsigned.apk \
  -I "$ANDROID_JAR" \
  --manifest app/AndroidManifest.xml \
  -A app/assets \
  --java build/gen \
  build/res.zip

echo "== javac =="
find app/java build/gen -name '*.java' > build/sources.txt
javac -encoding UTF-8 -source 8 -target 8 -bootclasspath "$ANDROID_JAR" \
  -d build/classes @build/sources.txt

echo "== d8 =="
"$BT/d8" --lib "$ANDROID_JAR" --min-api 26 --output build/dex \
  $(find build/classes -name '*.class')

echo "== empacotar dex =="
cp build/unsigned.apk build/with-dex.apk
(cd build/dex && zip -q ../with-dex.apk classes.dex)

echo "== zipalign + assinar =="
"$BT/zipalign" -f 4 build/with-dex.apk build/aligned.apk
# Assinatura: no CI vem dos secrets; localmente, do keystore persistente.
KS="${KEYSTORE_PATH:-keystore/locadora.keystore}"
if [ -n "${KEYSTORE_PASSWORD:-}" ]; then
  KS_PASS="$KEYSTORE_PASSWORD"; KEY_PASS="${KEY_PASSWORD:-$KEYSTORE_PASSWORD}"
else
  KS_PASS="$(cat keystore/senha.txt)"; KEY_PASS="$KS_PASS"
fi
"$BT/apksigner" sign --ks "$KS" --ks-key-alias locadora \
  --ks-pass "pass:$KS_PASS" --key-pass "pass:$KEY_PASS" \
  --out "$OUT" build/aligned.apk

echo "== verificar =="
"$BT/apksigner" verify --verbose "$OUT" | head -5
"$BT/aapt2" dump badging "$OUT" | head -8
ls -la "$OUT"
echo "OK: $OUT"
