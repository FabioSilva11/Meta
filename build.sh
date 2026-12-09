#!/bin/sh
# Build do APK no Linux/macOS — equivalente ao build.ps1 do Windows.
# Precisa do Android SDK com Platform 34 e Build Tools 34.0.0.
#   export ANDROID_SDK_ROOT=$HOME/Android/sdk   (ou passe -Sdk no Windows)
# Uso:  sh build.sh
# Saída: Meta.apk (assinado com chave de debug, gerada em build/meta-debug.jks)
set -e
cd "$(dirname "$0")"
SDK="${ANDROID_SDK_ROOT:-$HOME/Android/sdk}"
PLATFORM="$SDK/platforms/android-34/android.jar"
TOOLS="$SDK/build-tools/34.0.0"
if [ ! -f "$PLATFORM" ] || [ ! -x "$TOOLS/aapt2" ]; then
  echo "Instale Android SDK Platform 34 e Build Tools 34.0.0 ou defina ANDROID_SDK_ROOT." >&2
  echo "Ex.: sdkmanager \"platforms;android-34\" \"build-tools;34.0.0\"" >&2
  exit 1
fi

# 1) Testes puros primeiro: se a lógica quebrou, nem tenta montar o APK.
sh test.sh

WORK="$PWD/build"
CLASSES="$WORK/classes"
DEX="$WORK/dex"
GENERATED="$WORK/generated"
mkdir -p "$CLASSES" "$DEX" "$GENERATED"

# 2) Recursos
"$TOOLS/aapt2" compile --dir res -o "$WORK/res.zip"
"$TOOLS/aapt2" link -I "$PLATFORM" --manifest AndroidManifest.xml --java "$GENERATED" -o "$WORK/unsigned.apk" "$WORK/res.zip"

# 3) Código
find src "$GENERATED" -name '*.java' > "$WORK/sources.txt"
javac -encoding UTF-8 --release 8 -classpath "$PLATFORM" -d "$CLASSES" @"$WORK/sources.txt"
find "$CLASSES" -name '*.class' > "$WORK/classes.txt"
java -Xmx192m -cp "$TOOLS/lib/d8.jar" com.android.tools.r8.D8 \
  --release --min-api 26 --lib "$PLATFORM" --output "$DEX" @"$WORK/classes.txt"

# 4) Empacota classes.dex no APK
cp "$WORK/unsigned.apk" "$WORK/with-dex.apk"
cd "$DEX" && zip -q "$WORK/with-dex.apk" classes.dex && cd "$OLDPWD"

# 5) Alinha e assina (debug)
"$TOOLS/zipalign" -f -p 4 "$WORK/with-dex.apk" "$WORK/aligned.apk"
KEY="$WORK/meta-debug.jks"
if [ ! -f "$KEY" ]; then
  keytool -genkeypair -keystore "$KEY" -storepass android -alias meta-debug \
    -keypass android -keyalg RSA -keysize 2048 -validity 10000 -dname "CN=Meta Debug"
fi
java -jar "$TOOLS/lib/apksigner.jar" sign --ks "$KEY" \
  --ks-pass pass:android --key-pass pass:android \
  --v4-signing-enabled false --out Meta.apk "$WORK/aligned.apk"
java -jar "$TOOLS/lib/apksigner.jar" verify --verbose Meta.apk
ls -lh Meta.apk
