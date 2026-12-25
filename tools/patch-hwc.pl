# Amlogic's composer in voodik's build draws 2048x1152 on a 2560x1440 screen and stretches it.
# Make it draw 2560x1440. Usage: perl patch-hwc.pl hwcomposer.odroidn2.so (64-bit, changed in place)
use strict; use warnings;
my $f = shift or die "file?\n";
sub mov { my ($reg, $n) = @_; pack 'V', 0x52800000 | $n << 5 | $reg }    # mov wREG, #N
my ($old, $new) = (mov(26, 2048) . mov(27, 1152), mov(26, 2560) . mov(27, 1440));
open my $h, '+<:raw', $f or die "$f: $!\n";
my $d = do { local $/; <$h> };
my $at = index $d, $old;
die "$f: size not found, or found twice\n" if $at < 0 || $at % 4 || index($d, $old, $at + 1) >= 0;
seek $h, $at, 0; print $h $new; close $h or die "$f: $!\n";
printf "   composer changed at 0x%x\n", $at;
