# Pinned sources. Everything is fetched by commit, so a build can be repeated.
KERNEL_REPO=voodik/android_kernel_voodik_odroidg12
KERNEL_COMMIT=660a3bebdf923dc5cf844ee6748f50f161535135
# Linaro GCC 6.3.1 2017.05, the compiler voodik uses (mirror; Linaro's own download is gone)
TOOLCHAIN_REPO=khadas/android_prebuilts_gcc_linux-x86_aarch64_gcc-linaro-6.3.1-2017.05-x86_64_aarch64-linux-gnu
TOOLCHAIN_COMMIT=f96f76d6be89a6e28d4dac1f233f9aca9921f69b
DHD_REPO=LineageOS/android_hardware_amlogic_kernel-modules_dhd-driver
DHD_COMMIT=c003483258928472caf25a132b2ea79e111be86e
DHD_DIR=bcmdhd.101.10.591.x

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
OUT="${OUT:-$ROOT/out}"
KSRC="$OUT/src/kernel"
KOBJ="$OUT/obj"
CROSS="$OUT/src/toolchain/bin/aarch64-linux-gnu-"
DIST="$OUT/dist"
JOBS="${JOBS:-$(nproc)}"
export KBUILD_BUILD_USER=am6 KBUILD_BUILD_HOST=build

# fetch REPO COMMIT DIR
fetch() {
	[ -e "$3/.fetched" ] && return
	rm -rf "$3"; mkdir -p "$3"
	curl -fsSL --retry 3 "https://codeload.github.com/$1/tar.gz/$2" | tar xz --strip-components=1 -C "$3"
	touch "$3/.fetched"
}
