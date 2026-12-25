#!/vendor/bin/sh
# voodik's settings app and frame rate service keep their files in /odm, a partition of its
# own on the ODROID. Here /odm is a read-only folder of links, so put a writable copy on top.
d=/mnt/vendor/param/odm
t=/vendor/etc
mkdir -p $d
for l in /odm/*; do
	[ -L "$l" ] && [ ! -L "$d/${l##*/}" ] && ln -s "$(readlink "$l")" "$d/${l##*/}"
done
# His defaults keep the CPU at full speed all the time; use normal scaling up to the AM6's own
# maximum. Automatic frame rate is on by default.
[ -s $d/env.ini ] || sed -e 's/^autoFramerate=.*/autoFramerate="true"/' \
	-e 's/^max_freq_big=.*/max_freq_big="2208"/' -e 's/^max_freq_little=.*/max_freq_little="1800"/' \
	-e 's/^governor_big=.*/governor_big="interactive"/' -e 's/^governor_little=.*/governor_little="interactive"/' \
	$t/env.ini.template > $d/env.ini
[ -s $d/boot.ini ] || cp $t/boot.ini.template $d/boot.ini
[ -s $d/afrd.ini ] || cp $t/afrd.ini.template $d/afrd.ini
chown -R 1000:1000 $d
chmod 0755 $d
chmod 0644 $d/*.ini
mount -o bind $d /odm
