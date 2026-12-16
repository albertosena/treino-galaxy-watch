#!/usr/bin/env bash
# Treino Preview: compila o app DO RELÓGIO para rodar no celular,
# dentro de um círculo simulado de 240 dp (ver preview/PreviewActivity.java).
# Serve para testar visual/fluxo antes de instalar no Galaxy Watch.
#
# - Mesmo código-fonte do relógio (src/), pacote separado
#   com.alberto.treinocalc.preview: instala ao lado do app companheiro,
#   dados próprios (sandbox), nunca sobrescreve nada.
# - Versão lida do AndroidManifest.xml do relógio (ou passe como
#   argumento: ./build-preview.sh 123 10.3).
# - Saída: Treino-preview-celular-v<versionCode>.apk
# Toolchain esperado em ~/workspace/tools (JDK 17 + Android SDK 34).
set -euo pipefail

cd "$(dirname "$0")"
PROJECT="$PWD"

export JAVA_HOME="${JAVA_HOME:-$HOME/workspace/tools/jdk17}"
SDK="${ANDROID_SDK_ROOT:-$HOME/workspace/tools/android-sdk}"
BT="$SDK/build-tools/34.0.0"
ANDROID_JAR="$SDK/platforms/android-34/android.jar"
export PATH="$JAVA_HOME/bin:$BT:$PATH"

VC="${1:-$(grep -o 'android:versionCode="[0-9]*"' AndroidManifest.xml | grep -o '[0-9]*')}"
VN="${2:-$(grep -o 'android:versionName="[^"]*"' AndroidManifest.xml | sed 's/.*="//; s/"//')}"
echo "==> Preview da versão do relógio v$VC ($VN-preview)"

BUILD="$PROJECT/build-preview"
rm -rf "$BUILD"
mkdir -p "$BUILD/gen" "$BUILD/classes" "$BUILD/dex" "$BUILD/src" "$BUILD/res"

# Código do relógio com pacote trocado + PreviewActivity por cima.
cp -r src/* "$BUILD/src/"
mkdir -p "$BUILD/src/com/alberto/treinocalc/preview"
cp preview/PreviewActivity.java "$BUILD/src/com/alberto/treinocalc/preview/"
# Renomeia o pacote em todos os .java copiados (declaração e strings de
# ação/identificação). O PreviewActivity já nasce no pacote novo e a
# substituição abaixo não o afeta (não contém o pacote antigo isolado...
# contém "com.alberto.treinocalc.preview", que viraria
# "com.alberto.treinocalc.preview.preview" — por isso ele é copiado
# DEPOIS do sed, na prática: fazemos o sed só nos arquivos vindos de src/).
find "$BUILD/src" -name '*.java' ! -name 'PreviewActivity.java' \
    -exec sed -i 's/com\.alberto\.treinocalc/com.alberto.treinocalc.preview/g' {} +
# Os arquivos precisam morar no caminho do pacote novo.
mkdir -p "$BUILD/src/com/alberto/treinocalc/preview"
mv "$BUILD/src/com/alberto/treinocalc/"*.java \
   "$BUILD/src/com/alberto/treinocalc/preview/" 2>/dev/null || true

cp -r res/* "$BUILD/res/"
sed -i 's/com\.alberto\.treinocalc\.MainActivity/com.alberto.treinocalc.preview.PreviewActivity/g; s/android:targetPackage="com\.alberto\.treinocalc"/android:targetPackage="com.alberto.treinocalc.preview"/g' \
    "$BUILD/res/xml/shortcuts.xml" 2>/dev/null || true

# Manifest do preview derivado do manifest do relógio.
python3 - "$PROJECT/AndroidManifest.xml" "$BUILD/AndroidManifest.xml" "$VC" "$VN" <<'PY'
import re, sys
src, dst, vc, vn = sys.argv[1], sys.argv[2], sys.argv[3], sys.argv[4]
m = open(src, encoding="utf-8").read()
m = m.replace('package="com.alberto.treinocalc"',
              'package="com.alberto.treinocalc.preview"')
m = re.sub(r'android:versionCode="\d+"', 'android:versionCode="%s"' % vc, m)
m = re.sub(r'android:versionName="[^"]*"',
           'android:versionName="%s-preview"' % vn, m)
m = m.replace('android:minSdkVersion="30"', 'android:minSdkVersion="26"')
# Sem feature de relógio: é um app de celular comum.
m = re.sub(r'\s*<uses-feature\s+android:name="android\.hardware\.type\.watch"[^>]*/>',
           '', m)
# Sem meta standalone do Wear OS.
m = re.sub(r'\s*<meta-data\s+android:name="com\.google\.android\.wearable\.standalone"[^>]*/>',
           '', m)
m = m.replace('android:label="Treino"',
              'android:label="Treino Preview"')
m = m.replace('android:name=".MainActivity"',
              'android:name=".PreviewActivity"')
m = m.replace('com.alberto.treinocalc.LEMBRETE',
              'com.alberto.treinocalc.preview.LEMBRETE')
open(dst, "w", encoding="utf-8").write(m)
print("manifest preview gerado")
PY

echo "==> assets do relógio (seed, sem as imagens do celular)"
mkdir -p "$BUILD/assets-stage/fotos"
cp "$PROJECT/phone/assets/seed-maquinas.json" "$BUILD/assets-stage/"
cp "$PROJECT/phone/assets/fotos/LEIA-ME.txt" "$BUILD/assets-stage/fotos/" 2>/dev/null || true

echo "==> aapt2 compile (recursos)"
"$BT/aapt2" compile --dir "$BUILD/res" -o "$BUILD/res.zip"

echo "==> aapt2 link (manifest + recursos)"
"$BT/aapt2" link -o "$BUILD/unsigned.apk" \
    -I "$ANDROID_JAR" \
    --manifest "$BUILD/AndroidManifest.xml" \
    --java "$BUILD/gen" \
    -A "$BUILD/assets-stage" \
    "$BUILD/res.zip"

echo "==> javac"
find "$BUILD/src" "$BUILD/gen" -name '*.java' > "$BUILD/sources.txt"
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

OUT="$PROJECT/Treino-preview-celular-v$VC.apk"
echo "==> apksigner"
"$BT/apksigner" sign \
    --ks "$PROJECT/debug.keystore" \
    --ks-pass pass:android \
    --key-pass pass:android \
    --out "$OUT" \
    "$BUILD/aligned.apk"

echo "==> verificando assinatura"
"$BT/apksigner" verify --verbose "$OUT" | head -5
echo "OK: $OUT"
ls -lh "$OUT"
