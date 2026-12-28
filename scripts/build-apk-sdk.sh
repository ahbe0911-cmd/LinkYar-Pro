#!/usr/bin/env bash
set -euo pipefail
SDK="${ANDROID_HOME:-${ANDROID_SDK_ROOT:?Android SDK required}}"
BT="$SDK/build-tools/35.0.0"
PLATFORM="$SDK/platforms/android-35/android.jar"
OUT="$PWD/build/direct-apk"
VERSION_CODE="$(sed -nE 's/^[[:space:]]*versionCode ([0-9]+).*/\1/p' app/build.gradle)"
VERSION_NAME="$(sed -nE "s/^[[:space:]]*versionName '([^']+)'.*/\1/p" app/build.gradle)"
[[ "$VERSION_CODE" =~ ^[0-9]+$ && -n "$VERSION_NAME" ]]
rm -rf "$OUT/classes" "$OUT/dex" "$OUT/generated"
mkdir -p "$OUT/classes" "$OUT/dex" "$OUT/generated"
# Set the standalone manifest package for aapt2 (AGP applies applicationId automatically).
python3 - "$OUT/AndroidManifest.xml" <<'PY'
import sys
from pathlib import Path
src=Path("app/src/main/AndroidManifest.xml").read_text()
assert '<manifest xmlns:android=' in src
Path(sys.argv[1]).write_text(src.replace('<manifest xmlns:android=', '<manifest package="ir.linkyar.pro.v2" xmlns:android=',1))
PY
"$BT/aapt2" compile --dir app/src/main/res -o "$OUT/resources.zip"
"$BT/aapt2" link -I "$PLATFORM" --manifest "$OUT/AndroidManifest.xml" --min-sdk-version 23 --target-sdk-version 34 --version-code "$VERSION_CODE" --version-name "$VERSION_NAME" --java "$OUT/generated" --custom-package ir.linkyar.pro -A app/src/main/assets -o "$OUT/resources.apk" "$OUT/resources.zip"
while IFS= read -r aidl; do
  "$BT/aidl" -p"$SDK/platforms/android-35/framework.aidl" -Iapp/src/main/aidl -o"$OUT/generated" "$aidl"
done < <(find app/src/main/aidl -name '*.aidl' -type f)
mapfile -t SOURCES < <(find app/src/main/java "$OUT/generated" -name '*.java' -type f)
javac -encoding UTF-8 -source 17 -target 17 -classpath "$PLATFORM" -d "$OUT/classes" "${SOURCES[@]}"
mapfile -t CLASSES < <(find "$OUT/classes" -name '*.class' -type f)
"$BT/d8" --release --min-api 23 --lib "$PLATFORM" --output "$OUT/dex" "${CLASSES[@]}"
cp "$OUT/resources.apk" "$OUT/unaligned.apk"
(cd "$OUT/dex" && zip -q -j "$OUT/unaligned.apk" classes*.dex)
"$BT/zipalign" -f -p 4 "$OUT/unaligned.apk" "$OUT/LinkYar-Pro-v2-unsigned.apk"
"$BT/aapt" dump badging "$OUT/LinkYar-Pro-v2-unsigned.apk" | grep "package: name='ir.linkyar.pro.v2'"
