#!/usr/bin/env bash
# Kernel configuration = voodik's + kernel/config/am6.config, nothing else.
#
# voodik's list holds only the enabled options. A plain olddefconfig would give
# the missing ones their defaults and change structure layouts, and his prebuilt
# modules would no longer load. So: expand once to learn every option, then mark
# everything that neither list names as "not set".
set -euo pipefail
. "$(dirname "$0")/versions.sh"
mkdir -p "$KOBJ"
want="$OUT/wanted.config"
am6="$ROOT/kernel/config/am6.config"
# Options that am6.config switches off ("# CONFIG_X is not set")
off="$(sed -nE 's/^# (CONFIG_[A-Za-z0-9_]+) is not set.*/\1/p' "$am6")"
cat "$ROOT/reference/kernel-voodik-4.9.config" "$am6" | grep -E '^CONFIG_\w+=' |
	awk -F= -v off="$(echo $off)" 'BEGIN { split(off, a, " "); for (i in a) no[a[i]] } !($1 in no)' > "$want"
kmake() { make -C "$KSRC" O="$KOBJ" ARCH=arm64 CROSS_COMPILE="$CROSS" HOSTCFLAGS="-O2 -fomit-frame-pointer -std=gnu89 -fcommon -w" "$@"; }
cp "$want" "$KOBJ/.config"
kmake olddefconfig > "$OUT/config.log" 2>&1 || { tail -30 "$OUT/config.log"; exit 1; }
awk -F= 'NR==FNR { k=$1; v[k]=substr($0, length(k)+2); next }
	match($0, /CONFIG_[A-Za-z0-9_]+/) && (/^CONFIG_/ || / is not set$/) {
		k=substr($0, RSTART, RLENGTH)
		if (k in v) print k "=" v[k]; else print "# " k " is not set" }' "$want" "$KOBJ/.config" > "$OUT/full.config"
cp "$OUT/full.config" "$KOBJ/.config"
kmake olddefconfig >> "$OUT/config.log" 2>&1
echo "Differences from the wanted options (< wanted, > result):"
diff <(sort "$want") <(grep -E '^CONFIG_\w+=' "$KOBJ/.config" | sort) || true
for o in $(grep -oE '^CONFIG_\w+=.*' "$ROOT/kernel/config/am6.config"); do
	grep -qxF "$o" "$KOBJ/.config" || { echo "option not accepted: $o"; exit 1; }
done
for o in $off; do
	if grep -q "^$o=" "$KOBJ/.config"; then echo "option still on: $o"; exit 1; fi
done
