#!/usr/bin/env bash
# Put the USB test image together on the PC (Git Bash on Windows, or Linux).
#
# Needs files that are not in this repository:
#   VOODIK  folder with system.raw and vendor.raw, unpacked from voodik's tablet build, and its
#           ramdisk (gzip) as ramdisk.bin
#   FW      folder with the AM6's own wifi/ and bt/ firmware, from the stock vendor partition
#   DIST    "dist" folder of our GitHub build
#   E2FS    folder with debugfs, e2fsck and mke2fs (default: from PATH)
# Usage: VOODIK=... FW=... DIST=... make-usb-image.sh OUTDIR
set -euo pipefail
root="$(cd "$(dirname "$0")/../.." && pwd)"
export MSYS_NO_PATHCONV=1
[ -n "${E2FS:-}" ] && PATH="$(cd "$E2FS" && pwd):$PATH"
native() { if command -v cygpath > /dev/null; then cygpath -m "$1"; else echo "$1"; fi; }
VOODIK="$(cd "$VOODIK" && pwd)"; FW="$(cd "$FW" && pwd)"; DIST="$(cd "$DIST" && pwd)"
mkdir -p "$1"; cd "$1"
# debugfs exits with 0 whatever happens: collect its messages and check them
dbg() { debugfs "$@" 2>&1 | grep -v -E '^debugfs( 1\.|: *(cd|write|rm|rmdir|mkdir|sif|ea_set|kill_file|unlink) )|^Allocated inode|^$' || true; }

# not "| grep -q": with pipefail the closed pipe would count as "missing"
exists() { local o; o="$(debugfs -R "stat $1" "$2" 2> /dev/null)"; [[ "$o" == *Type:* ]]; }

for f in Image.lzo dhd.ko btuart-attach g12b_s922x_ugoos_am6_usb.dtb; do [ -s "$DIST/$f" ] || { echo "missing $DIST/$f"; exit 1; }; done

make_system() {
echo "== system: remove Google apps and Docker"
cp "$VOODIK/system.raw" system.img
walk() {   # print the commands that delete $1 and everything below it
	local type name
	if [ "$2" = dir ]; then
		while IFS=/ read -r _ _ mode _ _ name _; do
			case "$name" in .|..|'') continue;; esac
			case "$mode" in 04*) walk "$1/$name" dir;; *) echo "rm $1/$name";; esac
		done < <(debugfs -R "ls -p $1" system.img 2> /dev/null | tr -d '\r')
		echo "rmdir $1"
	else
		echo "rm $1"
	fi
}
: > system.cmd
grep -v -E '^(#|$)' "$root/image/system-remove.txt" | tr -d '\r' | while read -r p; do
	t="$(debugfs -R "stat $p" system.img 2> /dev/null | grep -oE 'Type: [a-z]+' | head -1)"
	case "$t" in
		'Type: directory') walk "$p" dir;;
		'Type: '*) walk "$p" file;;
		*) echo "not found: $p" >&2; exit 1;;
	esac
done > system.cmd
echo "   $(wc -l < system.cmd) files and folders"
dbg -w -f system.cmd system.img
grep -v -E '^(#|$)' "$root/image/system-remove.txt" | tr -d '\r' | while read -r p; do
	if exists "$p" system.img; then echo "still there: $p"; exit 1; fi
done
e2fsck -fn system.img > system.fsck 2>&1 || { tail -5 system.fsck; exit 1; }

}

make_vendor() {
echo "== vendor: add the AM6 parts"
cp "$VOODIK/vendor.raw" vendor.img
rm -rf v; mkdir v
printf 'u:object_r:vendor_file:s0\0' > v/l_file
printf 'u:object_r:vendor_configs_file:s0\0' > v/l_conf
printf 'u:object_r:vendor_app_file:s0\0' > v/l_app
{ debugfs -R 'cat /build.prop' vendor.img 2> /dev/null; cat "$root/image/vendor/build.prop.add"; } | tr -d '\r' > v/build.prop
{ echo '1d6b 0002 dhd /vendor/etc/modprobe.d/dhd'; debugfs -R 'cat /etc/wifi_id_list.txt' vendor.img 2> /dev/null; } | tr -d '\r' > v/wifi_id_list.txt
echo /vendor/lib/modules/dhd.ko > v/modprobe-dhd
{ debugfs -R 'cat /usr/keylayout/Vendor_0001_Product_0001.kl' vendor.img 2> /dev/null; printf '\n# Ugoos remote\nkey 580   APP_SWITCH\n'; } | tr -d '\r' > v/remote.kl
for f in fstab.odroidn2 init.am6.rc ir_config.rc am6-odm.sh am6-display.sh; do tr -d '\r' < "$root/image/vendor/$f" > "v/$f"; done
for f in dhd.ko btuart-attach UsbPort.apk HwMonitor.apk; do cp "$DIST/$f" v/; done
cp "$FW/wifi/fw_bcm4359c0_ag.bin" "$FW/wifi/fw_bcm4359c0_ag_apsta.bin" "$FW/wifi/fw_bcm4359c0_ag_p2p.bin" "$FW/wifi/nvram_ap6398s.txt" "$FW/bt/BCM4359C0.hcd" v/
grep -q '^ro.board.platform=odroidn2' v/build.prop && grep -q ' mt7601u ' v/wifi_id_list.txt && grep -q DPAD_CENTER v/remote.kl || { echo "could not read the vendor image"; exit 1; }
debugfs -R "dump /lib64/hw/hwcomposer.odroidn2.so v/hwcomposer.odroidn2.so" vendor.img > /dev/null 2>&1
perl "$root/tools/patch-hwc.pl" v/hwcomposer.odroidn2.so
list=()
dir() { printf 'cd %s\nmkdir %s\nsif %s mode 040755\nea_set -f v/l_file %s security.selinux\n' "$1" "$2" "$2" "$2"; }
put() {   # dir name source mode label
	printf 'cd %s\n' "$1"
	if exists "${1%/}/$2" vendor.img; then printf 'rm %s\n' "$2"; fi
	printf 'write v/%s %s\nsif %s mode 0100%s\nsif %s uid 0\nsif %s gid 0\nea_set -f v/%s %s security.selinux\n' "$3" "$2" "$2" "$4" "$2" "$2" "$5" "$2"
	echo "${1%/}/$2 $3" >> v/list
}
{
	dir / firmware; dir /firmware wifi; dir /firmware brcm
	put / build.prop build.prop 600 l_file
	put /etc fstab.odroidn2 fstab.odroidn2 644 l_conf
	put /etc wifi_id_list.txt wifi_id_list.txt 644 l_conf
	put /etc/modprobe.d dhd modprobe-dhd 644 l_conf
	put /etc/init init.am6.rc init.am6.rc 644 l_conf
	put /etc/init ir_config.rc ir_config.rc 644 l_conf
	put /usr/keylayout Vendor_0001_Product_0001.kl remote.kl 644 l_file
	put /lib/modules dhd.ko dhd.ko 644 l_file
	put /bin btuart-attach btuart-attach 755 l_file
	put /bin am6-odm.sh am6-odm.sh 755 l_file
	put /bin am6-display.sh am6-display.sh 755 l_file
	put /lib64/hw hwcomposer.odroidn2.so hwcomposer.odroidn2.so 644 l_file
	for f in UsbPort HwMonitor; do dir /app $f; put /app/$f $f.apk $f.apk 644 l_app; done
	for f in fw_bcm4359c0_ag.bin fw_bcm4359c0_ag_apsta.bin fw_bcm4359c0_ag_p2p.bin nvram_ap6398s.txt; do put /firmware/wifi $f $f 644 l_file; done
	put /firmware/brcm BCM4359C0.hcd BCM4359C0.hcd 644 l_file
	put /firmware/brcm BCM.hcd BCM4359C0.hcd 644 l_file
} > vendor.cmd
dbg -w -f vendor.cmd vendor.img
while read -r p f; do
	debugfs -R "dump $p v/check" vendor.img > /dev/null 2>&1
	cmp "v/$f" v/check || { echo "wrong contents: $p"; exit 1; }
done < v/list
echo "   $(wc -l < v/list) files added and compared"
e2fsck -fn vendor.img > vendor.fsck 2>&1 || { tail -5 vendor.fsck; exit 1; }
# Nothing in the image may name the internal storage
! grep -n -E 'mmcblk0|/dev/block/(data|cache|param|misc)' v/fstab.odroidn2

}

make_system & a=$!
make_vendor & b=$!
wait $a; wait $b

echo "== empty partitions"
new() { rm -f "$1.img"; mke2fs -q -t ext4 -b 4096 -O ^metadata_csum,^64bit,^metadata_csum_seed,^orphan_file -L "$1" "$1.img" "$2" 2> v/mke2fs.log || mke2fs -q -t ext4 -b 4096 -O ^metadata_csum,^64bit -L "$1" "$1.img" "$2"; }
new param 16M; new cache 512M; new data 6G

echo "== boot files and disk"
mkdir -p cls; javac -d cls "$(native "$root/tools/MkImage.java")"
mk() { java -cp cls MkImage "$@"; }
mk bootimg "$(native "$DIST/Image.lzo")" "$(native "$VOODIK/ramdisk.bin")" boot.img
cp "$DIST/g12b_s922x_ugoos_am6_usb.dtb" dtb.img
mk script "$(native "$root/image/s905_autoscript.txt")" s905_autoscript
mk disk am6-usb-test.img 256 system.img vendor.img param.img cache.img data.img -- \
	s905_autoscript=s905_autoscript boot.img=boot.img dtb.img=dtb.img
