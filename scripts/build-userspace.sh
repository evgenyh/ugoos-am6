#!/usr/bin/env bash
# Build our own small programs for the box.
set -euo pipefail
. "$(dirname "$0")/versions.sh"
mkdir -p "$DIST"
"${CROSS}gcc" -O2 -Wall -ffreestanding -fno-stack-protector -fno-builtin -nostdlib -static \
	-o "$DIST/btuart-attach" "$ROOT/userspace/btuart-attach.c"
"${CROSS}strip" "$DIST/btuart-attach"
file "$DIST/btuart-attach"
