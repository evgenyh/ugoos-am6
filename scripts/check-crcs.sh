#!/usr/bin/env bash
# Would voodik's prebuilt modules (GPU, video decoders, ...) load in our kernel?
# Compares every symbol they import with the ones our kernel exports.
set -euo pipefail
ref="$(dirname "$0")/../reference/voodik-module-crcs.txt"
awk 'NR==FNR { ours[$2]=tolower($1); next }
	!($1 in ours) { missing++; m=m " " $1; next }
	{ a=ours[$1]; b=tolower($2); sub(/^0x0*/, "", a); sub(/^0x0*/, "", b)
	  if (a==b) ok++; else { bad++; print "changed: " $1, ours[$1], "expected", $2 } }
	END { printf "symbols: %d match, %d changed, %d not in the kernel (exported by other modules?):%s\n", ok, bad, missing, m
	      exit bad ? 1 : 0 }' "$1" "$ref"
