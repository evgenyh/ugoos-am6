package am6.hwmonitor;

import android.app.Service;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.PixelFormat;
import android.graphics.Typeface;
import android.net.ConnectivityManager;
import android.net.LinkAddress;
import android.net.LinkProperties;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.IBinder;
import android.os.SystemClock;
import android.view.Gravity;
import android.view.WindowManager;
import android.widget.TextView;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Small text window over everything else; it takes no input. */
public final class Overlay extends Service {
	private static final long PERIOD = 1000;
	private HandlerThread thread;
	private Handler reader;
	private TextView text;
	private long busy, total, rx, tx, time;

	@Override public IBinder onBind(Intent i) { return null; }

	@Override public int onStartCommand(Intent i, int flags, int id) { return START_STICKY; }

	@Override public void onCreate() {
		text = new TextView(this);
		text.setTypeface(Typeface.MONOSPACE);
		text.setTextSize(12);
		text.setTextColor(Color.WHITE);
		text.setBackgroundColor(0x90000000);
		text.setPadding(12, 6, 12, 6);
		WindowManager.LayoutParams p = new WindowManager.LayoutParams(
			WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.WRAP_CONTENT,
			WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
			WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE,
			PixelFormat.TRANSLUCENT);
		p.gravity = Gravity.TOP | Gravity.END;
		p.x = p.y = 24;
		p.setTitle("Hardware monitor");
		getSystemService(WindowManager.class).addView(text, p);
		thread = new HandlerThread("monitor");
		thread.start();
		reader = new Handler(thread.getLooper());
		reader.post(this::update);
	}

	@Override public void onDestroy() {
		thread.quit();
		getSystemService(WindowManager.class).removeView(text);
	}

	private void update() {
		String s = String.join("\n", lines());
		text.post(() -> text.setText(s));
		reader.postDelayed(this::update, PERIOD);
	}

	private List<String> lines() {
		List<String> out = new ArrayList<>();
		String[] cpu = first("/proc/stat").trim().split("\\s+");
		long b = 0, t = 0;
		for (int i = 1; i < cpu.length && i < 9; i++) {
			long v = Long.parseLong(cpu[i]);
			t += v;
			if (i != 4 && i != 5) b += v;   // all but idle and iowait
		}
		String load = total > 0 && t > total ? (100 * (b - busy) / (t - total)) + "%" : "-";
		busy = b;
		total = t;
		// S922X: cores 0-1 are the small ones, 2-5 the big ones
		out.add("CPU  " + load + "  " + mhz(0) + " / " + mhz(2) + " MHz");
		out.add("Temp " + number("/sys/class/thermal/thermal_zone0/temp") / 1000 + " °C");

		long all = 0, free = 0;
		for (String l : all("/proc/meminfo")) {
			if (l.startsWith("MemTotal:")) all = digits(l);
			if (l.startsWith("MemAvailable:")) free = digits(l);
		}
		out.add("RAM  " + (all - free) / 1024 + " / " + all / 1024 + " MB");

		long r = 0, w = 0, now = SystemClock.elapsedRealtime();
		for (String l : all("/proc/net/dev")) {
			String[] f = l.trim().split("[:\\s]+");
			if (f.length > 9 && (f[0].startsWith("eth") || f[0].startsWith("wlan"))) {
				r += Long.parseLong(f[1]);
				w += Long.parseLong(f[9]);
			}
		}
		if (time > 0 && now > time) out.add("Net  " + rate(r - rx, now - time) + " in  " + rate(w - tx, now - time) + " out");
		rx = r;
		tx = w;
		time = now;
		String ip = ip();
		if (!ip.isEmpty()) out.add("IP   " + ip);

		String mode = first("/sys/class/display/mode").trim(), colour = first("/sys/class/amhdmitx/amhdmitx0/attr").trim();
		if (!mode.isEmpty()) out.add("HDMI " + mode + "  " + colour);
		return out;
	}

	private String ip() {
		ConnectivityManager cm = getSystemService(ConnectivityManager.class);
		LinkProperties p = cm.getLinkProperties(cm.getActiveNetwork());
		if (p != null) for (LinkAddress a : p.getLinkAddresses())
			if (a.getAddress() instanceof java.net.Inet4Address) return a.getAddress().getHostAddress();
		return "";
	}

	private static long mhz(int cpu) { return number("/sys/devices/system/cpu/cpu" + cpu + "/cpufreq/scaling_cur_freq") / 1000; }

	private static String rate(long bytes, long ms) { return String.format(Locale.ROOT, "%.1f Mbit/s", bytes * 8 / 1000.0 / ms); }

	private static long number(String file) { return digits(first(file)); }

	private static long digits(String s) {
		String d = s.replaceAll("\\D+", "");
		return d.isEmpty() ? 0 : Long.parseLong(d);
	}

	private static String first(String file) {
		List<String> l = all(file);
		return l.isEmpty() ? "" : l.get(0);
	}

	private static List<String> all(String file) {
		try {
			return Files.readAllLines(Path.of(file));
		} catch (IOException | RuntimeException e) {
			return List.of();
		}
	}
}
