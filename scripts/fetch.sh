#!/usr/bin/env bash
# Fetch the kernel, compiler and Wi-Fi driver sources, and patch the kernel.
set -euo pipefail
. "$(dirname "$0")/versions.sh"
fetch "$TOOLCHAIN_REPO" "$TOOLCHAIN_COMMIT" "$OUT/src/toolchain" & a=$!
fetch "$DHD_REPO" "$DHD_COMMIT" "$OUT/src/dhd" & b=$!
fetch "$KERNEL_REPO" "$KERNEL_COMMIT" "$KSRC" & c=$!
wait $a; wait $b; wait $c
if [ ! -e "$KSRC/.patched" ]; then
	for p in "$ROOT"/kernel/patches/*.patch; do
		echo "== $(basename "$p")"
		patch -d "$KSRC" -p1 --forward --batch < "$p"
	done
	cp "$ROOT"/kernel/dts/*.dts* "$KSRC/arch/arm64/boot/dts/amlogic/"
	touch "$KSRC/.patched"
fi
"${CROSS}gcc" --version | head -1
