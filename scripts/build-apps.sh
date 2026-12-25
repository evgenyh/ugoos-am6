#!/usr/bin/env bash
# Build apps/* and sign them with Android's public test key, which voodik's system also uses.
#   build-apps.sh [output folder]     needs a JDK, ANDROID_HOME, curl
set -euo pipefail
root="$(cd "$(dirname "$0")/.." && pwd)"; out="${1:-$root/out/dist}"
mkdir -p "$out"; out="$(cd "$out" && pwd)"
bt="$(ls -d "$ANDROID_HOME"/build-tools/3[5-9].* | sort -V | tail -1)"; jar="$ANDROID_HOME/platforms/android-36/android.jar"
[ -f "$jar" ] || jar="$(ls "$ANDROID_HOME"/platforms/android-3[5-9]/android.jar | tail -1)"
w="$(mktemp -d)"; trap 'rm -rf "$w"' EXIT
tool() { "$bt/$1" "${@:2}"; }; lib() { java -cp "$bt/lib/$1.jar" "${@:2}"; }
if command -v cygpath > /dev/null; then w="$(cygpath -m "$w")"; bt="$(cygpath -m "$bt")"; jar="$(cygpath -m "$jar")"; root="$(cygpath -m "$root")"; out="$(cygpath -m "$out")"; fi
key=https://android.googlesource.com/platform/build/+/refs/tags/android-15.0.0_r1/target/product/security/platform
for e in pk8 x509.pem; do curl -fsS --retry 3 "$key.$e?format=TEXT" | base64 -d > "$w/platform.$e"; done
for a in "$root"/apps/*/; do
	a="${a%/}"; n="$(basename "$a")"; d="$w/$n"; mkdir -p "$d/gen" "$d/classes"
	tool aapt2 compile --dir "$a/res" -o "$d/res.zip"
	tool aapt2 link -I "$jar" --manifest "$a/AndroidManifest.xml" --java "$d/gen" -o "$d/base.apk" "$d/res.zip"
	javac -nowarn --release 17 -cp "$jar" -d "$d/classes" $(find "$a/src" "$d/gen" -name '*.java')
	lib d8 com.android.tools.r8.D8 --release --min-api 33 --lib "$jar" --output "$d" $(find "$d/classes" -name '*.class')
	(cd "$d" && jar uf base.apk classes.dex)
	tool zipalign -f -p 4 "$d/base.apk" "$d/aligned.apk"
	lib apksigner com.android.apksigner.ApkSignerTool sign --key "$w/platform.pk8" --cert "$w/platform.x509.pem" --v4-signing-enabled false --out "$out/$n.apk" "$d/aligned.apk"
	lib apksigner com.android.apksigner.ApkSignerTool verify --print-certs "$out/$n.apk" | grep -q 'SHA-256 digest: c8a2e9bccf597c2fb6dc66bee293fc13f2fc47ec77bc6b2b0d52c11f51192ab8' ||
		{ echo "$n: not signed with the key of the system"; exit 1; }
	echo "$n.apk: $(stat -c %s "$out/$n.apk") bytes"
done
