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
flavor=Full
resources="$src/assets"
offline=${OFFLINE_ASSETS:-private/offline}
for data in scans/0.pdf scans/1.pdf scans/2.pdf readings.txt; do
    [[ -s "$offline/$data" ]] || { echo "Missing offline asset $data" >&2; exit 1; }
done
mkdir -p "$D/extra/scans"
cp "$offline"/scans/{0,1,2}.pdf "$D/extra/scans/"
cp "$offline/readings.txt" "$D/extra/"
: "${KOTLIN_STDLIB:?Set KOTLIN_STDLIB to the matching kotlin-stdlib jar}"
kotlinc "$src/kotlin" -jvm-target 1.8 -d "$D/app.jar"
"$B/d8" --min-api 29 --lib "$J" --output "$D" "$D/app.jar" "$KOTLIN_STDLIB"
"$B/aapt" package -f -M "$src/AndroidManifest.xml" -S "$src/res" -A "$resources" -A "$D/extra" -I "$J" -F "$D/app.apk"
(cd "$D"; zip -q app.apk classes.dex)
"$B/zipalign" -f 4 "$D/app.apk" "$D/aligned.apk"
version=$(tr -d '\r\n' < versioning/version.txt)
grep -Fq "android:versionName=\"$version\"" "$src/AndroidManifest.xml"
apk="Masahif-$flavor-$version.apk"
"$B/apksigner" sign --ks "$K" --ks-pass env:PASS --out "$apk" "$D/aligned.apk"
"$B/apksigner" verify --verbose "$apk"
