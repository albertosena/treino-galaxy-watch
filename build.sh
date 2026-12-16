#!/usr/bin/env bash
# Compila o Treino.apk sem Gradle: aapt2 + javac + d8 + zipalign + apksigner.
# Toolchain esperado em ~/workspace/tools (JDK 17 + Android SDK 34).
set -euo pipefail

cd "$(dirname "$0")"
PROJECT="$PWD"

export JAVA_HOME="${JAVA_HOME:-$HOME/workspace/tools/jdk17}"
SDK="${ANDROID_SDK_ROOT:-$HOME/workspace/tools/android-sdk}"
BT="$SDK/build-tools/34.0.0"
ANDROID_JAR="$SDK/platforms/android-34/android.jar"
export PATH="$JAVA_HOME/bin:$BT:$PATH"

BUILD="$PROJECT/build"
rm -rf "$BUILD"
mkdir -p "$BUILD/gen" "$BUILD/classes" "$BUILD/dex"

echo "==> assets do relógio (seed, sem as imagens do celular)"
mkdir -p "$BUILD/assets-stage/fotos"
cp "$PROJECT/phone/assets/seed-maquinas.json" "$BUILD/assets-stage/"
cp "$PROJECT/phone/assets/fotos/LEIA-ME.txt" "$BUILD/assets-stage/fotos/" 2>/dev/null || true

echo "==> aapt2 compile (recursos)"
"$BT/aapt2" compile --dir res -o "$BUILD/res.zip"

echo "==> aapt2 link (manifest + recursos)"
"$BT/aapt2" link -o "$BUILD/unsigned.apk" \
    -I "$ANDROID_JAR" \
    --manifest AndroidManifest.xml \
    --java "$BUILD/gen" \
    -A "$BUILD/assets-stage" \
    "$BUILD/res.zip"

echo "==> javac"
find src "$BUILD/gen" -name '*.java' > "$BUILD/sources.txt"
javac -source 8 -target 8 -encoding UTF-8 \
    -bootclasspath "$ANDROID_JAR" \
    -d "$BUILD/classes" \
    @"$BUILD/sources.txt"

echo "==> d8 (classes -> dex)"
# shellcheck disable=SC2046
"$BT/d8" --lib "$ANDROID_JAR" --min-api 30 --output "$BUILD/dex" \
    $(find "$BUILD/classes" -name '*.class')

echo "==> inserindo classes.dex no APK"
python3 - "$BUILD/unsigned.apk" "$BUILD/dex/classes.dex" <<'PY'
import sys, zipfile
apk, dex = sys.argv[1], sys.argv[2]
with zipfile.ZipFile(apk, "a", zipfile.ZIP_DEFLATED) as z:
    z.write(dex, "classes.dex")
PY

echo "==> zipalign"
"$BT/zipalign" -f -p 4 "$BUILD/unsigned.apk" "$BUILD/aligned.apk"

KEYSTORE="$PROJECT/debug.keystore"
if [ ! -f "$KEYSTORE" ]; then
    echo "==> gerando keystore de debug"
    keytool -genkeypair -v \
        -keystore "$KEYSTORE" \
        -storepass android -keypass android \
        -alias androiddebugkey \
        -keyalg RSA -keysize 2048 -validity 10000 \
        -dname "CN=Android Debug,O=Android,C=BR" >/dev/null
fi

echo "==> apksigner"
"$BT/apksigner" sign \
    --ks "$KEYSTORE" \
    --ks-pass pass:android \
    --key-pass pass:android \
    --out "$PROJECT/Treino.apk" \
    "$BUILD/aligned.apk"

echo "==> verificando assinatura"
"$BT/apksigner" verify --verbose "$PROJECT/Treino.apk"

echo "OK: $PROJECT/Treino.apk"
ls -lh "$PROJECT/Treino.apk"

# Cópia com versão no nome (pedido do Alberto: não renomear na mão)
VC=$(grep -o 'android:versionCode="[0-9]*"' "$PROJECT/AndroidManifest.xml" | grep -o '[0-9]*')
cp "$PROJECT/Treino.apk" "$PROJECT/Treino-relogio-v$VC.apk"
echo "OK: $PROJECT/Treino-relogio-v$VC.apk"
