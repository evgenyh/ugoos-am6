#!/usr/bin/env bash
# Compile the AM6 device trees with the kernel's own dtc.
set -euo pipefail
. "$(dirname "$0")/versions.sh"
D="$KSRC/arch/arm64/boot/dts"
dtc="$KOBJ/scripts/dtc/dtc"; [ -x "$dtc" ] || dtc=dtc
mkdir -p "$DIST"
cp "$ROOT"/kernel/dts/*.dts* "$D/amlogic/"
for n in g12b_s922x_ugoos_am6 g12b_s922x_ugoos_am6_usb; do
	cpp -nostdinc -undef -D__DTS__ -x assembler-with-cpp \
		-I "$D/amlogic" -I "$D" -I "$KSRC/include" "$D/amlogic/$n.dts" -o "$OUT/$n.pre.dts"
	"$dtc" -I dts -O dtb -b 0 -o "$DIST/$n.dtb" "$OUT/$n.pre.dts" 2> "$OUT/$n.warn" || { grep -vi warning "$OUT/$n.warn" | head -30; exit 1; }
	"$dtc" -I dtb -O dts -o "$OUT/$n.dump.dts" "$DIST/$n.dtb" 2> /dev/null
	echo "$n.dtb: $(stat -c %s "$DIST/$n.dtb") bytes, $(grep -ci warning "$OUT/$n.warn" || true) warnings"
done
# A pin claimed by the unused microphones would take the USB power pin and stop the sound card
awk '/pdm \{/ {n=1} n && /pinctrl-0/ {print; exit}' "$OUT/g12b_s922x_ugoos_am6.dump.dts" > "$OUT/pdm.txt"
grep -q 'pinctrl-0;' "$OUT/pdm.txt" || { echo "microphone pins are in use: $(cat "$OUT/pdm.txt")"; exit 1; }
# The USB test must never see the internal storage
awk '/emmc@ffe07000 \{/ {n=1} n && /status =/ {print $3; exit}' "$OUT/g12b_s922x_ugoos_am6_usb.dump.dts" > "$OUT/emmc.txt"
echo "USB test, internal storage: $(cat "$OUT/emmc.txt")"
[ "$(cat "$OUT/emmc.txt")" = '"disabled";' ] || { echo "internal storage is not switched off in the USB test device tree"; exit 1; }
