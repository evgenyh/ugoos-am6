import java.io.*;
import java.nio.*;
import java.nio.channels.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.security.MessageDigest;
import java.util.*;
import java.util.zip.CRC32;

/**
 * Builds the pieces of the USB test drive.
 *   script IN OUT                       U-Boot script image
 *   bootimg KERNEL RAMDISK OUT          Android boot image (header v0)
 *   disk OUT FAT_MIB PART... -- FILE... MBR disk; partition 1 is FAT32 with the FILEs, the PARTs
 *                                       follow (2 and 3 primary, the rest logical from 5)
 */
public class MkImage {
	static final int SEC = 512;

	public static void main(String[] a) throws Exception {
		switch (a[0]) {
			case "script" -> script(Path.of(a[1]), Path.of(a[2]));
			case "bootimg" -> bootimg(Path.of(a[1]), Path.of(a[2]), Path.of(a[3]));
			case "disk" -> {
				List<String> l = Arrays.asList(a);
				int s = l.indexOf("--");
				disk(Path.of(a[1]), Integer.parseInt(a[2]), l.subList(3, s), l.subList(s + 1, l.size()));
			}
			default -> throw new IllegalArgumentException(a[0]);
		}
	}

	static int crc(byte[] b) { CRC32 c = new CRC32(); c.update(b); return (int) c.getValue(); }

	static void script(Path in, Path out) throws IOException {
		byte[] t = Files.readString(in).replace("\r", "").getBytes(StandardCharsets.US_ASCII);
		byte[] data = ByteBuffer.allocate(8 + t.length).putInt(t.length).putInt(0).put(t).array();
		ByteBuffer h = ByteBuffer.allocate(64);
		h.putInt(0x27051956).putInt(0).putInt(0).putInt(data.length).putInt(0).putInt(0).putInt(crc(data));
		h.put(new byte[] {5, 2, 6, 0});            // Linux, ARM, script, uncompressed: as mkimage -T script
		h.put("AM6 USB test".getBytes(StandardCharsets.US_ASCII));
		h.putInt(4, crc(h.array()));
		try (OutputStream o = Files.newOutputStream(out)) { o.write(h.array()); o.write(data); }
	}

	static void bootimg(Path kernel, Path ramdisk, Path out) throws Exception {
		byte[] k = Files.readAllBytes(kernel), r = Files.readAllBytes(ramdisk);
		int page = 2048;
		MessageDigest sha = MessageDigest.getInstance("SHA-1");
		for (byte[] x : List.of(k, r, new byte[0])) { sha.update(x); sha.update(le(x.length)); }
		ByteBuffer h = ByteBuffer.allocate(page).order(ByteOrder.LITTLE_ENDIAN);
		h.put("ANDROID!".getBytes(StandardCharsets.US_ASCII));
		h.putInt(k.length).putInt(0x01080000).putInt(r.length).putInt(0x01000000).putInt(0).putInt(0);
		h.putInt(0x100).putInt(page).putInt(0).putInt(15 << 25 | (2025 - 2000) << 4 | 4);
		h.position(576);
		h.put(sha.digest());
		try (OutputStream o = Files.newOutputStream(out)) {
			o.write(h.array());
			for (byte[] x : List.of(k, r)) { o.write(x); o.write(new byte[(page - x.length % page) % page]); }
		}
	}

	static byte[] le(int v) { return ByteBuffer.allocate(4).order(ByteOrder.LITTLE_ENDIAN).putInt(v).array(); }

	/** "Non-FS data". The kernel does not care, but a stock Android that sees type 0x83 on a
	 *  USB drive mounts the partition and changes the owner of every file in it. */
	static final int DATA = 0xda;

	static void disk(Path out, int fatMib, List<String> parts, List<String> files) throws IOException {
		Files.deleteIfExists(out);
		try (FileChannel c = FileChannel.open(out, StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE,
				StandardOpenOption.READ, StandardOpenOption.SPARSE)) {
			final long align = 2048;
			ByteBuffer mbr = sector();
			long at = align, fat = fatMib * 2048L;
			entry(mbr, 0, 0x0c, at, fat, true);
			fat(c, at, fat, files);
			System.out.printf("1 %10d %10d FAT32%n", at, fat);
			at += fat;
			int n = 1;
			for (; n < parts.size() + 1 && n < 3; n++) {
				long len = copy(c, at, Path.of(parts.get(n - 1)));
				entry(mbr, n, DATA, at, len, false);
				System.out.printf("%d %10d %10d %s%n", n + 1, at, len, parts.get(n - 1));
				at += up(len, align);
			}
			List<String> logical = parts.size() > 2 ? parts.subList(2, parts.size()) : List.of();
			if (!logical.isEmpty()) {
				long ext = at, total = 0;
				for (String p : logical) total += align + up(Files.size(Path.of(p)) / SEC, align);
				entry(mbr, 3, 0x0f, ext, total, false);
				for (int i = 0; i < logical.size(); i++) {
					Path p = Path.of(logical.get(i));
					long len = copy(c, at + align, p);
					ByteBuffer e = sector();
					entry(e, 0, DATA, align, len, false);
					long next = at + align + up(len, align);
					if (i + 1 < logical.size())
						entry(e, 1, 0x05, next - ext, align + up(Files.size(Path.of(logical.get(i + 1))) / SEC, align), false);
					write(c, at, e);
					System.out.printf("%d %10d %10d %s%n", i + 5, at + align, len, p);
					at = next;
				}
			}
			mbr.putInt(440, 0x36414d41);
			write(c, 0, mbr);
			ByteBuffer end = ByteBuffer.allocate(1);
			c.write(end, at * SEC - 1);
			System.out.printf("total %d MiB%n", at / 2048);
		}
	}

	static long up(long v, long a) { return (v + a - 1) / a * a; }

	static ByteBuffer sector() {
		ByteBuffer b = ByteBuffer.allocate(SEC).order(ByteOrder.LITTLE_ENDIAN);
		b.put(510, (byte) 0x55).put(511, (byte) 0xaa);
		return b;
	}

	static void entry(ByteBuffer b, int i, int type, long start, long len, boolean active) {
		int o = 446 + 16 * i;
		b.put(o, (byte) (active ? 0x80 : 0)).put(o + 1, (byte) 0xfe).put(o + 2, (byte) 0xff).put(o + 3, (byte) 0xff);
		b.put(o + 4, (byte) type).put(o + 5, (byte) 0xfe).put(o + 6, (byte) 0xff).put(o + 7, (byte) 0xff);
		b.putInt(o + 8, (int) start).putInt(o + 12, (int) len);
	}

	static void write(FileChannel c, long sec, ByteBuffer b) throws IOException {
		b.rewind();
		for (long p = sec * SEC; b.hasRemaining(); ) p += c.write(b, p);
	}

	/** Copies a file to a sector, skipping empty blocks. Returns its length in sectors. */
	static long copy(FileChannel c, long sec, Path p) throws IOException {
		long len = Files.size(p);
		if (len % SEC != 0) throw new IOException(p + ": not a whole number of sectors");
		byte[] buf = new byte[1 << 20], zero = new byte[1 << 20];
		try (InputStream in = Files.newInputStream(p)) {
			long at = sec * SEC;
			for (int n; (n = in.readNBytes(buf, 0, buf.length)) > 0; at += n)
				if (!Arrays.equals(buf, 0, n, zero, 0, n)) {
					ByteBuffer b = ByteBuffer.wrap(buf, 0, n);
					for (long q = at; b.hasRemaining(); ) q += c.write(b, q);
				}
		}
		return len / SEC;
	}

	static void fat(FileChannel c, long start, long secs, List<String> files) throws IOException {
		final int spc = 4, reserved = 32, clus = spc * SEC;
		long fatSecs = up((secs - reserved) / spc * 4 + 8, SEC) / SEC;
		long clusters = (secs - reserved - 2 * fatSecs) / spc;
		if (clusters < 65525) throw new IOException("FAT partition too small for FAT32");
		long data = start + reserved + 2 * fatSecs;
		ByteBuffer fat = ByteBuffer.allocate((int) fatSecs * SEC).order(ByteOrder.LITTLE_ENDIAN);
		fat.putInt(0, 0x0ffffff8).putInt(4, 0x0fffffff).putInt(8, 0x0fffffff);
		ByteBuffer dir = ByteBuffer.allocate(clus).order(ByteOrder.LITTLE_ENDIAN);
		dir.put("AM6BOOT    ".getBytes(StandardCharsets.US_ASCII)).put((byte) 8).position(32);
		int next = 3, no = 1;
		for (String f : files) {
			int eq = f.indexOf('=');
			String name = f.substring(0, eq);
			byte[] d = Files.readAllBytes(Path.of(f.substring(eq + 1)));
			int n = (d.length + clus - 1) / clus;
			if (n == 0 || next + n > clusters + 2) throw new IOException(name + ": does not fit");
			for (int i = 0; i < n; i++) fat.putInt((next + i) * 4, i + 1 < n ? next + i + 1 : 0x0fffffff);
			names(dir, name, no++);
			dir.putShort((short) (next >>> 16)).putShort((short) 0).putShort((short) (46 << 9 | 12 << 5 | 25));
			dir.putShort((short) next).putInt(d.length);
			write(c, data + (long) (next - 2) * spc, ByteBuffer.wrap(d));
			next += n;
		}
		ByteBuffer b = sector();
		b.put(new byte[] {(byte) 0xeb, 0x58, (byte) 0x90}).put("MSWIN4.1".getBytes(StandardCharsets.US_ASCII));
		b.putShort((short) SEC).put((byte) spc).putShort((short) reserved).put((byte) 2);
		b.putShort((short) 0).putShort((short) 0).put((byte) 0xf8).putShort((short) 0);
		b.putShort((short) 63).putShort((short) 255).putInt((int) start).putInt((int) secs);
		b.putInt((int) fatSecs).putShort((short) 0).putShort((short) 0).putInt(2).putShort((short) 1).putShort((short) 6);
		b.position(64);
		b.put((byte) 0x80).put((byte) 0).put((byte) 0x29).putInt(0x36414d41);
		b.put("AM6BOOT    FAT32   ".getBytes(StandardCharsets.US_ASCII));
		ByteBuffer info = sector();
		info.putInt(0, 0x41615252).putInt(484, 0x61417272).putInt(488, (int) (clusters + 2 - next)).putInt(492, next);
		write(c, start, b); write(c, start + 1, info);
		write(c, start + 6, b); write(c, start + 7, info);
		write(c, start + reserved, fat); write(c, start + reserved + fatSecs, fat);
		write(c, data, dir);
	}

	/** Long-name entries, then the short entry up to its cluster fields. */
	static void names(ByteBuffer dir, String name, int no) {
		String up = name.toUpperCase(Locale.ROOT);
		int dot = up.lastIndexOf('.');
		String ext = dot < 0 ? "" : up.substring(dot + 1);
		String base = (dot < 0 ? up : up.substring(0, dot)).replaceAll("[^A-Z0-9_]", "");
		byte[] s = String.format("%-8s%-3s", base.substring(0, Math.min(6, base.length())) + "~" + no,
				ext.substring(0, Math.min(3, ext.length()))).getBytes(StandardCharsets.US_ASCII);
		int sum = 0;
		for (byte x : s) sum = ((sum & 1) << 7) + ((sum & 0xff) >> 1) + (x & 0xff) & 0xff;
		int[] pos = {1, 3, 5, 7, 9, 14, 16, 18, 20, 22, 24, 28, 30};
		int count = (name.length() + 12) / 13;
		for (int i = count; i > 0; i--) {
			int o = dir.position();
			dir.put(o, (byte) (i | (i == count ? 0x40 : 0))).put(o + 11, (byte) 0x0f).put(o + 13, (byte) sum);
			for (int j = 0; j < 13; j++) {
				int k = (i - 1) * 13 + j;
				dir.putChar(o + pos[j], k < name.length() ? name.charAt(k) : k == name.length() ? 0 : (char) 0xffff);
			}
			dir.position(o + 32);
		}
		dir.put(s).put((byte) 0x20).put((byte) 0).put((byte) 0);
		dir.putShort((short) 0).putShort((short) (46 << 9 | 12 << 5 | 25)).putShort((short) (46 << 9 | 12 << 5 | 25));
	}
}
