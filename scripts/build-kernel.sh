#!/usr/bin/env bash
# Build Image.gz, modules and the AM6 device trees into out/dist.
set -euo pipefail
. "$(dirname "$0")/versions.sh"
mkdir -p "$DIST"
kmake() { make -C "$KSRC" O="$KOBJ" ARCH=arm64 CROSS_COMPILE="$CROSS" HOSTCFLAGS="-O2 -fomit-frame-pointer -std=gnu89 -fcommon -w" "$@"; }
if ! kmake -j"$JOBS" Image.gz modules > "$OUT/kernel.log" 2>&1; then
	grep -n -B2 -A6 -E 'error:|undefined reference|Error [0-9]' "$OUT/kernel.log" | head -80; exit 1
fi
cp "$KOBJ/arch/arm64/boot/Image.gz" "$KOBJ/Module.symvers" "$DIST/"
# CoreELEC starts LZO kernels with the original AM6 bootloader, so the USB test uses one too
lzop -9 -f -o "$DIST/Image.lzo" "$KOBJ/arch/arm64/boot/Image"
cp "$KOBJ/.config" "$DIST/kernel.config"
cat "$KOBJ/include/config/kernel.release"
bash "$ROOT/scripts/build-dtb.sh"
bash "$ROOT/scripts/check-crcs.sh" "$KOBJ/Module.symvers"
