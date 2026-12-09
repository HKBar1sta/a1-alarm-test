#!/usr/bin/env bash
# THROWAWAY trial code (test A1). Builds out/a1-alarm.apk with the SDK tools directly:
# no Gradle, no libraries, no network.
set -euo pipefail

HERE="$(cd "$(dirname "$0")" && pwd)"
SDK="${ANDROID_HOME:-$HOME/Android/Sdk}"
BT="$SDK/build-tools/37.0.0"
PLATFORM_JAR="${PLATFORM_JAR:-$SDK/platforms/android-37.0/android.jar}"
JDK="${JDK:-/home/linuxbrew/.linuxbrew/opt/openjdk@17}"
KEYSTORE="$HOME/.android/debug.keystore"
OUT="$HERE/out"
export PATH="$JDK/bin:$PATH"

# Preflight: everything is checked before anything in out/ is deleted.
if [ "${BASH_VERSINFO[0]}" -lt 4 ]; then
  echo "bash 4 or newer is needed (mapfile); this is bash $BASH_VERSION" >&2
  exit 1
fi
for t in python3 zip java; do
  command -v "$t" >/dev/null 2>&1 || { echo "missing command: $t" >&2; exit 1; }
done
for f in "$BT/aapt2" "$BT/d8" "$BT/zipalign" "$BT/apksigner" "$PLATFORM_JAR" "$KEYSTORE" "$JDK/bin/javac"; do
  [ -e "$f" ] || { echo "missing: $f" >&2; exit 1; }
done

rm -rf "$OUT"
mkdir -p "$OUT/gen-res/raw" "$OUT/compiled" "$OUT/gen" "$OUT/classes" "$OUT/dex"

echo "== 1. sound (python3, standard library)"
python3 -I "$HERE/tools/make_sound.py" "$OUT/gen-res/raw/a1_beep.wav"
ls -l "$OUT/gen-res/raw/a1_beep.wav"

echo "== 2. aapt2 compile"
"$BT/aapt2" compile --dir "$HERE/res" -o "$OUT/compiled/res.zip"
"$BT/aapt2" compile "$OUT/gen-res/raw/a1_beep.wav" -o "$OUT/compiled/"

echo "== 3. aapt2 link"
# -0 wav: keep the sound uncompressed so openRawResourceFd() works.
"$BT/aapt2" link \
  -I "$PLATFORM_JAR" \
  --manifest "$HERE/AndroidManifest.xml" \
  --java "$OUT/gen" \
  -0 wav \
  -o "$OUT/res.apk" \
  "$OUT/compiled/res.zip" "$OUT"/compiled/*.flat

echo "== 4. javac"
# Quote each path: the project path contains spaces.
find "$HERE/src" "$OUT/gen" -name '*.java' | sed 's/.*/"&"/' > "$OUT/sources.txt"
javac --release 11 -encoding UTF-8 -Xlint:-options \
  -classpath "$PLATFORM_JAR" \
  -d "$OUT/classes" @"$OUT/sources.txt"

echo "== 5. d8"
mapfile -t CLASSES < <(find "$OUT/classes" -name '*.class')
"$BT/d8" --min-api 34 --lib "$PLATFORM_JAR" --output "$OUT/dex" "${CLASSES[@]}"

echo "== 6. package, zipalign, sign"
cp "$OUT/res.apk" "$OUT/unaligned.apk"
(cd "$OUT/dex" && zip -q -j "$OUT/unaligned.apk" classes.dex)
"$BT/zipalign" -f -p 4 "$OUT/unaligned.apk" "$OUT/aligned.apk"
"$BT/apksigner" sign \
  --ks "$KEYSTORE" --ks-key-alias androiddebugkey \
  --ks-pass pass:android --key-pass pass:android \
  --out "$OUT/a1-alarm.apk" "$OUT/aligned.apk"

echo "== 7. verify"
"$BT/apksigner" verify --verbose "$OUT/a1-alarm.apk" | head -8
if ! "$BT/zipalign" -c -p 4 "$OUT/a1-alarm.apk"; then
  echo "zipalign check FAILED" >&2
  exit 1
fi
echo "zipalign check: OK"
ls -l "$OUT/a1-alarm.apk"
echo "Built: $OUT/a1-alarm.apk"
