| Hardware monitor overlay | wanted; own app or an open-source one |
| "Disable auto power-on" | done by the bootloader, which this project keeps: `cold_boot_silent` in its environment (0 normal, 1 silent start, 2 remember the last state, 3 stay off). Needs only a menu |
| HDR# Design

## Decisions

| Topic | Choice | Why |
|---|---|---|
| Android | 15, LineageOS 22.1, 64-bit | Newest version with a working Amlogic S922X build on this kernel |
| Interface | Tablet | Apps and settings are not limited to the TV set |
| Base | voodik's ODROID-N2 tablet build | Same processor; Amlogic's own graphics, video, HDMI and CEC components |
| Kernel | voodik's 4.9.337 at `660a3bebdf92` | Matches the prebuilt modules in his build |
| Google apps | Left out for now | Added once the core system is solid |
| Dolby Vision | Last | Needs a 64-bit licensed module and kernel code that voodik removed |

## Compatibility with prebuilt modules

voodik's build contains 85 prebuilt kernel modules. They only load if our kernel exports the same symbols with the same checksums, so:

- the source commit, the compiler and the configuration match his;
- options that his configuration does not name are switched off instead of taking their defaults;
- each build checks the 1,376 symbols his modules import (`reference/voodik-module-crcs.txt`). In the first build 1,224 matched our kernel and the other 152 come from his own modules.

## Differences from the GT-King port

Kept: the kernel fixes, PCM audio over I2S to HDMI, the Wi-Fi driver compatibility changes and the Bluetooth power fix.

Changed for the AM6:

- memory, LED, Wi-Fi, Bluetooth, USB power and power-key pins
- RT5651 analogue codec and HYM8563 clock, instead of the GT-King's amplifier
- optical output on GPIOA_11
- Ethernet timing from the official AM6 firmware
- framebuffer memory large enough for a 4K layer
- the official AM6 partition table
- key codes of the Ugoos remote

Not used:

- its bootloader changes. The AM6 keeps its original bootloader
- the GPU locked to its highest speed, and the raised temperature limits
- network debugging that is open by default

## USB test

The first tests run from a USB drive. The AM6 bootloader looks for a script named `s905_autoscript` on a USB drive before it starts the internal system, so nothing has to be installed.

The test uses its own hardware description, `g12b_s922x_ugoos_am6_usb.dts`, which switches off the internal storage controller. voodik's system formats partitions that it cannot read, and with the controller off it cannot reach the ones in the box. The build stops if the controller is not off.

Drive layout (MBR):

| Partition | Contents |
|---|---|
| 1 | FAT32: boot script, kernel, hardware description |
| 2 | system |
| 3 | vendor |
| 5 | param |
| 6 | cache |
| 7 | data |

The test needs exactly one USB drive attached, because Android finds the partitions as `/dev/block/sda*`.

Plug the drive in only while the box is switched off. A running stock Android mounts Linux partitions on USB drives and changes the owner of every file in them; after that the system log service cannot start. The image marks its partitions as type `da` so that stock should leave them alone, but this has not been tested.

## Test order

1. Kernel starts and the system reaches the home screen
2. HDMI picture and sound, USB, Ethernet, remote
3. Wi-Fi and Bluetooth
4. Hardware decoding of H.264, HEVC 10-bit and VP9; hardware encoding
5. HDMI-CEC, HDR and 4K output
6. Temperature and speed under load
7. Sleep and wake

Installing to internal storage comes after these pass and a recovery route has been tested. The official system partition is 1.25 GB, so that step needs either a smaller system image or a new partition table.

## Features of the Ugoos firmware

From the strings and startup files of official firmware 0.5.4. Only the behaviour is taken over; no Ugoos code goes into this repository. "In voodik's settings" means that a menu exists there, not that it has been tested on the AM6.

| Feature | Plan |
|---|---|
| USB mode: host or MTP | done: 'USB mode' app and quick-settings tile, MTP by default (`persist.sys.usb.otg`, `otg_host_switch`) |
| Front light | yellow (red and green together) when running, as on the official firmware. Green is GPIOC_7: open drain, lit by the pin's pull-up while released |
| Automatic frame rate | voodik ships a service (`afrd`) and a switch in his settings app; both need a writable `/odm`, which `am6-odm.sh` provides. On by default, to be tested with video |
| "Disable auto power-on" | done by the bootloader, which this project keeps: `cold_boot_silent` in its environment (0 normal, 1 silent start, 2 remember the last state, 3 stay off). Needs only a menu |
| HDR to SDR, SDR to HDR, colour depth, screen position, CEC, S/PDIF and DTS options, CPU clocks | in voodik's settings, to be tested |
| Wake by Bluetooth, extra IR power-on button | bootloader variables too: `bt_wakeup`, `custom_ir_power_key` |
| Network shares (SMB and NFS client), file server | later |
| Hardware monitor overlay | wanted; own app or an open-source one |
| Own scripts at startup | later, with Magisk |
| Gamepad button mapping, screen rotation per app | later |
| Dolby Vision | last |
