#!/data/data/com.termux/files/usr/bin/bash
# ArshX one-command build helper for Termux. Safe to run again. (Not tested on your phone yet.)
set -e
cd "$(dirname "$0")"
PREFIX="${PREFIX:-/data/data/com.termux/files/usr}"
SDK="${ANDROID_HOME:-$HOME/qrapp/android-sdk}"
GV=8.14.3
echo "== ArshX build helper =="

case "$PWD" in
  /sdcard*|/storage*) echo "Move this folder into Termux home first, for example: cp -r \"$PWD\" ~/ArshX && cd ~/ArshX"; exit 1;;
esac

echo "-- 1/6 Termux packages"
for p in openjdk-21 cmake ninja aapt2 wget unzip; do
  dpkg -s "$p" >/dev/null 2>&1 || pkg install -y "$p"
done
[ -n "$JAVA_HOME" ] || export JAVA_HOME="$PREFIX/lib/jvm/java-21-openjdk"

echo "-- 2/6 Android SDK platform 36"
[ -d "$SDK" ] || { echo "Android SDK not found at $SDK. Set ANDROID_HOME to your SDK folder and run again."; exit 1; }
if [ ! -d "$SDK/platforms/android-36" ]; then
  SM="$(ls "$SDK"/cmdline-tools/*/bin/sdkmanager 2>/dev/null | head -1)"
  if [ -n "$SM" ]; then yes | "$SM" --sdk_root="$SDK" "platforms;android-36" "build-tools;36.0.0" || true; fi
  [ -d "$SDK/platforms/android-36" ] || { echo "Platform 36 is missing. Install it with sdkmanager: platforms;android-36"; exit 1; }
fi

echo "-- 3/6 Android NDK (needed for the native llama.cpp engine)"
NDK="$(ls -d "$SDK"/ndk/* "$HOME"/android-ndk* 2>/dev/null | sort -V | tail -1 || true)"
if [ -z "$NDK" ] || [ ! -f "$NDK/source.properties" ]; then
  echo "I could not find an Android NDK built for phones (aarch64)."
  echo "  1) Open https://github.com/lzhiyong/termux-ndk/releases"
  echo "  2) Download a recent aarch64 NDK zip and extract it into $SDK/ndk/"
  echo "     so you get a folder like $SDK/ndk/29.0.14206865"
  echo "  3) Run this script again."
  exit 1
fi
VER="$(sed -n 's/^Pkg.Revision *= *//p' "$NDK/source.properties" | head -1)"
echo "   using NDK $VER at $NDK"

echo "-- 4/6 local settings (not part of the zip)"
printf 'sdk.dir=%s\nndk.dir=%s\ncmake.dir=%s\n' "$SDK" "$NDK" "$PREFIX" > local.properties
mkdir -p "$HOME/.gradle"; touch "$HOME/.gradle/gradle.properties"
grep -q '^android.aapt2FromMavenOverride=' "$HOME/.gradle/gradle.properties" || echo "android.aapt2FromMavenOverride=$PREFIX/bin/aapt2" >> "$HOME/.gradle/gradle.properties"
sed -i '/^arshx.ndkVersion=/d' "$HOME/.gradle/gradle.properties"
echo "arshx.ndkVersion=$VER" >> "$HOME/.gradle/gradle.properties"

echo "-- 5/6 Gradle $GV"
G="$HOME/gradle-$GV/bin/gradle"
if [ ! -x "$G" ]; then
  wget -O "$HOME/gradle-$GV-bin.zip" "https://services.gradle.org/distributions/gradle-$GV-bin.zip"
  unzip -q -o "$HOME/gradle-$GV-bin.zip" -d "$HOME" && rm -f "$HOME/gradle-$GV-bin.zip"
fi

echo "-- 6/6 Building (the first build is slow and needs internet; keep the phone cool)"
"$G" assembleDebug --no-daemon -Dorg.gradle.jvmargs=-Xmx2g

APK="app/build/outputs/apk/debug/app-debug.apk"
echo "== Done. APK: $PWD/$APK =="
if [ -d "$HOME/storage/downloads" ]; then cp "$APK" "$HOME/storage/downloads/ArshX-debug.apk" && echo "Copied to Downloads/ArshX-debug.apk"; fi
