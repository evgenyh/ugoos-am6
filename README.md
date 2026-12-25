# Android 15 for the Ugoos AM6 / AM6 Plus

Unofficial firmware for the Ugoos AM6 family (Amlogic S922X / S922X-J), whose official firmware stopped at Android 9.

**Status: early work, for testing only.** Android 15 starts from a USB stick on an AM6, with picture, HDMI sound, Wi-Fi and Bluetooth starting up and hardware video decoding (H.264, H.265, VP9). Not tested yet: 4K, HDR, HDMI-CEC, pairing Bluetooth devices, sleep. There is nothing to install.

> **Do not flash an ODROID-N2 or Beelink GT-King image on an AM6.** Those packages replace the bootloader with one built for another board.

## Goal

- Android 15 (LineageOS 22.1), 64-bit, with the tablet interface
- Hardware video decoding and encoding through Amlogic's own components
- HDMI-CEC, HDR, Wi-Fi, Bluetooth, Ethernet, the infrared remote and the clock
- The box's own licence keys left where they are
- Dolby Vision and Google apps later, once the rest is solid

Protected streaming stays at Widevine L3, the same as the official firmware.

## How it works

| Part | Source |
|---|---|
| Android system and Amlogic components | voodik's LineageOS 22.1 build for the ODROID-N2, which has the same processor |
| Kernel | voodik's 4.9.337, built here with a few fixes |
| Hardware description | Written for the AM6 from the official firmware's own values |
| Wi-Fi driver | LineageOS's Amlogic `bcmdhd` driver, built here for the AM6's BCM4359 |

This follows the approach of the [GT-King port](https://github.com/MKmajster/gt-king-android-tv), with the differences listed in [docs/design.md](docs/design.md).

## Building the kernel

GitHub Actions builds the kernel, the hardware description and the Wi-Fi driver on every change. To build on an x86-64 Linux machine:

```sh
sudo apt install bc bison flex libssl-dev lzop kmod device-tree-compiler
bash scripts/fetch.sh
bash scripts/config.sh
bash scripts/build-kernel.sh
bash scripts/build-dhd.sh
```

Results go to `out/dist`. The build fails if voodik's prebuilt modules would not load in the resulting kernel.

## Repository

| Folder | Contents |
|---|---|
| `kernel/` | AM6 hardware description, kernel patches and added options |
| `scripts/` | Build scripts |
| `reference/` | Values taken from the official firmware and from voodik's build, used for comparison |
| `tools/` | Small Java tools that unpack Amlogic and Android images |
| `docs/` | Design and test plan |

## Credits

- [voodik](https://github.com/voodik): LineageOS and the kernel for the ODROID-N2
- [MKmajster](https://github.com/MKmajster/gt-king-android-tv): the GT-King port, the base for the hardware description, kernel fixes and Wi-Fi build
- [CoreELEC](https://github.com/CoreELEC): AM6 board definitions used to cross-check pins
- LineageOS, Hardkernel and Amlogic

## Licence

`kernel/` is GPL-2.0, like the kernel it patches. Everything else is Apache-2.0 (see `LICENSE`).

Not affiliated with Ugoos, Amlogic or Google. Use at your own risk.
