#!/usr/bin/env bash
# Build the Broadcom Wi-Fi driver (dhd.ko, BCM4359 over SDIO) for our kernel.
# Method from MKmajster/gt-king-android-tv (v2-build-dhd.sh).
set -euo pipefail
. "$(dirname "$0")/versions.sh"
W="$OUT/dhd"
rm -rf "$W"; cp -a "$OUT/src/dhd/$DHD_DIR" "$W"; mkdir -p "$DIST"
python3 "$ROOT/scripts/dhd-cfg80211-compat.py" "$W"
if ! make -C "$KSRC" O="$KOBJ" ARCH=arm64 CROSS_COMPILE="$CROSS" M="$W" KERNEL_SRC="$KSRC" \
	HOSTCFLAGS="-O2 -fomit-frame-pointer -std=gnu89 -fcommon -w" \
	CONFIG_BCMDHD=m CONFIG_BCMDHD_SDIO=y CONFIG_DHD_USE_STATIC_BUF=y \
	KCFLAGS="-DWL_CFG80211_VERSION_CODE=0x041100" -j"$JOBS" modules > "$OUT/dhd.log" 2>&1; then
	grep -n -E 'error:|Error [0-9]|No such' "$OUT/dhd.log" | head -40; exit 1
fi
grep -i 'undefined!' "$OUT/dhd.log" && exit 1
"${CROSS}strip" --strip-debug -o "$DIST/dhd.ko" "$(find "$W" -name dhd.ko | head -1)"
modinfo "$DIST/dhd.ko" | grep -E 'vermagic|depends|^version'
