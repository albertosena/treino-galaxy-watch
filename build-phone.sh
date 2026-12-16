#!/usr/bin/env bash
# Compila o Treino-celular.apk (app companheiro do celular) sem Gradle:
# aapt2 + javac + d8 + zipalign + apksigner, igual ao build.sh do relógio.
# Toolchain esperado em ~/workspace/tools (JDK 17 + Android SDK 34).
# Não altera nada do app do relógio: usa phone/ + cópias das classes puras
# de src/ (ExportData, Stats, Features, BtProtocol, Advanced, PinLock e
# Registry — cadastro de máquinas/grupos, v134). Os assets do celular
# (phone/assets: seed-maquinas.json e fotos/) entram no APK via aapt2 -A.
set -euo pipefail

cd "$(dirname "$0")"
PROJECT="$PWD"
PHONE="$PROJECT/phone"

export JAVA_HOME="${JAVA_HOME:-$HOME/workspace/tools/jdk17}"
SDK="${ANDROID_SDK_ROOT:-$HOME/workspace/tools/android-sdk}"
BT="$SDK/build-tools/34.0.0"
ANDROID_JAR="$SDK/platforms/android-34/android.jar"
export PATH="$JAVA_HOME/bin:$BT:$PATH"

BUILD="$PROJECT/build-phone"
rm -rf "$BUILD"
mkdir -p "$BUILD/gen" "$BUILD/classes" "$BUILD/dex" \
    "$BUILD/copias/com/alberto/treinocalc"

echo "==> copiando classes puras do relógio (ExportData, Stats, Features, Registry, ...)"
for pure in ExportData Stats Features BtProtocol Advanced PinLock Registry; do
    if [ -f "$PROJECT/src/com/alberto/treinocalc/$pure.java" ]; then
        cp "$PROJECT/src/com/alberto/treinocalc/$pure.java" \
           "$BUILD/copias/com/alberto/treinocalc/"
    fi
done

echo "==> aapt2 compile (recursos do celular)"
"$BT/aapt2" compile --dir "$PHONE/res" -o "$BUILD/res.zip"

echo "==> aapt2 link (manifest + recursos + assets)"
ASSETS_ARGS=()
if [ -d "$PHONE/assets" ]; then
    ASSETS_ARGS=(-A "$PHONE/assets")
fi
"$BT/aapt2" link -o "$BUILD/unsigned.apk" \
    -I "$ANDROID_JAR" \
    --manifest "$PHONE/AndroidManifest.xml" \
    --java "$BUILD/gen" \
    "${ASSETS_ARGS[@]}" \
    "$BUILD/res.zip"

echo "==> javac"
find "$PHONE/src" "$BUILD/copias" "$BUILD/gen" -name '*.java' > "$BUILD/sources.txt"
javac -source 8 -target 8 -encoding UTF-8 \
    -bootclasspath "$ANDROID_JAR" \
    -d "$BUILD/classes" \
    @"$BUILD/sources.txt"

echo "==> d8 (classes -> dex)"
# shellcheck disable=SC2046
"$BT/d8" --lib "$ANDROID_JAR" --min-api 26 --output "$BUILD/dex" \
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

# Mesma chave do relógio (debug.keystore na raiz do projeto).
KEYSTORE="$PROJECT/debug.keystore"
if [ ! -f "$KEYSTORE" ]; then
    echo "ERRO: debug.keystore não encontrado em $PROJECT" >&2
    echo "O app do celular deve usar a MESMA chave do relógio." >&2
    exit 1
fi

echo "==> apksigner"
"$BT/apksigner" sign \
    --ks "$KEYSTORE" \
    --ks-pass pass:android \
    --key-pass pass:android \
    --out "$PROJECT/Treino-celular.apk" \
    "$BUILD/aligned.apk"

echo "==> verificando assinatura"
"$BT/apksigner" verify --verbose "$PROJECT/Treino-celular.apk"

echo "OK: $PROJECT/Treino-celular.apk"
ls -lh "$PROJECT/Treino-celular.apk"

# Cópia com versão no nome (pedido do Alberto: não renomear na mão)
VC=$(grep -o 'android:versionCode="[0-9]*"' "$PROJECT/phone/AndroidManifest.xml" | grep -o '[0-9]*')
cp "$PROJECT/Treino-celular.apk" "$PROJECT/Treino-celular-v$VC.apk"
echo "OK: $PROJECT/Treino-celular-v$VC.apk"
