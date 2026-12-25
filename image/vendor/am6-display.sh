#!/vendor/bin/sh
# The bootloader always starts with 1080p60, and the HDMI service keeps the mode it finds. TVs are
# fine with that, a 2560x1440 monitor is not: it has to stretch the picture. So switch to 1440p
# before the service starts, but only if the screen itself names 2560x1440 as its native size.
h=/sys/class/amhdmitx/amhdmitx0
m=2560x1440p60hz
afr=1
i=0
while [ $i -lt 15 ]; do
	e="$(cat $h/rawedid 2> /dev/null)"
	[ ${#e} -ge 256 ] && break
	i=$((i + 1)); sleep 0.1
done
# First detailed timing of the EDID, bytes 54-71: that is the native mode
t="${e:108:36}"
[ ${#t} -eq 36 ] || t=000000000000000000000000000000000000   # no answer: treat as a TV
w=$((0x${t:4:2} + 0x${t:8:1} * 256))
v=$((0x${t:10:2} + 0x${t:14:1} * 256))
clock=$((0x${t:2:2} * 256 + 0x${t:0:2}))      # in 10 kHz; 1440p60 is 24150, 144 Hz is far more
if [ $w -eq 2560 ] && [ $v -eq 1440 ] && [ $clock -gt 23000 ] && [ $clock -lt 25500 ]; then
	# The service only accepts modes from the driver's list, which leaves this one out, and it sets
	# the mode named on the kernel command line. Show it corrected copies of both.
	d=/mnt/vendor/param
	if ! grep -q "^$m" $h/disp_cap; then
		{ cat $h/disp_cap; echo $m; } > $d/disp_cap && chmod 0644 $d/disp_cap && chcon u:object_r:sysfs:s0 $d/disp_cap
		mount -o bind $d/disp_cap $h/disp_cap
	fi
	sed -e "s/ vout=[^, ]*/ vout=$m/" -e "s/ hdmimode=[^ ]*/ hdmimode=$m/" /proc/cmdline > $d/cmdline
	chmod 0444 $d/cmdline; chcon u:object_r:proc_cmdline:s0 $d/cmdline
	grep -q " hdmimode=$m " $d/cmdline && mount -o bind $d/cmdline /proc/cmdline
	echo $m > /sys/class/display/mode
	# Same size of text and buttons as in 1080p
	setprop qemu.sf.lcd_density 213
	# The frame rate service cannot read this mode name and would switch the output off. The monitor
	# has no other rates at this size anyway.
	afr=0
fi
sed -i "s/^enable=.*/enable=$afr/" /odm/afrd.ini
echo "am6-display: native ${w}x$v, mode $(cat /sys/class/display/mode)" > /dev/kmsg
