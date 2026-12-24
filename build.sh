#!/usr/bin/env bash
# Tu Libro Flow — compila el APK firmado sin Gradle (javac + aapt2 + d8).
# Requiere JDK 17 (JAVA_HOME) y Android SDK 35 (ANDROID_HOME).
# Firma consistente por variables de entorno (nunca en el repo):
#   TLF_KEYSTORE_FILE, TLF_KEYSTORE_PASSWORD, TLF_KEY_ALIAS, TLF_KEY_PASSWORD
set -euo pipefail
cd "$(dirname "$0")"
ROOT="$PWD"
WORK="${WORK:-$ROOT/.build}"
mkdir -p "$WORK/classes" "$WORK/gen"
export PATH="$JAVA_HOME/bin:$PATH"
BT="$ANDROID_HOME/build-tools/35.0.0"
PLATFORM="$ANDROID_HOME/platforms/android-35/android.jar"

"$BT/aapt2" compile --dir app/src/main/res -o "$WORK/res.zip"
"$BT/aapt2" link -o "$WORK/unsigned.apk" -I "$PLATFORM" -A app/src/main/assets \
  --manifest app/src/main/AndroidManifest.xml "$WORK/res.zip" \
  --java "$WORK/gen" --min-sdk-version 24 --target-sdk-version 35 \
  --version-code 15 --version-name 1.6.0

find app/src/main/java "$WORK/gen" -name '*.java' > "$WORK/sources.txt"
javac -encoding UTF-8 -source 17 -target 17 -cp "$PLATFORM:app/libs/junrar-8.1.2.jar:app/libs/slf4j-api-2.0.17.jar" -d "$WORK/classes" @"$WORK/sources.txt"
"$BT/d8" --release --lib "$PLATFORM" --min-api 24 --output "$WORK" $(find "$WORK/classes" -name '*.class') app/libs/junrar-8.1.2.jar app/libs/slf4j-api-2.0.17.jar

cp "$WORK/unsigned.apk" "$WORK/unaligned.apk"
cd "$WORK"
zip -q unaligned.apk classes.dex
# -P 16: alineación de página de 16 KB (sin .so propios, queda listo igual).
"$BT/zipalign" -f -P 16 4 unaligned.apk aligned.apk
"$BT/apksigner" sign \
  --ks "$TLF_KEYSTORE_FILE" \
  --ks-pass "pass:$TLF_KEYSTORE_PASSWORD" \
  --ks-key-alias "${TLF_KEY_ALIAS:-tulibroflow}" \
  --key-pass "pass:$TLF_KEY_PASSWORD" \
  --out "$ROOT/Tu-Libro-Flow-v1.6.0.apk" aligned.apk
"$BT/apksigner" verify --print-certs "$ROOT/Tu-Libro-Flow-v1.6.0.apk" | grep -E "DN:|SHA-256"
ls -l "$ROOT/Tu-Libro-Flow-v1.6.0.apk"
