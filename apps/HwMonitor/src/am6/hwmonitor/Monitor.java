package am6.hwmonitor;

import android.content.Context;
import android.content.Intent;

/** On/off state, kept over a restart. */
final class Monitor {
	static boolean isOn(Context c) { return prefs(c).getBoolean("on", false); }

	static void set(Context c, boolean on) {
		prefs(c).edit().putBoolean("on", on).apply();
		Intent overlay = new Intent(c, Overlay.class);
		if (on) c.startService(overlay); else c.stopService(overlay);
	}

	private static android.content.SharedPreferences prefs(Context c) {
		return c.getSharedPreferences("monitor", Context.MODE_PRIVATE);
	}
}
