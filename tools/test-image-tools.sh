#!/usr/bin/env bash
# Check tools/MkImage.java against the standard Linux tools, with dummy contents.
set -euo pipefail
root="$(cd "$(dirname "$0")/.." && pwd)"; t="$(mktemp -d)"; cd "$t"
javac -d cls "$root/tools/MkImage.java"
mk() { java -cp cls MkImage "$@"; }

mk script "$root/image/s905_autoscript.txt" s905_autoscript
dumpimage -l s905_autoscript | tee /dev/stderr | grep -q 'Script'
tr -d '\r' < "$root/image/s905_autoscript.txt" > script.txt
mkimage -A arm -O linux -T script -C none -n 'AM6 USB test' -d script.txt ref > /dev/null
# everything after the time stamp and header checksum must be the same
cmp <(tail -c +13 s905_autoscript) <(tail -c +13 ref)

head -c 9000001 /dev/urandom > boot.img
head -c 100000 /dev/urandom > dtb.img
head -c 30000000 /dev/urandom > kernel; head -c 2000001 /dev/urandom > ramdisk
mk bootimg kernel ramdisk b.img
python3 - <<'P'
import struct
b = open('b.img', 'rb').read(); k = open('kernel', 'rb').read(); r = open('ramdisk', 'rb').read()
assert b[:8] == b'ANDROID!'
ks, ka, rs, ra, ss, sa, ta, ps = struct.unpack('<8I', b[8:40])
assert (ks, rs, ss, ps) == (len(k), len(r), 0, 2048)
o = 2048; assert b[o:o + ks] == k; o += -(-ks // ps) * ps; assert b[o:o + rs] == r
print('boot image ok: kernel at %#x, ramdisk at %#x' % (ka, ra))
P

for n in 1 2 3 4 5; do truncate -s $((n * 20 + 3))M p$n; mke2fs -q -t ext4 -L part$n p$n; done
mk disk disk.img 256 p1 p2 p3 p4 p5 -- s905_autoscript=s905_autoscript boot.img=boot.img dtb.img=dtb.img
sfdisk --verify disk.img; sfdisk -l disk.img
# No Linux partition type: a running stock Android would take those over
if sfdisk -d disk.img | grep -E "type=83"; then echo "partition type 83 in use"; exit 1; fi
[ "$(sfdisk -d disk.img | grep -c "type=da")" -eq 5 ]
sfdisk -d disk.img | sed -n 's/.*img\([0-9]\) : start= *\([0-9]*\), size= *\([0-9]*\).*/\1 \2 \3/p' > table
while read -r n start size; do
	dd if=disk.img of=x$n bs=512 skip="$start" count="$size" status=none
done < table
fsck.fat -n -v x1 | tail -4
for f in s905_autoscript boot.img dtb.img; do mcopy -i x1 "::$f" "got-$f"; cmp "$f" "got-$f"; done
mdir -i x1
i=1; for n in 2 3 5 6 7; do cmp "p$i" "x$n"; e2fsck -fn "x$n" > /dev/null; i=$((i + 1)); done
echo "image tools ok"
