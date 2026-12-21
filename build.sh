#!/usr/bin/env bash
set -eu
cd "$(dirname "$0")"
K=${KEYSTORE:-private/Signing/masahif.p12}
: "${PASS:?Set PASS privately}"
[[ -f "$K" ]] || { echo "Missing signing keystore" >&2; exit 1; }
export PASS
B=${TOOLS:-/tmp/sdk/android-15}
J=${ANDROID_JAR:-/tmp/sdk/android-36/android.jar}
D=$(mktemp -d "${TMPDIR:-/tmp}/mushaf.XXXXXXXX")
trap 'rm -rf -- "$D"' EXIT
src=src
kotlinc "$src/kotlin" -jvm-target 1.8 -Xno-param-assertions -Xno-call-assertions -classpath "$J" -d "$D"
mapfile -d "" sources < <(find "$src/java" -name "*.java" -print0)
javac -encoding UTF-8 --release 8 -cp "$J:$D" -d "$D" "${sources[@]}"
"$B/d8" --min-api 29 --lib "$J" --output "$D" "$D"/masahif/alquran/alkarim/*.class "$D"/masahif/alquran/alkarim/*/*.class
"$B/aapt" package -f -M "$src/AndroidManifest.xml" -S "$src/res" -0 ttf -A "$src/assets" -I "$J" -F "$D/app.apk"
(cd "$D"; zip -q app.apk classes.dex)
"$B/zipalign" -f 4 "$D/app.apk" "$D/aligned.apk"
version=$(tr -d '\r\n' < versioning/version.txt)
grep -Fq "android:versionName=\"$version\"" "$src/AndroidManifest.xml"
apk="Masahif-$version.apk"
"$B/apksigner" sign --ks "$K" --ks-pass env:PASS --out "$apk" "$D/aligned.apk"
"$B/apksigner" verify --verbose "$apk"
