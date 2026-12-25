#!/usr/bin/env bash
# Would voodik's prebuilt modules (GPU, video decoders, ...) load in our kernel?
# Every symbol they import must be exported by our kernel with the same checksum,
# or by another of his modules.
#   check-crcs.sh Module.symvers
set -euo pipefail
ref="$(dirname "$0")/../reference"
awk 'FILENAME==ARGV[1] { ours[$2]=tolower($1); next }
	FILENAME==ARGV[2] { module[$1]=1; next }
	!($1 in ours) { if ($1 in module) other++; else { bad++; print "missing: " $1 } next }
	{ a=ours[$1]; b=tolower($2); sub(/^0x0*/, "", a); sub(/^0x0*/, "", b)
	  if (a==b) ok++; else { bad++; print "changed: " $1, ours[$1], "expected", $2 } }
	END { printf "symbols: %d match, %d come from other modules, %d missing or changed\n", ok, other, bad
	      exit bad ? 1 : 0 }' "$1" "$ref/voodik-module-exports.txt" "$ref/voodik-module-crcs.txt"
